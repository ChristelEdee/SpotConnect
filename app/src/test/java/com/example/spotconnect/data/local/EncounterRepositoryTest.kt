package com.example.spotconnect.data.local

import com.example.spotconnect.data.sync.SyncQueue
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules `EncounterRepository.saveEncounter` applies before an encounter is recorded: the
 * 30-minute cooldown per pair and blocks in either direction. Room is replaced by in-memory DAOs
 * that answer the same questions as its queries.
 */
class EncounterRepositoryTest {
    private val encounterDao = FakeEncounterDao()
    private val blockDao = FakeBlockDao()
    private val pendingWrites = FakePendingWriteDao()
    private val repository = EncounterRepository(encounterDao, SyncQueue(pendingWrites), blockDao)

    private fun met(
        other: String,
        time: Long,
        owner: String = "a",
    ) = Encounter(ownerId = owner, otherUserId = other, time = time)

    @Test
    fun aFirstMeetingIsSavedAndQueuedForTheCloud() =
        runTest {
            val encounter = met("b", time = START)

            assertTrue(repository.saveEncounter(encounter))

            assertEquals(listOf(encounter), encounterDao.rows)
            assertEquals(listOf(encounter.encounterId), pendingWrites.rows.map { it.documentId })
        }

    @Test
    fun theSamePairInsideThirtyMinutesIsSkipped() =
        runTest {
            repository.saveEncounter(met("b", time = START))

            assertFalse(repository.saveEncounter(met("b", time = START + 29 * MINUTE)))

            assertEquals(1, encounterDao.rows.size)
            assertEquals(1, pendingWrites.rows.size)
        }

    @Test
    fun theSamePairIsRecordedAgainOnceThirtyMinutesHavePassed() =
        runTest {
            repository.saveEncounter(met("b", time = START))

            // Exactly 30 minutes later still counts as inside the cooldown; just after it does not.
            assertFalse(repository.saveEncounter(met("b", time = START + 30 * MINUTE)))
            assertTrue(repository.saveEncounter(met("b", time = START + 30 * MINUTE + 1)))

            assertEquals(2, encounterDao.rows.size)
        }

    @Test
    fun theCooldownIsPerPerson() =
        runTest {
            repository.saveEncounter(met("b", time = START))

            assertTrue(repository.saveEncounter(met("c", time = START + MINUTE)))
        }

    @Test
    fun nothingIsRecordedWithSomeoneTheUserBlocked() =
        runTest {
            blockDao.rows += Block(blockerId = "a", blockedId = "b", createdAt = START)

            assertFalse(repository.saveEncounter(met("b", time = START)))

            assertTrue(encounterDao.rows.isEmpty())
            assertTrue(pendingWrites.rows.isEmpty())
        }

    @Test
    fun nothingIsRecordedWithSomeoneWhoBlockedTheUser() =
        runTest {
            blockDao.rows += Block(blockerId = "b", blockedId = "a", createdAt = START)

            assertFalse(repository.saveEncounter(met("b", time = START)))

            assertTrue(encounterDao.rows.isEmpty())
        }

    @Test
    fun aBlockOnlyAffectsThatPair() =
        runTest {
            blockDao.rows += Block(blockerId = "a", blockedId = "b", createdAt = START)

            assertTrue(repository.saveEncounter(met("c", time = START)))
        }

    @Test
    fun deletingAnEncounterOnlyRemovesTheOwnersCopy() =
        runTest {
            val mine = met("b", time = START)
            val theirs = met("a", time = START, owner = "b")
            encounterDao.rows += listOf(mine, theirs)

            repository.deleteEncounter(mine.encounterId, ownerId = "a")
            // Someone else's copy can't be deleted from this account, even by id.
            repository.deleteEncounter(theirs.encounterId, ownerId = "a")

            assertEquals(listOf(theirs), encounterDao.rows)
            // Every queued cloud delete is under the owner's own path, users/a/encounters, so the
            // other person's copy is never touched there either.
            assertTrue(pendingWrites.rows.all { it.userId == "a" && it.operation == PendingOperation.DELETE })
            assertTrue(pendingWrites.rows.any { it.documentId == mine.encounterId })
        }

    @Test
    fun removingEveryEncounterWithSomeoneQueuesEachDelete() =
        runTest {
            repository.saveEncounter(met("b", time = START))
            repository.saveEncounter(met("b", time = START + 31 * MINUTE))
            repository.saveEncounter(met("c", time = START))

            repository.deleteAllEncountersWith(ownerId = "a", otherUserId = "b")

            assertEquals(listOf("c"), encounterDao.rows.map { it.otherUserId })
            assertEquals(2, pendingWrites.rows.count { it.operation == PendingOperation.DELETE })
        }

    @Test(expected = IllegalArgumentException::class)
    fun aUserCannotMeetThemselves() =
        runTest {
            repository.saveEncounter(met("a", time = START))
        }

    private companion object {
        const val START = 1_790_769_600_000L
        const val MINUTE = 60_000L
    }
}
