package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.BluetoothToken
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * The `tokens/{token}` documents.
 *
 * Discovery starts from a token seen over Bluetooth, so a token is read by id and resolves to the
 * user who owns it. Nobody can list the collection, and only the owner can write or delete a token,
 * which the rules enforce.
 *
 * Tokens expire and are not trusted past [BluetoothToken.validDate] even if the document is still
 * there: the cleanup that removes expired documents runs separately.
 */
class BluetoothTokenRemoteSource(
    private val firestore: FirebaseFirestore,
) {
    // The user a token belongs to, or null when the token is unknown or expired.
    suspend fun userIdForToken(
        token: String,
        now: Long = System.currentTimeMillis(),
    ): String? {
        val snapshot = document(token).get().awaitResult()
        if (!snapshot.exists()) return null

        val stored = snapshot.data?.let { BluetoothTokenDocument.fromDocument(token, it) } ?: return null
        return stored.userId.takeIf { stored.validDate > now }
    }

    // Publish a token so other phones can resolve it to this user.
    suspend fun saveToken(token: BluetoothToken) {
        document(token.token)
            .set(BluetoothTokenDocument.toDocument(token).withServerUpdateTime())
            .awaitCompletion()
    }

    // Always observe a user's tokens, for example to notice that one was revoked.
    fun watchTokens(userId: String): Flow<List<BluetoothToken>> =
        callbackFlow {
            val registration =
                firestore
                    .collection(BluetoothTokenDocument.COLLECTION)
                    .whereEqualTo("userId", userId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        val tokens =
                            snapshot
                                ?.documents
                                ?.mapNotNull { document ->
                                    document.data?.let { BluetoothTokenDocument.fromDocument(document.id, it) }
                                }.orEmpty()
                        trySend(tokens)
                    }
            awaitClose { registration.remove() }
        }

    // Remove one token, for example when it expires or is rotated.
    suspend fun deleteToken(token: String) {
        document(token).delete().awaitCompletion()
    }

    // Remove every token a user published, for example when they sign out.
    suspend fun deleteTokensForUser(userId: String) {
        val documents =
            firestore
                .collection(BluetoothTokenDocument.COLLECTION)
                .whereEqualTo("userId", userId)
                .get()
                .awaitResult()
                .documents
        if (documents.isEmpty()) return

        val batch = firestore.batch()
        documents.forEach { batch.delete(it.reference) }
        batch.commit().awaitCompletion()
    }

    private fun document(token: String) = firestore.collection(BluetoothTokenDocument.COLLECTION).document(token)
}
