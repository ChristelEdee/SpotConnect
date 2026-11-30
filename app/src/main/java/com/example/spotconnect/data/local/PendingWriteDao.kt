package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface PendingWriteDao {
    // Queue a change. Queuing the same row again replaces the earlier intent, which is what a
    // create followed by a delete on the same row should mean.
    @Upsert
    suspend fun save(write: PendingWrite)

    // Everything one user queued, oldest first, so changes reach the cloud in the order they were
    // made. Scoped by user, so nobody's changes are ever sent under another account's session.
    @Query("SELECT * FROM pending_write WHERE userId = :userId ORDER BY queuedAt ASC")
    suspend fun allForUser(userId: String): List<PendingWrite>

    // The changes one user queued for one collection. Used by the cache to leave those rows alone.
    @Query("SELECT * FROM pending_write WHERE collection = :collection AND userId = :userId")
    suspend fun forUser(
        collection: String,
        userId: String,
    ): List<PendingWrite>

    // Forget a change once the cloud has it.
    @Delete
    suspend fun delete(write: PendingWrite)

    /** An acknowledgement must not remove a newer edit queued while the network write was running. */
    @Query(
        "DELETE FROM pending_write WHERE collection = :collection AND documentId = :documentId " +
            "AND relatedId = :relatedId AND userId = :userId AND operation = :operation AND queuedAt = :queuedAt",
    )
    suspend fun deleteIfUnchanged(
        collection: String,
        documentId: String,
        relatedId: String,
        userId: String,
        operation: PendingOperation,
        queuedAt: Long,
    ): Int
}
