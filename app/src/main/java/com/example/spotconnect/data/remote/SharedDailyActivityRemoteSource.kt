package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.SharedDailyActivity
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Publishes owner-written summaries and observes a bounded date range for one accepted friend. */
class SharedDailyActivityRemoteSource(
    private val firestore: FirebaseFirestore,
) {
    suspend fun save(activity: SharedDailyActivity) {
        firestore
            .collection(UserDocument.COLLECTION)
            .document(activity.userId)
            .collection(SharedDailyActivityDocument.COLLECTION)
            .document(activity.date)
            .set(SharedDailyActivityDocument.toDocument(activity).withServerUpdateTime())
            .awaitCompletion()
    }

    /** Permissions are checked by Firestore on each listener, including after a block or removal. */
    fun watchBetween(
        userId: String,
        startDate: String,
        endDate: String,
    ): Flow<List<SharedDailyActivity>> =
        callbackFlow {
            val listener =
                firestore
                    .collection(UserDocument.COLLECTION)
                    .document(userId)
                    .collection(SharedDailyActivityDocument.COLLECTION)
                    .whereGreaterThanOrEqualTo(FieldPath.documentId(), startDate)
                    .whereLessThanOrEqualTo(FieldPath.documentId(), endDate)
                    .orderBy(FieldPath.documentId())
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                        } else {
                            trySend(
                                snapshot?.documents.orEmpty().mapNotNull { document ->
                                    document.data?.let { SharedDailyActivityDocument.fromDocument(userId, document.id, it) }
                                },
                            )
                        }
                    }
            awaitClose { listener.remove() }
        }
}
