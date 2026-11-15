package com.example.spotconnect.data.remote

import com.google.firebase.firestore.FirebaseFirestore

/**
 * The `usernames/{username}` documents: the claim that keeps a username unique across devices.
 *
 * The phone's own table can only enforce uniqueness locally, so two people could otherwise sign up
 * with the same name on different devices. A claim is created once and never rewritten, which the
 * rules also enforce, so the first writer wins.
 */
class UsernameClaimRemoteSource(
    private val firestore: FirebaseFirestore,
) {
    /**
     * Claims [username] for [userId].
     *
     * Returns false when someone else already has it. Claiming a name this user already owns
     * succeeds, so retrying a sign-up that failed halfway is safe.
     *
     * The read and the write happen in one transaction, so two devices claiming the same name at
     * the same moment can't both succeed.
     */
    suspend fun claim(
        username: String,
        userId: String,
    ): Boolean =
        firestore
            .runTransaction { transaction ->
                val reference = document(username)
                val snapshot = transaction.get(reference)
                if (snapshot.exists()) {
                    snapshot.getString(FIELD_USER_ID) == userId
                } else {
                    transaction.set(reference, mapOf(FIELD_USER_ID to userId))
                    true
                }
            }.awaitResult()

    /** The user who owns a username, or null when nobody claimed it. */
    suspend fun ownerOf(username: String): String? {
        val snapshot = document(username).get().awaitResult()
        if (!snapshot.exists()) return null
        return snapshot.getString(FIELD_USER_ID)
    }

    /**
     * Gives a username back, but only if this user owns it.
     *
     * Used when a sign-up claimed a name and then couldn't save the profile: the name must not stay
     * locked to an account that doesn't have it.
     */
    suspend fun release(
        username: String,
        userId: String,
    ) {
        val snapshot = document(username).get().awaitResult()
        if (!snapshot.exists()) return
        if (snapshot.getString(FIELD_USER_ID) == userId) document(username).delete().awaitCompletion()
    }

    private fun document(username: String) = firestore.collection(COLLECTION).document(username)

    private companion object {
        const val COLLECTION = "usernames"
        const val FIELD_USER_ID = "uid"
    }
}
