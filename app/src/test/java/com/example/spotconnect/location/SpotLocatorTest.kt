package com.example.spotconnect.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Which stored fix becomes the pin.
 *
 * The phone usually holds several: a precise GPS fix from a while ago and a coarse network fix from
 * a moment ago. Taking the newest, as the map used to, put the pin where that provider last saw the
 * user rather than where they are.
 */
class SpotLocatorTest {
    private val now = 1_000_000_000L

    @Test
    fun theMostAccurateRecentFixWins() {
        val network = RawFix(latitude = 45.0, longitude = -73.0, time = now - 60_000, accuracyMeters = 900f)
        val gps = RawFix(latitude = 45.1, longitude = -73.1, time = now - 30_000, accuracyMeters = 8f)

        assertEquals(gps, bestFix(listOf(network, gps), now))
    }

    @Test
    fun anOldPreciseFixDoesNotBeatANewerOneOnceItIsStale() {
        val staleGps =
            RawFix(
                latitude = 45.0,
                longitude = -73.0,
                time = now - FRESH_FIX_MAX_AGE_MILLIS - 1,
                accuracyMeters = 5f,
            )
        val recentNetwork =
            RawFix(
                latitude = 45.2,
                longitude = -73.2,
                time = now - FRESH_FIX_MAX_AGE_MILLIS + 1,
                accuracyMeters = 800f,
            )

        assertEquals(recentNetwork, bestFix(listOf(staleGps, recentNetwork), now))
    }

    @Test
    fun theNewestCopyIsUsedWhenEveryFixIsStale() {
        val older = RawFix(45.0, -73.0, time = now - 3 * FRESH_FIX_MAX_AGE_MILLIS, accuracyMeters = 10f)
        val newer = RawFix(45.2, -73.2, time = now - 2 * FRESH_FIX_MAX_AGE_MILLIS, accuracyMeters = 900f)

        assertEquals(newer, bestFix(listOf(older, newer), now))
    }

    @Test
    fun noFixMeansNoPin() {
        assertNull(bestFix(emptyList(), now))
    }
}
