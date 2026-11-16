package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PendingSightingDao {
    // Keep a sighting to retry. Hearing the same token again keeps the first time it was heard.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun save(sighting: PendingSighting)

    // One user's sightings still waiting for their token to resolve, oldest first.
    @Query("SELECT * FROM pending_sighting WHERE ownerId = :ownerId ORDER BY seenAt ASC")
    suspend fun allForOwner(ownerId: String): List<PendingSighting>

    // Forget a sighting once it resolved.
    @Query("DELETE FROM pending_sighting WHERE ownerId = :ownerId AND token = :token")
    suspend fun delete(
        ownerId: String,
        token: String,
    )

    // Drop sightings too old to resolve any more: the other phone has rotated its token by then.
    @Query("DELETE FROM pending_sighting WHERE seenAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)

    // Keep only a user's newest sightings, so a busy place offline can't grow the table forever.
    @Query(
        "DELETE FROM pending_sighting WHERE ownerId = :ownerId AND token NOT IN " +
            "(SELECT token FROM pending_sighting WHERE ownerId = :ownerId ORDER BY seenAt DESC LIMIT :keep)",
    )
    suspend fun keepNewest(
        ownerId: String,
        keep: Int,
    )

    // Forget everything a user heard. Used when they sign out.
    @Query("DELETE FROM pending_sighting WHERE ownerId = :ownerId")
    suspend fun deleteForOwner(ownerId: String)
}
