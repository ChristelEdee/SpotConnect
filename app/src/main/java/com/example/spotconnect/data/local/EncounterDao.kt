package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EncounterDao {
    // Save a new encounter.
    @Insert
    suspend fun saveEncounter(encounter: Encounter): Long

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
        encounterId: Long,
        ownerId: String,
    )

    // Delete every encounter with a specific person from this user's history.
    // Used when the user blocks someone.
    @Query("DELETE FROM encounter WHERE ownerId = :ownerId AND otherUserId = :otherUserId")
    suspend fun deleteAllEncountersWith(
        ownerId: String,
        otherUserId: String,
    )
}
