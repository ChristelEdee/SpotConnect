package com.example.spotconnect.data.local

import com.example.spotconnect.data.sync.SyncQueue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.time.Duration.Companion.minutes

class EncounterRepository(
    private val encounterDao: EncounterDao,
    private val syncQueue: SyncQueue,
    private val blockDao: BlockDao,
    // The spot recorded for an encounter, removed with it. Defaulted so a test that does not care
    // about the map needs no stub.
    private val deleteSpot: suspend (encounterId: String, ownerId: String) -> Unit = { _, _ -> },
) {
    private val cooldownMilliseconds = 30.minutes.inWholeMilliseconds

    // Save a new encounter. Returns false when it was not saved because of the cooldown or a block.
    suspend fun saveEncounter(encounter: Encounter): Boolean {
        // An encounter must have two different users.
        require(encounter.ownerId != encounter.otherUserId) { "A user can't meet themselves." }

        // The same pair can only create a new encounter after 30 minutes.
        // Checked first: a nearby phone is heard many times a second, and this is what stops most of them.
        val cooldownStart = encounter.time - cooldownMilliseconds
        if (encounterDao.hasMetSince(encounter.ownerId, encounter.otherUserId, cooldownStart)) {
            return false
        }

        // A block in either direction means the two can't detect each other, so nothing is recorded
        // (or sent to the cloud), rather than recorded and only hidden from History.
        if (blockDao.isBlockedBetween(encounter.ownerId, encounter.otherUserId)) {
            return false
        }

        encounterDao.saveEncounter(encounter)
        syncQueue.queueUpsert(SyncCollection.ENCOUNTERS, encounter.ownerId, encounter.encounterId)
        return true
    }

    // Watch all of a user's encounters.
    // Used by the History screen.
    fun watchAllEncounters(ownerId: String): Flow<List<Encounter>> = encounterDao.watchAllEncounters(ownerId)

    // Watch the encounters to show in History: the user's own, minus anyone hidden by a block.
    // A block hides both users from each other, so pass both directions.
    // Used by the History screen.
    fun watchVisibleEncounters(
        ownerId: String,
        hiddenUserIds: Flow<Set<String>>,
    ): Flow<List<Encounter>> =
        combine(
            encounterDao.watchAllEncounters(ownerId),
            hiddenUserIds,
        ) { encounters, hidden ->
            encounters.filterNot { it.otherUserId in hidden }
        }

    // Watch a user's encounters since a given time.
    // Used by the History screen.
    fun watchEncountersSince(
        ownerId: String,
        since: Long,
    ): Flow<List<Encounter>> = encounterDao.watchEncountersSince(ownerId, since)

    // Watch how many people a user met since a given time.
    fun watchEncounterCountSince(
        ownerId: String,
        since: Long,
    ): Flow<Int> = encounterDao.watchEncounterCountSince(ownerId, since)

    // Watch how many people a user met since a given time, minus anyone hidden by a block.
    // A block hides both users from each other, so pass both directions, as for History.
    // Used by the Home screen.
    fun watchVisibleEncounterCountSince(
        ownerId: String,
        since: Long,
        hiddenUserIds: Flow<Set<String>>,
    ): Flow<Int> =
        combine(
            encounterDao.watchEncountersSince(ownerId, since),
            hiddenUserIds,
        ) { encounters, hidden ->
            encounters.count { it.otherUserId !in hidden }
        }

    // Check if the user has met this person at least once.
    suspend fun hasEverMet(
        ownerId: String,
        otherUserId: String,
    ): Boolean = encounterDao.hasEverMet(ownerId, otherUserId)

    // Delete one encounter from the current user's history ONLY.
    suspend fun deleteEncounter(
        encounterId: String,
        ownerId: String,
    ) {
        encounterDao.deleteEncounter(encounterId, ownerId)
        syncQueue.queueDelete(SyncCollection.ENCOUNTERS, ownerId, encounterId)
        // The pin goes with the encounter: a removed meeting should not stay on the map.
        deleteSpot(encounterId, ownerId)
    }

    // Delete every encounter with a person.
    // A block only hides the person (see watchVisibleEncounters); this is for when the user
    // chooses to remove them from their history for good.
    suspend fun deleteAllEncountersWith(
        ownerId: String,
        otherUserId: String,
    ) {
        val removed = encounterDao.getEncountersWith(ownerId, otherUserId)
        encounterDao.deleteAllEncountersWith(ownerId, otherUserId)
        removed.forEach {
            syncQueue.queueDelete(SyncCollection.ENCOUNTERS, ownerId, it.encounterId)
            deleteSpot(it.encounterId, ownerId)
        }
    }
}
