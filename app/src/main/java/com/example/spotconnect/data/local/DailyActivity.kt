package com.example.spotconnect.data.local

import androidx.room.Entity

@Entity(
    tableName = "daily_activity",
    // The combination of the userID and the date must be unique.
    primaryKeys = ["userId", "date"],
)
data class DailyActivity(
    val userId: String,
    val date: String,
    val steps: Int = 0,
    val activeMinutes: Int = 0,
    val peopleMet: Int = 0,
)
