package com.example.spotconnect.data.local

import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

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
        CachedSharedDailyActivity::class,
        DismissedNotification::class,
    ],
    version = 10,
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

    abstract fun sharedDailyActivityDao(): SharedDailyActivityDao

    abstract fun dismissedNotificationDao(): DismissedNotificationDao

    companion object {
        /**
         * Version 10 takes the location out of this database: `met_spot` and `pending_sighting` move
         * to [SpotLocationDatabase], whose file no backup includes, and are then dropped here so a
         * cloud backup or a device transfer cannot carry them off the phone. The rows are copied
         * first; a copy that fails leaves the map empty rather than an app that will not open.
         *
         * It also creates `dismissed_notification` when it is missing: that table was added to
         * version 6 without a version bump, so a phone that had already reached 6 (or one of this
         * branch's 8 or 9 builds) never received it, and version 10's schema requires it. Every
         * older version passes through this migration, so this is the one place that covers them
         * all.
         */
        fun migration9To10(spotsDatabase: File): Migration =
            object : Migration(9, 10) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    moveSpots(db, spotsDatabase)
                    db.execSQL("DROP TABLE IF EXISTS `met_spot`")
                    db.execSQL("DROP TABLE IF EXISTS `pending_sighting`")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `dismissed_notification` (" +
                            "`ownerId` TEXT NOT NULL, `itemId` TEXT NOT NULL, " +
                            "`dismissedAt` INTEGER NOT NULL, PRIMARY KEY(`ownerId`, `itemId`))",
                    )
                }
            }

        /**
         * Version 8 added where the user met somebody. It stays local only: no queued write, no cloud
         * document, and no existing table is changed. Version 9 adds the other user to that spot, so a
         * block also hides their meeting place, and keeps the fix with a pending sighting, so one
         * resolved later still pins where it was heard.
         */
        val MIGRATION_8_9 =
            object : Migration(8, 9) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE `met_spot` ADD COLUMN `otherUserId` TEXT NOT NULL DEFAULT ''",
                    )
                    db.execSQL("ALTER TABLE `pending_sighting` ADD COLUMN `latitude` REAL")
                    db.execSQL("ALTER TABLE `pending_sighting` ADD COLUMN `longitude` REAL")
                }
            }

        /** Version 8: the local-only table behind the Home map. */
        val MIGRATION_7_8 =
            object : Migration(7, 8) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `met_spot` (" +
                            "`encounterId` TEXT NOT NULL, `ownerId` TEXT NOT NULL, " +
                            "`latitude` REAL NOT NULL, `longitude` REAL NOT NULL, " +
                            "`time` INTEGER NOT NULL, PRIMARY KEY(`encounterId`))",
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_met_spot_ownerId` ON `met_spot` (`ownerId`)")
                }
            }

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

        private const val TAG = "SpotConnectDatabase"

        /**
         * Room adopts an existing database file by validating it against the schema rather than
         * creating it, so the copy has to arrive already shaped exactly like [SpotLocationDatabase]
         * version 1. `SpotDatabaseMigrationTest` opens the result through Room, which fails if these
         * statements drift from the entities.
         */
        private const val CREATE_MET_SPOT =
            "CREATE TABLE IF NOT EXISTS `met_spot` (`encounterId` TEXT NOT NULL, " +
                "`ownerId` TEXT NOT NULL, `otherUserId` TEXT NOT NULL DEFAULT '', `latitude` REAL NOT NULL, " +
                "`longitude` REAL NOT NULL, `time` INTEGER NOT NULL, PRIMARY KEY(`encounterId`))"

        private const val CREATE_MET_SPOT_OWNER_INDEX =
            "CREATE INDEX IF NOT EXISTS `index_met_spot_ownerId` ON `met_spot` (`ownerId`)"

        private const val CREATE_PENDING_SIGHTING =
            "CREATE TABLE IF NOT EXISTS `pending_sighting` (`ownerId` TEXT NOT NULL, " +
                "`token` TEXT NOT NULL, `seenAt` INTEGER NOT NULL, `latitude` REAL, `longitude` REAL, " +
                "PRIMARY KEY(`ownerId`, `token`))"

        /**
         * Copy both tables into [spotsDatabase] without touching this database's transaction: SQLite
         * refuses `ATTACH` inside one, so the destination is written through its own connection.
         * Anything that goes wrong deletes the half-written file: losing pins is better than an app
         * that opens a database Room cannot validate.
         */
        private fun moveSpots(
            source: SupportSQLiteDatabase,
            spotsDatabase: File,
        ) {
            try {
                spotsDatabase.parentFile?.mkdirs()
                SQLiteDatabase.openOrCreateDatabase(spotsDatabase, null).use { spots ->
                    spots.execSQL(CREATE_MET_SPOT)
                    spots.execSQL(CREATE_MET_SPOT_OWNER_INDEX)
                    spots.execSQL(CREATE_PENDING_SIGHTING)
                    // Must match SpotLocationDatabase's @Database version.
                    spots.version = 1

                    source
                        .query(
                            "SELECT encounterId, ownerId, otherUserId, latitude, longitude, time FROM met_spot",
                        ).use { cursor ->
                            while (cursor.moveToNext()) {
                                spots.execSQL(
                                    "INSERT OR REPLACE INTO `met_spot` (`encounterId`, `ownerId`, " +
                                        "`otherUserId`, `latitude`, `longitude`, `time`) " +
                                        "VALUES (?, ?, ?, ?, ?, ?)",
                                    arrayOf<Any?>(
                                        cursor.getString(0),
                                        cursor.getString(1),
                                        cursor.getString(2),
                                        cursor.getDouble(3),
                                        cursor.getDouble(4),
                                        cursor.getLong(5),
                                    ),
                                )
                            }
                        }

                    source
                        .query("SELECT ownerId, token, seenAt, latitude, longitude FROM pending_sighting")
                        .use { cursor ->
                            while (cursor.moveToNext()) {
                                spots.execSQL(
                                    "INSERT OR REPLACE INTO `pending_sighting` (`ownerId`, `token`, " +
                                        "`seenAt`, `latitude`, `longitude`) VALUES (?, ?, ?, ?, ?)",
                                    arrayOf<Any?>(
                                        cursor.getString(0),
                                        cursor.getString(1),
                                        cursor.getLong(2),
                                        if (cursor.isNull(3)) null else cursor.getDouble(3),
                                        if (cursor.isNull(4)) null else cursor.getDouble(4),
                                    ),
                                )
                            }
                        }
                }
            } catch (error: Exception) {
                Log.w(TAG, "could not move the spots to $spotsDatabase; they are dropped", error)
                spotsDatabase.delete()
            }
        }
    }
}
