package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Separates each viewer's downloaded summaries from other accounts using the same phone. */
@Entity(tableName = "shared_daily_activity", primaryKeys = ["viewerId", "userId", "date"])
data class CachedSharedDailyActivity(
    val viewerId: String,
    val userId: String,
    val date: String,
    val steps: Int,
    val stepGoal: Int,
) {
    fun summary() = SharedDailyActivity(userId, date, steps, stepGoal)
}

@Dao
interface SharedDailyActivityDao {
    @Upsert suspend fun save(days: List<CachedSharedDailyActivity>)

    @Query("SELECT * FROM shared_daily_activity WHERE viewerId = :viewer AND userId = :user AND date = :date")
    suspend fun get(
        viewer: String,
        user: String,
        date: String,
    ): CachedSharedDailyActivity?

    @Query(
        "SELECT * FROM shared_daily_activity WHERE viewerId = :viewer AND userId IN (:users) " +
            "AND date >= :start AND date <= :end ORDER BY date DESC",
    )
    fun watchBetween(
        viewer: String,
        users: List<String>,
        start: String,
        end: String,
    ): Flow<List<CachedSharedDailyActivity>>

    @Query("DELETE FROM shared_daily_activity WHERE viewerId = :viewer AND userId = :user AND date >= :start AND date <= :end")
    suspend fun deleteBetween(
        viewer: String,
        user: String,
        start: String,
        end: String,
    )

    @Query("DELETE FROM shared_daily_activity WHERE viewerId = :viewer AND userId = :user")
    suspend fun deleteUser(
        viewer: String,
        user: String,
    )

    @Query(
        "DELETE FROM shared_daily_activity WHERE viewerId = :viewer AND userId != :viewer " +
            "AND (userId NOT IN (:allowed) OR date < :start)",
    )
    suspend fun retainFriends(
        viewer: String,
        allowed: List<String>,
        start: String,
    )
}
