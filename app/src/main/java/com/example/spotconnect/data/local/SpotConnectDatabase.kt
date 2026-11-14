package com.example.spotconnect.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// https://developer.android.com/training/data-storage/room

@Database(
    entities = [
        User::class,
        DailyActivity::class,
        Encounter::class,
        Friendship::class,
        BluetoothToken::class,
        Block::class,
    ],
    version = 2,
    // Schema JSON export is off until a schema directory is configured in the Gradle build.
    exportSchema = false,
)
abstract class SpotConnectDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao

    abstract fun dailyActivityDao(): DailyActivityDao

    abstract fun encounterDao(): EncounterDao

    abstract fun friendshipDao(): FriendshipDao

    abstract fun bluetoothTokenDao(): BluetoothTokenDao

    abstract fun blockDao(): BlockDao

    companion object {
        // Version 2 adds the tables for the rest of the data model: User, BluetoothToken and Block.
        // Only new tables and indices are created, so no existing data has to be copied.
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `user` (" +
                            "`userId` TEXT NOT NULL, " +
                            "`username` TEXT NOT NULL, " +
                            "`displayName` TEXT NOT NULL, " +
                            "`age` INTEGER, " +
                            "`photoUrl` TEXT, " +
                            "`bio` TEXT, " +
                            "`visible` INTEGER NOT NULL, " +
                            "`dailyStepGoal` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`userId`))",
                    )
                    db.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS `index_user_username` " +
                            "ON `user` (`username`)",
                    )

                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `bluetooth_token` (" +
                            "`token` TEXT NOT NULL, " +
                            "`userId` TEXT NOT NULL, " +
                            "`validDate` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`token`))",
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_bluetooth_token_userId` " +
                            "ON `bluetooth_token` (`userId`)",
                    )

                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `block` (" +
                            "`blockerId` TEXT NOT NULL, " +
                            "`blockedId` TEXT NOT NULL, " +
                            "`createdAt` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`blockerId`, `blockedId`))",
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_block_blockedId` " +
                            "ON `block` (`blockedId`)",
                    )
                }
            }
    }
}
