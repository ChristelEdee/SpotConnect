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
        PendingWrite::class,
        PendingSighting::class,
        CachedSharedDailyActivity::class,
        DismissedNotification::class,
    ],
    version = 7,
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

    abstract fun pendingWriteDao(): PendingWriteDao

    abstract fun pendingSightingDao(): PendingSightingDao

    abstract fun sharedDailyActivityDao(): SharedDailyActivityDao

    abstract fun dismissedNotificationDao(): DismissedNotificationDao

    companion object {
        /** Adds a viewer-scoped cache without altering private activity or queued writes. */
        val MIGRATION_6_7 =
            object : Migration(6, 7) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `shared_daily_activity` (" +
                            "`viewerId` TEXT NOT NULL, `userId` TEXT NOT NULL, `date` TEXT NOT NULL, " +
                            "`steps` INTEGER NOT NULL, `stepGoal` INTEGER NOT NULL, PRIMARY KEY(`viewerId`, `userId`, `date`))",
                    )
                }
            }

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

        // Version 3 gives encounters an id the phone creates, so one can be saved offline and keep
        // its id as the Firestore document. Existing rows keep their id, as text.
        val MIGRATION_2_3 =
            object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `encounter_new` (" +
                            "`encounterId` TEXT NOT NULL, " +
                            "`ownerId` TEXT NOT NULL, " +
                            "`otherUserId` TEXT NOT NULL, " +
                            "`time` INTEGER NOT NULL, " +
                            "`areaName` TEXT, " +
                            "PRIMARY KEY(`encounterId`))",
                    )
                    db.execSQL(
                        "INSERT INTO `encounter_new` (encounterId, ownerId, otherUserId, time, areaName) " +
                            "SELECT CAST(`encounterId` AS TEXT), `ownerId`, `otherUserId`, `time`, `areaName` " +
                            "FROM `encounter`",
                    )
                    db.execSQL("DROP TABLE `encounter`")
                    db.execSQL("ALTER TABLE `encounter_new` RENAME TO `encounter`")
                }
            }

        // Version 4 adds the queue of local changes waiting to reach Firestore. Only a new table, so
        // no cached data has to be touched.
        val MIGRATION_3_4 =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `pending_write` (" +
                            "`collection` TEXT NOT NULL, " +
                            "`documentId` TEXT NOT NULL, " +
                            "`relatedId` TEXT NOT NULL, " +
                            "`userId` TEXT NOT NULL, " +
                            "`operation` TEXT NOT NULL, " +
                            "`queuedAt` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`collection`, `documentId`, `relatedId`))",
                    )
                }
            }

        // Version 5 adds the Bluetooth sightings waiting for their token to resolve, so one heard
        // offline still becomes an encounter later. Only a new table, so nothing else is touched.
        val MIGRATION_4_5 =
            object : Migration(4, 5) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `pending_sighting` (" +
                            "`ownerId` TEXT NOT NULL, " +
                            "`token` TEXT NOT NULL, " +
                            "`seenAt` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`ownerId`, `token`))",
                    )
                }
            }

        // Version 6 adds the onboarding flag and adds the notifications the user dismissed, so
        // they stay hidden after a relaunch. Only a new table, so nothing else is touched. Every
        // account already cached on the phone is marked as having seen the welcome pages, so the
        // flow belongs to sign-ups from here on.
        val MIGRATION_5_6 =
            object : Migration(5, 6) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `user` ADD COLUMN `onboarded` INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("UPDATE `user` SET `onboarded` = 1")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `dismissed_notification` (" +
                                "`ownerId` TEXT NOT NULL, " +
                                "`itemId` TEXT NOT NULL, " +
                                "`dismissedAt` INTEGER NOT NULL, " +
                                "PRIMARY KEY(`ownerId`, `itemId`))",
                    )
                }
            }
    }
}