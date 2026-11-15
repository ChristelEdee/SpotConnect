package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface EncounterDao {
    // Save a new encounter.
    @Insert
    suspend fun saveEncounter(encounter: Encounter)

    // Always observe all of one user's encounters.
    // Used by the History screen.
    @Query("SELECT * FROM encounter WHERE ownerId = :ownerId ORDER BY time DESC")
    fun watchAllEncounters(ownerId: String): Flow<List<Encounter>>

    // Always observe a user's encounters since a given time.
    // Used by the History screen.
    @Query("SELECT * FROM encounter WHERE ownerId = :ownerId AND time >= :since ORDER BY time DESC")
    fun watchEncountersSince(
        ownerId: String,
        since: Long,
    ): Flow<List<Encounter>>

    // Always observe how many people a user met since a given time.
    // Used by the Home screen.
    @Query("SELECT COUNT(*) FROM encounter WHERE ownerId = :ownerId AND time >= :since")
    fun watchEncounterCountSince(
        ownerId: String,
        since: Long,
    ): Flow<Int>

    // Check if the user already met this person since a given time.
    // Used for the 30-minute cool-down rule.
    @Query(
        "SELECT EXISTS(SELECT 1 FROM encounter " +
            "WHERE ownerId = :ownerId AND otherUserId = :otherUserId AND time >= :since)",
    )
    suspend fun hasMetSince(
        ownerId: String,
        otherUserId: String,
        since: Long,
    ): Boolean

    // Check if the user has met this person before.
    // Used to allow friend requests only to people you have met already.
    @Query(
        "SELECT EXISTS(SELECT 1 FROM encounter " +
            "WHERE ownerId = :ownerId AND otherUserId = :otherUserId)",
    )
    suspend fun hasEverMet(
        ownerId: String,
        otherUserId: String,
    ): Boolean

    // Delete one encounter from the current user's history ONLY.
    // The other person keeps their own copy.
    @Query("DELETE FROM encounter WHERE encounterId = :encounterId AND ownerId = :ownerId")
    suspend fun deleteEncounter(
        encounterId: String,
        ownerId: String,
    )

    // Every encounter cached for a user. Used by the sync to keep queued rows.
    @Query("SELECT * FROM encounter WHERE ownerId = :ownerId")
    suspend fun getEncountersFor(ownerId: String): List<Encounter>

    // One cached encounter. Used when a queued change is sent to the cloud.
    @Query("SELECT * FROM encounter WHERE encounterId = :encounterId AND ownerId = :ownerId")
    suspend fun getEncounter(
        encounterId: String,
        ownerId: String,
    ): Encounter?

    // Every encounter with one person. Used when the user removes them from their history.
    @Query("SELECT * FROM encounter WHERE ownerId = :ownerId AND otherUserId = :otherUserId")
    suspend fun getEncountersWith(
        ownerId: String,
        otherUserId: String,
    ): List<Encounter>

    // Save a batch of encounters, replacing any copy already cached.
    // Used by the sync that mirrors the cloud into this cache.
    @Upsert
    suspend fun saveEncounters(encounters: List<Encounter>)

    // Drop a user's cached encounters before the cloud copies are written back.
    // Used by the sync.
    @Query("DELETE FROM encounter WHERE ownerId = :ownerId")
    suspend fun deleteEncountersFor(ownerId: String)

    // Delete every encounter with a specific person from this user's history.
    // Used when the user blocks someone.
    @Query("DELETE FROM encounter WHERE ownerId = :ownerId AND otherUserId = :otherUserId")
    suspend fun deleteAllEncountersWith(
        ownerId: String,
        otherUserId: String,
    )
}
