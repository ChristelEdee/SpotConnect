package com.example.spotconnect.data.local

import com.example.spotconnect.data.sync.SyncQueue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** What happened when a user tried to block someone. */
enum class BlockResult {
    BLOCKED,
    CANNOT_BLOCK_SELF,

    /** One of the two users already blocked the other, in either direction. */
    ALREADY_BLOCKED,
}

/**
 * Blocks between users.
 *
 * A block is stored in one direction: [Block.blockerId] blocked [Block.blockedId]. It still hides
 * both users from each other, so every read here looks at both directions.
 *
 * Blocking also removes the friendship or pending request between the two users, because a block is
 * the end of that relationship, not a flag on it.
 */
class BlockRepository(
    private val blockDao: BlockDao,
    private val friendshipDao: FriendshipDao,
    private val syncQueue: SyncQueue,
) {
    // Block a user, and remove whatever friendship or request existed between the two.
    suspend fun blockUser(
        blockerId: String,
        blockedId: String,
        now: Long = System.currentTimeMillis(),
    ): BlockResult {
        if (blockerId == blockedId) {
            return BlockResult.CANNOT_BLOCK_SELF
        }

        // Already blocked in one direction or the other: nothing to add.
        if (blockDao.isBlockedBetween(blockerId, blockedId)) {
            return BlockResult.ALREADY_BLOCKED
        }

        blockDao.saveBlock(
            Block(
                blockerId = blockerId,
                blockedId = blockedId,
                createdAt = now,
            ),
        )
        syncQueue.queueUpsert(SyncCollection.BLOCKS, blockerId, blockerId, blockedId)

        // A block ends the relationship, so the cloud copy of it has to end too.
        val ending = friendshipDao.getFriendshipBetween(blockerId, blockedId)
        friendshipDao.deleteFriendshipBetween(blockerId, blockedId)
        ending?.let {
            syncQueue.queueDelete(SyncCollection.FRIENDSHIPS, blockerId, it.requesterId, it.receiverId)
        }

        return BlockResult.BLOCKED
    }

    // Unblock a user. The friendship is not recreated; they have to meet again.
    suspend fun unblockUser(
        blockerId: String,
        blockedId: String,
    ) {
        blockDao.deleteBlock(blockerId, blockedId)
        syncQueue.queueDelete(SyncCollection.BLOCKS, blockerId, blockerId, blockedId)
    }

    // Check if either user blocked the other.
    suspend fun isBlockedBetween(
        userA: String,
        userB: String,
    ): Boolean = blockDao.isBlockedBetween(userA, userB)

    // Everyone the user must not see: the users they blocked and the users who blocked them.
    // Used to hide encounters from History and from the map.
    fun watchHiddenUserIds(userId: String): Flow<Set<String>> =
        combine(
            blockDao.watchBlockedIds(userId),
            blockDao.watchBlockersOf(userId),
        ) { blocked, blockers -> (blocked + blockers).toSet() }

    // Always observe the users this user blocked.
    // Used by the Settings screen to list and undo blocks.
    fun watchBlockedUserIds(blockerId: String): Flow<List<String>> = blockDao.watchBlockedIds(blockerId)

    // Delete every block involving a user, in both directions.
    // Used when the user deletes their account.
    suspend fun deleteBlocksInvolving(userId: String) = blockDao.deleteBlocksInvolving(userId)
}
