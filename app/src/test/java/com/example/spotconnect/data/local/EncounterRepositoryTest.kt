package com.example.spotconnect.data.local

import com.example.spotconnect.data.sync.SyncQueue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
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

    @Test(expected = IllegalArgumentException::class)
    fun aUserCannotMeetThemselves() =
        runTest {
            repository.saveEncounter(met("a", time = START))
        }

    private class FakeEncounterDao : EncounterDao {
        val rows = mutableListOf<Encounter>()

        override suspend fun saveEncounter(encounter: Encounter) {
            rows += encounter
        }

        override suspend fun hasMetSince(
            ownerId: String,
            otherUserId: String,
            since: Long,
        ) = rows.any { it.ownerId == ownerId && it.otherUserId == otherUserId && it.time >= since }

        override suspend fun hasEverMet(
            ownerId: String,
            otherUserId: String,
        ) = rows.any { it.ownerId == ownerId && it.otherUserId == otherUserId }

        override fun watchAllEncounters(ownerId: String): Flow<List<Encounter>> = flowOf(rows.filter { it.ownerId == ownerId })

        override fun watchEncountersSince(
            ownerId: String,
            since: Long,
        ): Flow<List<Encounter>> = flowOf(rows.filter { it.ownerId == ownerId && it.time >= since })

        override fun watchEncounterCountSince(
            ownerId: String,
            since: Long,
        ): Flow<Int> = flowOf(rows.count { it.ownerId == ownerId && it.time >= since })

        override suspend fun deleteEncounter(
            encounterId: String,
            ownerId: String,
        ) {
            rows.removeAll { it.encounterId == encounterId && it.ownerId == ownerId }
        }

        override suspend fun getEncountersFor(ownerId: String) = rows.filter { it.ownerId == ownerId }

        override suspend fun getEncounter(
            encounterId: String,
            ownerId: String,
        ) = rows.firstOrNull { it.encounterId == encounterId && it.ownerId == ownerId }

        override suspend fun getEncountersWith(
            ownerId: String,
            otherUserId: String,
        ) = rows.filter { it.ownerId == ownerId && it.otherUserId == otherUserId }

        override suspend fun saveEncounters(encounters: List<Encounter>) {
            rows += encounters
        }

        override suspend fun deleteEncountersFor(ownerId: String) {
            rows.removeAll { it.ownerId == ownerId }
        }

        override suspend fun deleteAllEncountersWith(
            ownerId: String,
            otherUserId: String,
        ) {
            rows.removeAll { it.ownerId == ownerId && it.otherUserId == otherUserId }
        }
    }

    private class FakeBlockDao : BlockDao {
        val rows = mutableListOf<Block>()

        override suspend fun saveBlock(block: Block) {
            rows += block
        }

        override suspend fun getBlock(
            blockerId: String,
            blockedId: String,
        ) = rows.firstOrNull { it.blockerId == blockerId && it.blockedId == blockedId }

        override suspend fun getBlocksInvolving(userId: String) = rows.filter { it.blockerId == userId || it.blockedId == userId }

        override suspend fun saveBlocks(blocks: List<Block>) {
            rows += blocks
        }

        override suspend fun isBlockedBetween(
            userA: String,
            userB: String,
        ) = rows.any { (it.blockerId == userA && it.blockedId == userB) || (it.blockerId == userB && it.blockedId == userA) }

        override fun watchBlockedIds(blockerId: String): Flow<List<String>> =
            flowOf(rows.filter { it.blockerId == blockerId }.map { it.blockedId })

        override fun watchBlockersOf(blockedId: String): Flow<List<String>> =
            flowOf(rows.filter { it.blockedId == blockedId }.map { it.blockerId })

        override suspend fun deleteBlock(
            blockerId: String,
            blockedId: String,
        ) {
            rows.removeAll { it.blockerId == blockerId && it.blockedId == blockedId }
        }

        override suspend fun deleteBlocksInvolving(userId: String) {
            rows.removeAll { it.blockerId == userId || it.blockedId == userId }
        }
    }

    private class FakePendingWriteDao : PendingWriteDao {
        val rows = mutableListOf<PendingWrite>()

        override suspend fun save(write: PendingWrite) {
            rows.removeAll { it.collection == write.collection && it.key == write.key }
            rows += write
        }

        override suspend fun allForUser(userId: String) = rows.filter { it.userId == userId }.sortedBy { it.queuedAt }

        override suspend fun forUser(
            collection: String,
            userId: String,
        ) = rows.filter { it.collection == collection && it.userId == userId }

        override suspend fun delete(write: PendingWrite) {
            rows.remove(write)
        }
    }

    private companion object {
        const val START = 1_790_769_600_000L
        const val MINUTE = 60_000L
    }
}
