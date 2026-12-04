package com.example.spotconnect.data.local

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The upgrades that touch the location tables, run against a database holding the previous
 * version's tables and rows.
 *
 * MigrationTestHelper is not used because this project does not export Room's schema files, so the
 * tables each migration touches are created here exactly as that version created them.
 */
@RunWith(AndroidJUnit4::class)
class SpotDatabaseMigrationTest {
    @Test
    fun version8To9KeepsRowsAndAddsTheNewColumns() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(NAME)

        val helper =
            FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration
                    .builder(context)
                    .name(NAME)
                    .callback(Version8Schema())
                    .build(),
            )
        try {
            val db = helper.writableDatabase

            SpotConnectDatabase.MIGRATION_8_9.migrate(db)

            // An older spot has no other user, so it stays visible rather than disappearing.
            db.query("SELECT otherUserId FROM met_spot WHERE encounterId = 'e1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("", cursor.getString(0))
            }

            // A sighting kept before the upgrade simply has no fix, which reads as "none taken".
            db.query("SELECT latitude, longitude FROM pending_sighting WHERE token = 'token'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
                assertTrue(cursor.isNull(1))
            }
        } finally {
            helper.close()
            context.deleteDatabase(NAME)
        }
    }

    @Test
    fun version9To10MovesTheSpotsIntoTheDatabaseNoBackupIncludes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(NAME)
        context.deleteDatabase(SPOTS_NAME)

        val helper =
            FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration
                    .builder(context)
                    .name(NAME)
                    .callback(Version9Schema())
                    .build(),
            )
        try {
            val db = helper.writableDatabase
            SpotConnectDatabase.migration9To10(context.getDatabasePath(SPOTS_NAME)).migrate(db)

            // The location is gone from the database a backup may copy, in both directions.
            db.query(LOCATION_TABLES).use { cursor -> assertFalse(cursor.moveToFirst()) }
            // Added to version 6 without a bump, so this migration has to create it when missing.
            db.query(DISMISSED_NOTIFICATION).use { cursor -> assertTrue(cursor.moveToFirst()) }
        } finally {
            helper.close()
            context.deleteDatabase(NAME)
        }

        // The new file is shaped exactly like SpotLocationDatabase, so Room adopts it rather than
        // rejecting it, and the rows are still readable through the DAOs the app uses.
        val spotsDb =
            Room
                .databaseBuilder(context, SpotLocationDatabase::class.java, SPOTS_NAME)
                .build()
        try {
            val spot = runBlocking { spotsDb.metSpotDao().watchSpots(OWNER).first() }.single()
            assertEquals("e1", spot.encounterId)
            assertEquals("them", spot.otherUserId)
            assertEquals(45.5, spot.latitude, 0.0)

            val sighting = runBlocking { spotsDb.pendingSightingDao().allForOwner(OWNER) }.single()
            assertEquals("token", sighting.token)
            assertEquals(1000L, sighting.seenAt)
            assertEquals(-73.6, sighting.latitude ?: 0.0, 0.0)
            assertEquals(45.5, sighting.longitude ?: 0.0, 0.0)
        } finally {
            spotsDb.close()
            context.deleteDatabase(SPOTS_NAME)
        }
    }

    /** Version 8's two relevant tables, with one row in each. */
    private class Version8Schema : SupportSQLiteOpenHelper.Callback(8) {
        override fun onCreate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE `met_spot` (`encounterId` TEXT NOT NULL, `ownerId` TEXT NOT NULL, " +
                    "`latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `time` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`encounterId`))",
            )
            db.execSQL("CREATE INDEX `index_met_spot_ownerId` ON `met_spot` (`ownerId`)")
            db.execSQL(
                "CREATE TABLE `pending_sighting` (`ownerId` TEXT NOT NULL, `token` TEXT NOT NULL, " +
                    "`seenAt` INTEGER NOT NULL, PRIMARY KEY(`ownerId`, `token`))",
            )
            db.execSQL("INSERT INTO met_spot VALUES ('e1', 'me', 45.5, -73.6, 1000)")
            db.execSQL("INSERT INTO pending_sighting VALUES ('me', 'token', 1000)")
        }

        override fun onUpgrade(
            db: SupportSQLiteDatabase,
            oldVersion: Int,
            newVersion: Int,
        ) = Unit
    }

    /** Version 9's two location tables, with a fix and a name in the spot and a fix in the sighting. */
    private class Version9Schema : SupportSQLiteOpenHelper.Callback(9) {
        override fun onCreate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE `met_spot` (`encounterId` TEXT NOT NULL, `ownerId` TEXT NOT NULL, " +
                    "`otherUserId` TEXT NOT NULL DEFAULT '', `latitude` REAL NOT NULL, " +
                    "`longitude` REAL NOT NULL, `time` INTEGER NOT NULL, PRIMARY KEY(`encounterId`))",
            )
            db.execSQL("CREATE INDEX `index_met_spot_ownerId` ON `met_spot` (`ownerId`)")
            db.execSQL(
                "CREATE TABLE `pending_sighting` (`ownerId` TEXT NOT NULL, `token` TEXT NOT NULL, " +
                    "`seenAt` INTEGER NOT NULL, `latitude` REAL, `longitude` REAL, " +
                    "PRIMARY KEY(`ownerId`, `token`))",
            )
            db.execSQL("INSERT INTO met_spot VALUES ('e1', 'me', 'them', 45.5, -73.6, 1000)")
            db.execSQL("INSERT INTO pending_sighting VALUES ('me', 'token', 1000, -73.6, 45.5)")
        }

        override fun onUpgrade(
            db: SupportSQLiteDatabase,
            oldVersion: Int,
            newVersion: Int,
        ) = Unit
    }

    private companion object {
        const val NAME = "migration-test.db"
        const val SPOTS_NAME = "migration-test-spots.db"
        const val OWNER = "me"
        const val LOCATION_TABLES =
            "SELECT name FROM sqlite_master WHERE type = 'table' " +
                "AND name IN ('met_spot', 'pending_sighting')"
        const val DISMISSED_NOTIFICATION =
            "SELECT name FROM sqlite_master WHERE type = 'table' " +
                "AND name = 'dismissed_notification'"
    }
}
