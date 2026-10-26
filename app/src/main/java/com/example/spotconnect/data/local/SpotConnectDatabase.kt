package com.example.spotconnect.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

// https://developer.android.com/training/data-storage/room

@Database(
    entities = [DailyActivity::class, Encounter::class, Friendship::class],
    version = 1,
)
abstract class SpotConnectDatabase : RoomDatabase() {
    abstract fun dailyActivityDao(): DailyActivityDao

    abstract fun encounterDao(): EncounterDao

    abstract fun friendshipDao(): FriendshipDao
}
