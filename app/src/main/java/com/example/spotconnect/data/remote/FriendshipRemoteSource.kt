package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.Friendship
import com.example.spotconnect.data.local.FriendshipStatus
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine

/**
 * The `friendships/{requesterId}_{receiverId}` documents.
 *
 * Both users read the same document: the requester watches it for an answer, the receiver for the
 * request itself. Only the requester may create it, only the receiver may change its status, and
 * either may delete it, which the rules enforce.
 */
class FriendshipRemoteSource(
    private val firestore: FirebaseFirestore,
) {
    // Requests this user received that are still waiting for an answer.
    fun watchIncomingRequests(userId: String): Flow<List<Friendship>> =
        watchFriendships(
            field = "receiverId",
            userId = userId,
            status = FriendshipStatus.PENDING,
        )

    // Requests this user sent that are still waiting for an answer.
    fun watchOutgoingRequests(userId: String): Flow<List<Friendship>> =
        watchFriendships(
            field = "requesterId",
            userId = userId,
            status = FriendshipStatus.PENDING,
        )

    // This user's friends. A friendship can be stored either way round, so both directions are read.
    fun watchFriends(userId: String): Flow<List<Friendship>> =
        combine(
            watchFriendships("requesterId", userId, FriendshipStatus.ACCEPTED),
            watchFriendships("receiverId", userId, FriendshipStatus.ACCEPTED),
        ) { sent, received -> sent + received }

    // Every friendship involving this user: requests in both directions and accepted friends.
    // Used to fill the Room cache. A document only ever matches one of the queries.
    fun watchFriendships(userId: String): Flow<List<Friendship>> =
        combine(
            watchIncomingRequests(userId),
            watchOutgoingRequests(userId),
            watchFriends(userId),
        ) { incoming, outgoing, friends ->
            (incoming + outgoing + friends).distinctBy { it.requesterId to it.receiverId }
        }

    // Send a request. Only the requester can do this, and it always starts pending.
    suspend fun saveRequest(friendship: Friendship) {
        document(friendship.requesterId, friendship.receiverId)
            .set(FriendshipDocument.toDocument(friendship).withServerUpdateTime())
            .awaitCompletion()
    }

    // Accept or decline a request. Only the receiver can do this.
    suspend fun respondToRequest(
        requesterId: String,
        receiverId: String,
        status: FriendshipStatus,
    ) {
        document(requesterId, receiverId)
            .update(
                mapOf(
                    "status" to status.name,
                    UPDATED_AT to FieldValue.serverTimestamp(),
                ),
            ).awaitCompletion()
    }

    // Cancel a request or end a friendship.
    suspend fun deleteFriendship(
        requesterId: String,
        receiverId: String,
    ) {
        document(requesterId, receiverId).delete().awaitCompletion()
    }

    // Read one friendship, whichever way round it was sent.
    suspend fun getFriendshipBetween(
        userA: String,
        userB: String,
    ): Friendship? {
        val sent = document(userA, userB).get().awaitResult()
        if (sent.exists()) return sent.data?.let { FriendshipDocument.fromDocument(it) }

        val received = document(userB, userA).get().awaitResult()
        return if (received.exists()) received.data?.let { FriendshipDocument.fromDocument(it) } else null
    }

    private fun watchFriendships(
        field: String,
        userId: String,
        status: FriendshipStatus,
    ): Flow<List<Friendship>> =
        callbackFlow {
            val registration =
                firestore
                    .collection(FriendshipDocument.COLLECTION)
                    .whereEqualTo(field, userId)
                    .whereEqualTo("status", status.name)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        val friendships =
                            snapshot
                                ?.documents
                                ?.mapNotNull { document -> document.data?.let { FriendshipDocument.fromDocument(it) } }
                                .orEmpty()
                        trySend(friendships)
                    }
            awaitClose { registration.remove() }
        }

    private fun document(
        requesterId: String,
        receiverId: String,
    ) = firestore.collection(FriendshipDocument.COLLECTION).document(FriendshipDocument.documentId(requesterId, receiverId))
}
