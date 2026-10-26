package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration.Companion.minutes

class EncounterRepository(
    private val encounterDao: EncounterDao,
) {
    private val cooldownMilliseconds = 30.minutes.inWholeMilliseconds

    // Save a new encounter.
    suspend fun saveEncounter(encounter: Encounter): Boolean {
        // An encounter must have two different users.
        require(encounter.ownerId != encounter.otherUserId) { "A user can't meet themselves." }

        // The same pair can only create a new encounter after 30 minutes.
        val cooldownStart = encounter.time - cooldownMilliseconds
        if (encounterDao.hasMetSince(encounter.ownerId, encounter.otherUserId, cooldownStart)) {
            return false
        }

        encounterDao.saveEncounter(encounter)
        return true
    }

    // Watch all of a user's encounters.
    // Used by the History screen.
    fun watchAllEncounters(ownerId: String): Flow<List<Encounter>> = encounterDao.watchAllEncounters(ownerId)

    // Watch a user's encounters since a given time.
    // Used by the History screen.
    fun watchEncountersSince(
        ownerId: String,
        since: Long,
    ): Flow<List<Encounter>> = encounterDao.watchEncountersSince(ownerId, since)

    // Watch how many people a user met since a given time.
    // Used by the Home screen.
    fun watchEncounterCountSince(
        ownerId: String,
        since: Long,
    ): Flow<Int> = encounterDao.watchEncounterCountSince(ownerId, since)

    // Check if the user has met this person at least once.
    suspend fun hasEverMet(
        ownerId: String,
        otherUserId: String,
    ): Boolean = encounterDao.hasEverMet(ownerId, otherUserId)

    // Delete one encounter from the current user's history ONLY.
    suspend fun deleteEncounter(
        encounterId: Long,
        ownerId: String,
    ) = encounterDao.deleteEncounter(encounterId, ownerId)

    // Delete every encounter with a person.
    // Used when blocking someone.
    suspend fun deleteAllEncountersWith(
        ownerId: String,
        otherUserId: String,
    ) = encounterDao.deleteAllEncountersWith(ownerId, otherUserId)
}
