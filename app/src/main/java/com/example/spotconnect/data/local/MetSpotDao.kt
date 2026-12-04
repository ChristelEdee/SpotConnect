package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * The spots where the signed-in user met somebody, on this phone only.
 *
 * There is no upsert into the cloud here on purpose: nothing in this file goes near Firestore, and
 * the sync never touches this table.
 */
@Dao
interface MetSpotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(spot: MetSpot)

    // Always observe one user's spots, newest first.
    @Query("SELECT * FROM met_spot WHERE ownerId = :ownerId ORDER BY time DESC")
    fun watchSpots(ownerId: String): Flow<List<MetSpot>>

    // Delete the spot for an encounter that was removed from the user's history.
    @Query("DELETE FROM met_spot WHERE encounterId = :encounterId AND ownerId = :ownerId")
    suspend fun deleteForEncounter(
        encounterId: String,
        ownerId: String,
    )

    // Keep only the last day of meetings. Not scoped to an owner: a row left behind by an account
    // that signed out is still a location, so it goes on the same schedule.
    @Query("DELETE FROM met_spot WHERE time < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)
}
