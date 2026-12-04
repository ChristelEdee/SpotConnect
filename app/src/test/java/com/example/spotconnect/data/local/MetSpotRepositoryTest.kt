package com.example.spotconnect.data.local

import com.example.spotconnect.location.SpotLocation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MetSpotRepositoryTest {
    private val dao = FakeDao()
    private var now = 1_000_000_000_000L
    private val repository = MetSpotRepository(dao) { now }
    private val encounter = Encounter(ownerId = "me", otherUserId = "them", time = 1_000L)

    @Test
    fun aFixIsStoredWithTheUserWhoWasMet() =
        runTest {
            repository.recordSpot(encounter, SpotLocation(45.5, -73.6))

            val spot = dao.saved.single()
            assertEquals(encounter.encounterId, spot.encounterId)
            assertEquals("me", spot.ownerId)
            // The other user is what lets a block hide this pin as well as the encounter.
            assertEquals("them", spot.otherUserId)
            assertEquals(45.5, spot.latitude, 0.0)
            assertEquals(-73.6, spot.longitude, 0.0)
            assertEquals(1_000L, spot.time)
        }

    @Test
    fun noFixMeansNoPin() =
        runTest {
            repository.recordSpot(encounter, null)

            assertTrue(dao.saved.isEmpty())
        }

    @Test
    fun writingASpotDropsAnythingOlderThanADay() =
        runTest {
            repository.recordSpot(encounter, SpotLocation(45.5, -73.6))

            assertEquals(listOf(now - DAY), dao.prunedAt)
        }

    @Test
    fun theTableIsPrunedEvenWithoutANewMeeting() =
        runTest {
            repository.prune()

            assertEquals(listOf(now - DAY), dao.prunedAt)
        }

    @Test
    fun deletingAnEncounterDeletesItsPin() =
        runTest {
            repository.deleteForEncounter("e1", "me")

            assertEquals(listOf("e1" to "me"), dao.deleted)
        }

    private class FakeDao : MetSpotDao {
        val saved = mutableListOf<MetSpot>()
        val deleted = mutableListOf<Pair<String, String>>()
        val prunedAt = mutableListOf<Long>()

        override suspend fun save(spot: MetSpot) {
            saved += spot
        }

        override fun watchSpots(ownerId: String): Flow<List<MetSpot>> = flowOf(emptyList())

        override suspend fun deleteForEncounter(
            encounterId: String,
            ownerId: String,
        ) {
            deleted += encounterId to ownerId
        }

        override suspend fun deleteOlderThan(cutoff: Long) {
            prunedAt += cutoff
        }
    }

    private companion object {
        const val DAY = MetSpotRepository.SPOT_RETENTION_MILLIS
    }
}
