package com.example.spotconnect.data.local

import android.content.res.XmlResourceParser
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.spotconnect.R
import com.example.spotconnect.location.MapTiles
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Nothing about where the user has been may leave the phone through a backup.
 *
 * Android backs up files, not tables, which is why the spots have a database of their own: the only
 * thing keeping them on this phone is that both rule files exclude that file. The tile cache counts
 * too, because the tiles that were fetched say which part of the map was looked at. A rule quietly
 * dropped would send either to Google Drive, so both are checked here.
 */
@RunWith(AndroidJUnit4::class)
class LocationBackupRulesTest {
    @Test
    fun theOlderBackupRulesExcludeTheLocationFiles() {
        val excludes = excludesOf(R.xml.backup_rules)
        assertExcluded(excludes.getValue("full-backup-content"))
    }

    @Test
    fun theExtractionRulesExcludeTheLocationFilesFromCloudAndTransfer() {
        val excludes = excludesOf(R.xml.data_extraction_rules)
        assertExcluded(excludes.getValue("cloud-backup"))
        assertExcluded(excludes.getValue("device-transfer"))
    }

    /** The spots database and every sidecar SQLite may write beside it, plus the tile cache. */
    private fun assertExcluded(excluded: Set<String>) {
        val name = SpotLocationDatabase.NAME
        val expected =
            setOf(
                "database:$name",
                "database:$name-journal",
                "database:$name-wal",
                "database:$name-shm",
                "file:${MapTiles.CACHE_DIRECTORY}",
            )
        assertTrue("$expected must all be excluded, found $excluded", excluded.containsAll(expected))
    }

    /** The `domain:path` pairs each rule section excludes, keyed by that section. */
    private fun excludesOf(resId: Int): Map<String, Set<String>> {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val parser = resources.getXml(resId)
        val excludes = mutableMapOf<String, MutableSet<String>>()
        var section = ""
        try {
            var event = parser.eventType
            while (event != XmlResourceParser.END_DOCUMENT) {
                if (event == XmlResourceParser.START_TAG) {
                    when (parser.name) {
                        "cloud-backup", "device-transfer", "full-backup-content" -> section = parser.name
                        "exclude" -> {
                            val domain = parser.getAttributeValue(null, "domain")
                            val path = parser.getAttributeValue(null, "path")
                            if (domain != null && path != null) {
                                excludes.getOrPut(section) { mutableSetOf() }.add("$domain:$path")
                            }
                        }
                    }
                }
                event = parser.next()
            }
        } finally {
            parser.close()
        }
        return excludes
    }
}
