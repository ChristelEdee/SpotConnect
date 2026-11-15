package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FriendshipDao {
    // Save a new friend request.
    @Upsert
    suspend fun saveFriendship(friendship: Friendship): Long

    // Every friendship cached for a user, in both directions. Used by the sync to keep queued rows.
    @Query("SELECT * FROM friendship WHERE requesterId = :userId OR receiverId = :userId")
    suspend fun getFriendshipsInvolving(userId: String): List<Friendship>

    // Save a batch of friendships, replacing any copy already cached.
    // Used by the sync that mirrors the cloud into this cache.
    @Upsert
    suspend fun saveFriendships(friendships: List<Friendship>)

    // Drop every cached friendship involving a user, in both directions, before the cloud copies
    // are written back. Used by the sync.
    @Query("DELETE FROM friendship WHERE requesterId = :userId OR receiverId = :userId")
    suspend fun deleteFriendshipsInvolving(userId: String)

    // Only one friendship can exist between two users.
    @Query(
        "SELECT * FROM friendship " +
            "WHERE (requesterId = :userA AND receiverId = :userB) " +
            "OR (requesterId = :userB AND receiverId = :userA) " +
            "LIMIT 1",
    )
    suspend fun getFriendshipBetween(
        userA: String,
        userB: String,
    ): Friendship?

    // Change the status of a request. From Pending to Accepted or Declined.
    @Query(
        "UPDATE friendship SET status = :status " +
            "WHERE requesterId = :requesterId AND receiverId = :receiverId",
    )
    suspend fun updateStatus(
        requesterId: String,
        receiverId: String,
        status: FriendshipStatus,
    )

    // Delete a friendship or a request.
    @Query("DELETE FROM friendship WHERE requesterId = :requesterId AND receiverId = :receiverId")
    suspend fun deleteFriendship(
        requesterId: String,
        receiverId: String,
    )

    // Delete whatever friendship or request exists between two users, whichever way it was sent.
    // Used when blocking someone, since a block ends the relationship in both directions.
    @Query(
        "DELETE FROM friendship " +
            "WHERE (requesterId = :userA AND receiverId = :userB) " +
            "OR (requesterId = :userB AND receiverId = :userA)",
    )
    suspend fun deleteFriendshipBetween(
        userA: String,
        userB: String,
    )

    // Always observe requests this user RECEIVED that are still pending.
    // Used by the Requests tab.
    @Query(
        "SELECT * FROM friendship " +
            "WHERE receiverId = :userId AND status = 'PENDING' " +
            "ORDER BY createdAt DESC",
    )
    fun watchIncomingRequests(userId: String): Flow<List<Friendship>>

    // Always observe requests this user SENT that are still pending.
    // Used by the Requests tab.
    @Query(
        "SELECT * FROM friendship " +
            "WHERE requesterId = :userId AND status = 'PENDING' " +
            "ORDER BY createdAt DESC",
    )
    fun watchOutgoingRequests(userId: String): Flow<List<Friendship>>

    // Always observe the current user's friends.
    // Used by the Profile screen.
    @Query(
        "SELECT * FROM friendship " +
            "WHERE (requesterId = :userId OR receiverId = :userId) " +
            "AND status = 'ACCEPTED'",
    )
    fun watchFriends(userId: String): Flow<List<Friendship>>
}
