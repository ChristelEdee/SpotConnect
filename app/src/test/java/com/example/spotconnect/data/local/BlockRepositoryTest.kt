package com.example.spotconnect.data.local

import com.example.spotconnect.data.sync.SyncQueue
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The block rules from section A.2: a user can't block themselves, only one block can exist between
 * two users, and a block ends their friendship. Unblocking does not bring the friendship back. How a
 * block hides people from each list is covered in [BlockFilteringTest].
 */
class BlockRepositoryTest {
    private val blockDao = FakeBlockDao()
    private val friendshipDao = FakeFriendshipDao()
    private val pendingWrites = FakePendingWriteDao()
    private val blocks = BlockRepository(blockDao, friendshipDao, SyncQueue(pendingWrites))

    @Test
    fun aBlockIsSavedAndQueuedForTheCloud() =
        runTest {
            assertEquals(BlockResult.BLOCKED, blocks.blockUser("a", "b", now = START))

            assertTrue(blocks.isBlockedBetween("a", "b"))
            val queued = pendingWrites.rows.single()
            assertEquals(SyncCollection.BLOCKS.name, queued.collection)
            assertEquals(PendingOperation.UPSERT, queued.operation)
        }

    @Test
    fun aUserCannotBlockThemselves() =
        runTest {
            assertEquals(BlockResult.CANNOT_BLOCK_SELF, blocks.blockUser("a", "a", now = START))
            assertTrue(blockDao.rows.isEmpty())
        }

    @Test
    fun aSecondBlockBetweenTheSameTwoIsRefusedWhoeverMakesIt() =
        runTest {
            blocks.blockUser("a", "b", now = START)

            assertEquals(BlockResult.ALREADY_BLOCKED, blocks.blockUser("a", "b", now = START))
            assertEquals(BlockResult.ALREADY_BLOCKED, blocks.blockUser("b", "a", now = START))
            assertEquals(1, blockDao.rows.size)
        }

    @Test
    fun unblockingRemovesTheBlockButNotTheEndedFriendship() =
        runTest {
            friendshipDao.saveFriendship(Friendship("a", "b", FriendshipStatus.ACCEPTED, createdAt = START))
            blocks.blockUser("a", "b", now = START)

            blocks.unblockUser("a", "b")

            assertFalse(blocks.isBlockedBetween("a", "b"))
            assertNull(friendshipDao.getFriendshipBetween("a", "b"))
            assertEquals(PendingOperation.DELETE, pendingWrites.rows.last { it.collection == SyncCollection.BLOCKS.name }.operation)
        }

    private companion object {
        const val START = 1_790_769_600_000L
    }
}
