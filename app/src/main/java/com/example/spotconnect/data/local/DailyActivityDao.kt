package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// https://developer.android.com/training/data-storage/room/async-queries

@Dao
interface DailyActivityDao {
    // Save a day's activity.
    @Upsert
    suspend fun saveActivity(activity: DailyActivity)

    // Get one day's activity.
    // Return null if nothing was saved for that day yet.
    @Query("SELECT * FROM daily_activity WHERE userId = :userId AND date = :date")
    suspend fun getActivityForDay(
        userId: String,
        date: String,
    ): DailyActivity?

    // Continuously observe one day's activity.
    // Used in Home Screen to automatically update the UI.
    @Query("SELECT * FROM daily_activity WHERE userId = :userId AND date = :date")
    fun watchActivityForDay(
        userId: String,
        date: String,
    ): Flow<DailyActivity?>

    // Observe the activity for a range of days.
    // Used by the bar chart on the Home Screen.
    @Query(
        "SELECT * FROM daily_activity " +
            "WHERE userId = :userId AND date >= :startDate AND date <= :endDate " +
            "ORDER BY date ASC",
    )
    fun watchActivityBetween(
        userId: String,
        startDate: String,
        endDate: String,
    ): Flow<List<DailyActivity>>
}
