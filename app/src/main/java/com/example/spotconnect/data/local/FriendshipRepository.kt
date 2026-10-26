package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow

enum class FriendRequestResult { SENT, CANNOT_ADD_SELF, NEVER_MET, ALREADY_EXISTS }

class FriendshipRepository(
    private val friendshipDao: FriendshipDao,
    private val encounterRepository: EncounterRepository,
) {
    // Send a friend request to a user.
    suspend fun sendFriendRequest(
        receiverId: String,
        requesterId: String,
    ): FriendRequestResult {
        // A user can't send a request to themselves.
        if (receiverId == requesterId) {
            return FriendRequestResult.CANNOT_ADD_SELF
        }

        // A request can only be sent to someone the user has met at least once.
        if (!encounterRepository.hasEverMet(receiverId, requesterId)) {
            return FriendRequestResult.NEVER_MET
        }

        // Only one friendship record can exist for a pair.
        if (friendshipDao.getFriendshipBetween(receiverId, requesterId) != null) {
            return FriendRequestResult.ALREADY_EXISTS
        }

        val request =
            Friendship(
                requesterId = receiverId,
                receiverId = requesterId,
                createdAt = System.currentTimeMillis(),
            )
        friendshipDao.saveFriendship(request)
        return FriendRequestResult.SENT
    }

    // Accept a request the receiver received.
    suspend fun acceptRequest(
        requesterId: String,
        receiverId: String,
    ) = friendshipDao.updateStatus(requesterId, receiverId, FriendshipStatus.ACCEPTED)

    // Decline a request the receiver received.
    suspend fun declineRequest(
        requesterId: String,
        receiverId: String,
    ) = friendshipDao.updateStatus(requesterId, receiverId, FriendshipStatus.DECLINED)

    // Cancel a request the requester sent.
    suspend fun cancelRequest(
        requesterId: String,
        receiverId: String,
    ) = friendshipDao.deleteFriendship(requesterId, receiverId)

    // Remove a friend.
    suspend fun removeFriend(
        currentUserId: String,
        friendId: String,
    ) {
        // Only delete the friendship record if both users are friends.
        val friendship = friendshipDao.getFriendshipBetween(currentUserId, friendId) ?: return
        friendshipDao.deleteFriendship(friendship.requesterId, friendship.receiverId)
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
