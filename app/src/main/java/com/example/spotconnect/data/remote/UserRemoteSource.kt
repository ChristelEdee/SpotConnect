package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.User
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * The `users/{uid}` documents.
 *
 * A profile is read one document at a time: the rules allow a signed-in user to fetch the profile
 * of someone they met, but not to list every user. The other person's name comes from here.
 *
 * Writes are the owner's only, which the rules also enforce. A profile written by the app carries
 * an [UPDATED_AT] server timestamp so a later merge can tell which side is newer.
 */
class UserRemoteSource(
    private val firestore: FirebaseFirestore,
) {
    // Always observe a user's profile as it is in the cloud.
    fun watchUser(userId: String): Flow<User?> =
        callbackFlow {
            val registration =
                document(userId).addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    trySend(snapshot?.takeIf { it.exists() }?.data?.let { UserDocument.fromDocument(userId, it) })
                }
            awaitClose { registration.remove() }
        }

    // Read a profile once, for example when a name is needed to show an encounter.
    suspend fun getUser(userId: String): User? {
        val snapshot = document(userId).get().awaitResult()
        if (!snapshot.exists()) return null
        return snapshot.data?.let { UserDocument.fromDocument(userId, it) }
    }

    // Save a profile: the first time, and on every later edit.
    suspend fun saveProfile(user: User) {
        document(user.userId).set(UserDocument.toDocument(user).withServerUpdateTime()).awaitCompletion()
    }

    private fun document(userId: String) = firestore.collection(UserDocument.COLLECTION).document(UserDocument.documentId(userId))
}
