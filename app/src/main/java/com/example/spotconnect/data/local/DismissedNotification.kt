package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** A notification the user dismissed, so it stays hidden after a relaunch of the app. */
@Entity(
    tableName = "dismissed_notification",
    primaryKeys = ["ownerId", "itemId"],
)
data class DismissedNotification(
    val ownerId: String,
    val itemId: String,
    val dismissedAt: Long,
)

@Dao
interface DismissedNotificationDao {
    // Always observe which notifications this user dismissed.
    @Query("SELECT itemId FROM dismissed_notification WHERE ownerId = :ownerId")
    fun watchDismissedIds(ownerId: String): Flow<List<String>>

    // Dismiss one notification, or every one of them for Clear all.
    @Upsert
    suspend fun saveDismissed(items: List<DismissedNotification>)

    // Forget old dismissals: their notifications have expired after 48 hours anyway.
    @Query("DELETE FROM dismissed_notification WHERE ownerId = :ownerId AND dismissedAt < :before")
    suspend fun deleteDismissedBefore(
        ownerId: String,
        before: Long,
    )
}
