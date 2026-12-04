package com.example.spotconnect.location

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.osmdroid.tileprovider.tilesource.TileSourceFactory

/**
 * The tile server answers 403 to clients that do not identify themselves, and osmdroid decides
 * whether to send the app's User-Agent from the tile source's policy. These assertions are the
 * regression guard for the wall of "Access blocked" tiles that the app shipped once.
 */
class MapTilesTest {
    @Test
    fun theMapTilesSendThisAppsUserAgent() {
        val policy = MapTiles.openStreetMap.tileSourcePolicy

        assertFalse("osmdroid must not swap the app's User-Agent for its own", policy.normalizesUserAgent())
        assertTrue(policy.acceptsUserAgent(MapTiles.userAgent))
    }

    @Test
    fun mapnikWouldHaveSwallowedThatUserAgent() {
        // The trap the custom source avoids: MAPNIK normalises the User-Agent, the normalised value
        // then fails its own policy, and osmdroid drops the header, so Dalvik's string goes out.
        assertTrue(TileSourceFactory.MAPNIK.tileSourcePolicy.normalizesUserAgent())
    }
}
