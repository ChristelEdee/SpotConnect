package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow

class DailyActivityRepository(
    private val dailyActivityDao: DailyActivityDao,
) {
    // Save a day's activity.
    suspend fun saveActivity(activity: DailyActivity) {
        require(activity.steps >= 0) { "Steps can't be negative." }
        require(activity.activeMinutes >= 0) { "Active minutes can't be negative." }
        require(activity.peopleMet >= 0) { "People met can't be negative." }
        dailyActivityDao.saveActivity(activity)
    }

    // Get one day's activity, or null if nothing was saved yet.
    suspend fun getActivityForDay(
        userId: String,
        date: String,
    ): DailyActivity? = dailyActivityDao.getActivityForDay(userId, date)

    // Watch one day's activity.
    // Used by the Home screen.
    fun watchActivityForDay(
        userId: String,
        date: String,
    ): Flow<DailyActivity?> = dailyActivityDao.watchActivityForDay(userId, date)

    // Watch a range of days.
    // Used by the Home screen.
    fun watchActivityBetween(
        userId: String,
        startDate: String,
        endDate: String,
    ): Flow<List<DailyActivity>> = dailyActivityDao.watchActivityBetween(userId, startDate, endDate)
}
