package com.example.spotconnect.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The location this app keeps: where the user met somebody, and the fix taken with a sighting that
 * still has to be resolved.
 *
 * It is a database of its own rather than tables in [SpotConnectDatabase] for one reason: Android
 * backs up files, not tables. Both backup rule files (`res/xml/backup_rules.xml` for Android 11 and
 * older, `res/xml/data_extraction_rules.xml` for Android 12 and newer) exclude this file and the
 * `-journal`, `-wal` and `-shm` files beside it from cloud backup and from device transfer, so a
 * spot can never be carried off the phone by a backup, while the cached profile, encounters and
 * everything else in [SpotConnectDatabase] still may be.
 *
 * Version 10 of [SpotConnectDatabase] moved the two tables here; see
 * [SpotConnectDatabase.migration9To10].
 */
@Database(
    entities = [MetSpot::class, PendingSighting::class],
    version = 1,
    exportSchema = false,
)
abstract class SpotLocationDatabase : RoomDatabase() {
    abstract fun metSpotDao(): MetSpotDao

    abstract fun pendingSightingDao(): PendingSightingDao

    companion object {
        /**
         * The file name the backup rules exclude. Changing it means changing both rule files too;
         * `LocationBackupRulesTest` fails if they stop matching.
         */
        const val NAME = "spotconnect_spots.db"
    }
}
