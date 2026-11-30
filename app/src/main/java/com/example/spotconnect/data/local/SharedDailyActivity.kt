package com.example.spotconnect.data.local

/** A daily total shared with accepted friends; the owner id comes from the document path. */
data class SharedDailyActivity(
    val userId: String,
    val date: String,
    val steps: Int,
    val stepGoal: Int,
)
