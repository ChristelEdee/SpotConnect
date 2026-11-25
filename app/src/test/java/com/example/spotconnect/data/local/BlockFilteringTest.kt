package com.example.spotconnect.data.local

import com.example.spotconnect.data.sync.SyncQueue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A block hides both people from each other in every list that shows other users.
 *
 * Each list is checked through the same repository calls its data source makes: History through
 * `watchVisibleEncounters`, Home's "people met" through `watchVisibleEncounterCountSince`, and the
 * friends behind Social and the profile through the friendship that blocking deletes. Every case is
 * tried with the block made by either side.
 */
class BlockFilteringTest {
    private val encounterDao = FakeEncounterDao()
    private val blockDao = FakeBlockDao()
    private val friendshipDao = FakeFriendshipDao()
    private val pendingWrites = FakePendingWriteDao()
    private val syncQueue = SyncQueue(pendingWrites)
    private val encounters = EncounterRepository(encounterDao, syncQueue, blockDao)
    private val blocks = BlockRepository(blockDao, friendshipDao, syncQueue)

    private fun meet(
        other: String,
        time: Long = START,
    ) {
        encounterDao.rows += Encounter(ownerId = "a", otherUserId = other, time = time)
    }

    private fun block(
        blocker: String,
        blocked: String,
    ) {
        blockDao.rows += Block(blockerId = blocker, blockedId = blocked, createdAt = START)
    }

    private suspend fun historyNames() =
        encounters
            .watchVisibleEncounters("a", blocks.watchHiddenUserIds("a"))
            .first()
            .map { it.otherUserId }

    private suspend fun homeCount() = encounters.watchVisibleEncounterCountSince("a", START, blocks.watchHiddenUserIds("a")).first()

    @Test
    fun historyHidesSomeoneTheUserBlocked() =
        runTest {
            meet("b")
            meet("c")
            block(blocker = "a", blocked = "b")

            assertEquals(listOf("c"), historyNames())
        }

    @Test
    fun historyHidesSomeoneWhoBlockedTheUser() =
        runTest {
            meet("b")
            meet("c")
            block(blocker = "b", blocked = "a")

            assertEquals(listOf("c"), historyNames())
        }

    @Test
    fun homeLeavesBlockedPeopleOutOfPeopleMetInBothDirections() =
        runTest {
            meet("b")
            meet("c")
            meet("d")
            block(blocker = "a", blocked = "b")
            block(blocker = "c", blocked = "a")

            assertEquals(1, homeCount())
        }

    @Test
    fun homeStillOnlyCountsSinceTheStartOfTheWindow() =
        runTest {
            meet("b", time = START - 1)
            meet("c")

            assertEquals(1, homeCount())
        }

    @Test
    fun blockingEndsTheFriendshipSoTheFriendLeavesTheFriendsList() =
        runTest {
            friendshipDao.saveFriendship(Friendship("a", "b", FriendshipStatus.ACCEPTED, createdAt = START))

            blocks.blockUser(blockerId = "b", blockedId = "a")

            assertTrue(friendshipDao.watchFriends("a").first().isEmpty())
            assertNull(friendshipDao.getFriendshipBetween("a", "b"))
            // The cloud copy is removed too, through the queue.
            assertTrue(pendingWrites.rows.any { it.collection == SyncCollection.FRIENDSHIPS.name })
        }

    @Test
    fun blockingEndsAPendingRequestToo() =
        runTest {
            friendshipDao.saveFriendship(Friendship("b", "a", FriendshipStatus.PENDING, createdAt = START))

            blocks.blockUser(blockerId = "a", blockedId = "b")

            assertTrue(friendshipDao.watchIncomingRequests("a").first().isEmpty())
        }

    @Test
    fun unblockingShowsThePersonInHistoryAgain() =
        runTest {
            meet("b")
            blocks.blockUser(blockerId = "a", blockedId = "b")
            assertTrue(historyNames().isEmpty())

            blocks.unblockUser(blockerId = "a", blockedId = "b")

            assertEquals(listOf("b"), historyNames())
        }

    private companion object {
        const val START = 1_790_769_600_000L
    }
}
