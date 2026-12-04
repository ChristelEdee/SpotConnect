package com.example.spotconnect.data.local

import com.example.spotconnect.location.SpotLocation
import kotlinx.coroutines.flow.Flow

/**
 * Records where the user met somebody, and reads those spots back for the Home map.
 *
 * A spot is written only when an encounter was actually saved: [EncounterRepository.saveEncounter]
 * already skips blocked pairs and anyone met inside the cooldown, so a phone heard many times a
 * second still produces at most one fix per person per 30 minutes. Nothing here ever reaches the
 * cloud, so the promise that location stays on the phone holds even though the encounter itself is
 * synced.
 *
 * A meeting only matters for a day: a spot older than [SPOT_RETENTION_MILLIS] is deleted whenever a
 * newer one is written, and once more when the app starts, so the table keeps as little location as
 * the map needs and a phone that stops meeting people does not keep their last meeting place.
 *
 * @param dao the local table; there is no remote counterpart.
 * @param now the clock the retention window is measured against, so a test can move it.
 */
class MetSpotRepository(
    private val dao: MetSpotDao,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /**
     * Watch one user's spots, newest first. Used by Home.
     *
     * The caller removes the users this user blocked, or who blocked them: the owner id alone would
     * keep a blocked person's meeting place on the map after History had already hidden it.
     */
    fun watchSpots(ownerId: String): Flow<List<MetSpot>> = dao.watchSpots(ownerId)

    /**
     * Save where the user was for [encounter].
     *
     * Does nothing when no fix is available: a missing permission, or a phone that has no location
     * at all, simply produces no pin, rather than a guessed one in the wrong place.
     */
    suspend fun recordSpot(
        encounter: Encounter,
        location: SpotLocation?,
    ) {
        val fix = location ?: return
        dao.save(
            MetSpot(
                encounterId = encounter.encounterId,
                ownerId = encounter.ownerId,
                otherUserId = encounter.otherUserId,
                latitude = fix.latitude,
                longitude = fix.longitude,
                time = encounter.time,
            ),
        )
        // Every write is also the moment the table is trimmed, so it never grows past a day of
        // meetings. A fix older than the window (a sighting resolved late) is dropped by the same
        // delete rather than shown as if the meeting had just happened.
        prune()
    }

    /**
     * Drop every spot past the retention window.
     *
     * [recordSpot] calls this on every write; the app also calls it once at start, so a phone that
     * is not meeting anybody does not hold on to the last place it did.
     */
    suspend fun prune() {
        dao.deleteOlderThan(now() - SPOT_RETENTION_MILLIS)
    }

    /** Drop the spot for an encounter the user removed from their history. */
    suspend fun deleteForEncounter(
        encounterId: String,
        ownerId: String,
    ) {
        dao.deleteForEncounter(encounterId, ownerId)
    }

    companion object {
        /** How long a meeting place is kept: long enough for the map to be useful, and no longer. */
        const val SPOT_RETENTION_MILLIS = 24L * 60L * 60L * 1000L
    }
}
