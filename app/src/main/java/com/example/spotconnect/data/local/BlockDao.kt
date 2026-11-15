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

    // One block, or null when this user hasn't blocked that one.
    // Used when a queued change is sent to the cloud.
    @Query("SELECT * FROM block WHERE blockerId = :blockerId AND blockedId = :blockedId")
    suspend fun getBlock(
        blockerId: String,
        blockedId: String,
    ): Block?

    // Every block involving a user, in both directions.
    // Used by the sync to keep queued rows.
    @Query("SELECT * FROM block WHERE blockerId = :userId OR blockedId = :userId")
    suspend fun getBlocksInvolving(userId: String): List<Block>

    // Save a batch of blocks, replacing any copy already cached.
    // Used by the sync that mirrors the cloud into this cache.
    @Upsert
    suspend fun saveBlocks(blocks: List<Block>)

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
