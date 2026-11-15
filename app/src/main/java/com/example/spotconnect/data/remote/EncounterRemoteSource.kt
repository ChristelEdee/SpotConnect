package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.Encounter
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * The `users/{ownerId}/encounters/{encounterId}` documents.
 *
 * Each user keeps their own copy of a meeting, so an encounter is written only by the phone that
 * recorded it and never by the other person. A copy is deleted from the cloud only when its owner
 * deletes it locally, which is why a block hides encounters in the app instead of deleting them.
 */
class EncounterRemoteSource(
    private val firestore: FirebaseFirestore,
) {
    // Always observe a user's encounters, newest first.
    fun watchEncounters(ownerId: String): Flow<List<Encounter>> =
        callbackFlow {
            val registration =
                collection(ownerId)
                    .orderBy("time", Query.Direction.DESCENDING)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        val encounters =
                            snapshot
                                ?.documents
                                ?.mapNotNull { document -> document.data?.let { EncounterDocument.fromDocument(document.id, it) } }
                                .orEmpty()
                        trySend(encounters)
                    }
            awaitClose { registration.remove() }
        }

    // Record an encounter. The document id is the id the phone created, so saving is idempotent.
    suspend fun saveEncounter(encounter: Encounter) {
        collection(encounter.ownerId)
            .document(EncounterDocument.documentId(encounter))
            .set(EncounterDocument.toDocument(encounter).withServerUpdateTime())
            .awaitCompletion()
    }

    // Delete one encounter from its owner's history, and nobody else's.
    suspend fun deleteEncounter(
        ownerId: String,
        encounterId: String,
    ) {
        collection(ownerId).document(EncounterDocument.documentId(encounterId)).delete().awaitCompletion()
    }

    // Delete every encounter with a person, from this user's history only.
    suspend fun deleteAllEncountersWith(
        ownerId: String,
        otherUserId: String,
    ) {
        val documents =
            collection(ownerId)
                .whereEqualTo("otherUserId", otherUserId)
                .get()
                .awaitResult()
                .documents
        if (documents.isEmpty()) return

        val batch = firestore.batch()
        documents.forEach { batch.delete(it.reference) }
        batch.commit().awaitCompletion()
    }

    private fun collection(ownerId: String) = firestore.collection(EncounterDocument.collectionPath(ownerId))
}
