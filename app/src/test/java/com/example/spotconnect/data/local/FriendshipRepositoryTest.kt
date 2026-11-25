package com.example.spotconnect.data.local

import com.example.spotconnect.data.sync.SyncQueue
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The friend request rules from section A.2 of the design document: a request only goes to someone
 * the user has met, never to themselves, never across a block, and only one friendship record can
 * exist for a pair. Then what accepting, declining, cancelling and removing do to that record.
 */
class FriendshipRepositoryTest {
    private val encounterDao = FakeEncounterDao()
    private val blockDao = FakeBlockDao()
    private val friendshipDao = FakeFriendshipDao()
    private val pendingWrites = FakePendingWriteDao()
    private val syncQueue = SyncQueue(pendingWrites)
    private val friendships =
        FriendshipRepository(
            friendshipDao,
            EncounterRepository(encounterDao, syncQueue, blockDao),
            BlockRepository(blockDao, friendshipDao, syncQueue),
            syncQueue,
        )

    private fun met(other: String) {
        encounterDao.rows += Encounter(ownerId = "a", otherUserId = other, time = START)
    }

    private fun friendship(
        requester: String,
        receiver: String,
        status: FriendshipStatus,
    ) {
        friendshipDao.rows.value += Friendship(requester, receiver, status, createdAt = START)
    }

    private fun queuedFriendshipWrites() = pendingWrites.rows.filter { it.collection == SyncCollection.FRIENDSHIPS.name }

    @Test
    fun aRequestToSomeoneMetIsSavedAsPendingAndQueued() =
        runTest {
            met("b")

            assertEquals(FriendRequestResult.SENT, friendships.sendFriendRequest("a", "b"))

            val saved = friendshipDao.getFriendshipBetween("a", "b")
            assertEquals("a", saved?.requesterId)
            assertEquals(FriendshipStatus.PENDING, saved?.status)
            assertEquals(PendingOperation.UPSERT, queuedFriendshipWrites().single().operation)
        }

    @Test
    fun aUserCannotSendARequestToThemselves() =
        runTest {
            assertEquals(FriendRequestResult.CANNOT_ADD_SELF, friendships.sendFriendRequest("a", "a"))
            assertTrue(friendshipDao.rows.value.isEmpty())
        }

    @Test
    fun aRequestNeedsAnEncounterFirst() =
        runTest {
            assertEquals(FriendRequestResult.NEVER_MET, friendships.sendFriendRequest("a", "b"))
            assertTrue(friendshipDao.rows.value.isEmpty())
            assertTrue(pendingWrites.rows.isEmpty())
        }

    @Test
    fun aBlockInEitherDirectionStopsARequest() =
        runTest {
            met("b")
            met("c")
            blockDao.rows += Block(blockerId = "a", blockedId = "b", createdAt = START)
            blockDao.rows += Block(blockerId = "c", blockedId = "a", createdAt = START)

            assertEquals(FriendRequestResult.BLOCKED, friendships.sendFriendRequest("a", "b"))
            assertEquals(FriendRequestResult.BLOCKED, friendships.sendFriendRequest("a", "c"))
            assertTrue(friendshipDao.rows.value.isEmpty())
        }

    @Test
    fun onlyOneFriendshipRecordCanExistForAPair() =
        runTest {
            met("b")
            met("c")
            met("d")
            friendship("a", "b", FriendshipStatus.PENDING)
            // A request the other person already sent counts too.
            friendship("c", "a", FriendshipStatus.PENDING)
            friendship("a", "d", FriendshipStatus.ACCEPTED)

            assertEquals(FriendRequestResult.ALREADY_EXISTS, friendships.sendFriendRequest("a", "b"))
            assertEquals(FriendRequestResult.ALREADY_EXISTS, friendships.sendFriendRequest("a", "c"))
            assertEquals(FriendRequestResult.ALREADY_EXISTS, friendships.sendFriendRequest("a", "d"))
            assertEquals(3, friendshipDao.rows.value.size)
        }

    @Test
    fun acceptingMakesThemFriendsAndQueuesIt() =
        runTest {
            friendship("b", "a", FriendshipStatus.PENDING)

            friendships.acceptRequest(requesterId = "b", receiverId = "a")

            assertEquals(FriendshipStatus.ACCEPTED, friendshipDao.getFriendshipBetween("a", "b")?.status)
            assertEquals(
                listOf("b"),
                friendshipDao.rows.value
                    .filter { it.status == FriendshipStatus.ACCEPTED }
                    .map { it.requesterId },
            )
            assertEquals("a", queuedFriendshipWrites().single().userId)
        }

    @Test
    fun decliningKeepsTheRecordAsDeclined() =
        runTest {
            friendship("b", "a", FriendshipStatus.PENDING)

            friendships.declineRequest(requesterId = "b", receiverId = "a")

            assertEquals(FriendshipStatus.DECLINED, friendshipDao.getFriendshipBetween("a", "b")?.status)
        }

    @Test
    fun cancellingASentRequestRemovesIt() =
        runTest {
            friendship("a", "b", FriendshipStatus.PENDING)

            friendships.cancelRequest(requesterId = "a", receiverId = "b")

            assertNull(friendshipDao.getFriendshipBetween("a", "b"))
            assertEquals(PendingOperation.DELETE, queuedFriendshipWrites().single().operation)
        }

    @Test
    fun eitherFriendCanEndTheFriendship() =
        runTest {
            friendship("b", "a", FriendshipStatus.ACCEPTED)

            // "a" received the request but can still end the friendship.
            friendships.removeFriend(currentUserId = "a", friendId = "b")

            assertNull(friendshipDao.getFriendshipBetween("a", "b"))
            assertEquals(PendingOperation.DELETE, queuedFriendshipWrites().single().operation)
        }

    @Test
    fun removingSomeoneWhoIsNotAFriendDoesNothing() =
        runTest {
            friendships.removeFriend(currentUserId = "a", friendId = "b")

            assertTrue(pendingWrites.rows.isEmpty())
        }

    private companion object {
        const val START = 1_790_769_600_000L
    }
}
