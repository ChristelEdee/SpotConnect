package com.example.spotconnect.data.local

import com.example.spotconnect.data.sync.SyncQueue
import kotlinx.coroutines.flow.Flow

enum class FriendRequestResult { SENT, CANNOT_ADD_SELF, NEVER_MET, ALREADY_EXISTS, BLOCKED }

class FriendshipRepository(
    private val friendshipDao: FriendshipDao,
    private val encounterRepository: EncounterRepository,
    private val blockRepository: BlockRepository,
    private val syncQueue: SyncQueue,
) {
    // Send a friend request from the current user to someone they have met.
    suspend fun sendFriendRequest(
        currentUserId: String,
        otherUserId: String,
    ): FriendRequestResult {
        // A user can't send a request to themselves.
        if (currentUserId == otherUserId) {
            return FriendRequestResult.CANNOT_ADD_SELF
        }

        // A block in either direction stops a request, because the two users can't see each other.
        if (blockRepository.isBlockedBetween(currentUserId, otherUserId)) {
            return FriendRequestResult.BLOCKED
        }

        // A request can only be sent to someone the user has met at least once.
        if (!encounterRepository.hasEverMet(currentUserId, otherUserId)) {
            return FriendRequestResult.NEVER_MET
        }

        // Only one friendship record can exist for a pair.
        if (friendshipDao.getFriendshipBetween(currentUserId, otherUserId) != null) {
            return FriendRequestResult.ALREADY_EXISTS
        }

        val request =
            Friendship(
                requesterId = currentUserId,
                receiverId = otherUserId,
                createdAt = System.currentTimeMillis(),
            )
        friendshipDao.saveFriendship(request)
        syncQueue.queueUpsert(SyncCollection.FRIENDSHIPS, currentUserId, currentUserId, otherUserId)
        return FriendRequestResult.SENT
    }

    // Accept a request the receiver received.
    suspend fun acceptRequest(
        requesterId: String,
        receiverId: String,
    ) {
        friendshipDao.updateStatus(requesterId, receiverId, FriendshipStatus.ACCEPTED)
        syncQueue.queueUpsert(SyncCollection.FRIENDSHIPS, receiverId, requesterId, receiverId)
    }

    // Decline a request the receiver received.
    suspend fun declineRequest(
        requesterId: String,
        receiverId: String,
    ) {
        friendshipDao.updateStatus(requesterId, receiverId, FriendshipStatus.DECLINED)
        syncQueue.queueUpsert(SyncCollection.FRIENDSHIPS, receiverId, requesterId, receiverId)
    }

    // Cancel a request the requester sent.
    suspend fun cancelRequest(
        requesterId: String,
        receiverId: String,
    ) {
        friendshipDao.deleteFriendship(requesterId, receiverId)
        syncQueue.queueDelete(SyncCollection.FRIENDSHIPS, requesterId, requesterId, receiverId)
    }

    // Remove a friend.
    suspend fun removeFriend(
        currentUserId: String,
        friendId: String,
    ) {
        // Only delete the friendship record if both users are friends.
        val friendship = friendshipDao.getFriendshipBetween(currentUserId, friendId) ?: return
        friendshipDao.deleteFriendship(friendship.requesterId, friendship.receiverId)
        syncQueue.queueDelete(
            SyncCollection.FRIENDSHIPS,
            currentUserId,
            friendship.requesterId,
            friendship.receiverId,
        )
    }

    // Watch requests the current user received that are still pending.
    // Used by the Requests tab.
    fun watchIncomingRequests(currentUserId: String): Flow<List<Friendship>> = friendshipDao.watchIncomingRequests(currentUserId)

    // Watch requests the current user sent that are still pending.
    // Used by the Requests tab.
    fun watchOutgoingRequests(currentUserId: String): Flow<List<Friendship>> = friendshipDao.watchOutgoingRequests(currentUserId)

    // Watch the current user's friends.
    // Used by the Profile screen.
    fun watchFriends(currentUserId: String): Flow<List<Friendship>> = friendshipDao.watchFriends(currentUserId)
}
