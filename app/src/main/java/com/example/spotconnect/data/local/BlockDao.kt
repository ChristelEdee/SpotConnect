package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockDao {
    // Block a user.
    @Upsert
    suspend fun saveBlock(block: Block)

    // Check if either user blocked the other.
    // A block hides both users from each other, so both directions count.
    @Query(
        "SELECT EXISTS(SELECT 1 FROM block " +
            "WHERE (blockerId = :userA AND blockedId = :userB) " +
            "OR (blockerId = :userB AND blockedId = :userA))",
    )
    suspend fun isBlockedBetween(
        userA: String,
        userB: String,
    ): Boolean

    // Always observe the ids of every user this user blocked.
    // Used to hide those users from History and from the map.
    @Query("SELECT blockedId FROM block WHERE blockerId = :blockerId")
    fun watchBlockedIds(blockerId: String): Flow<List<String>>

    // Always observe the ids of every user that blocked this user.
    // Used to hide those users too, since a block goes both ways.
    @Query("SELECT blockerId FROM block WHERE blockedId = :blockedId")
    fun watchBlockersOf(blockedId: String): Flow<List<String>>

    // Unblock a user.
    @Query("DELETE FROM block WHERE blockerId = :blockerId AND blockedId = :blockedId")
    suspend fun deleteBlock(
        blockerId: String,
        blockedId: String,
    )

    // Delete every block involving a user, in both directions.
    // Used when the user deletes their account.
    @Query("DELETE FROM block WHERE blockerId = :userId OR blockedId = :userId")
    suspend fun deleteBlocksInvolving(userId: String)
}
