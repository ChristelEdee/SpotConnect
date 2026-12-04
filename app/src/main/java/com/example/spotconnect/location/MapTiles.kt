package com.example.spotconnect.location

import android.content.Context
import android.preference.PreferenceManager
import com.example.spotconnect.BuildConfig
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.tileprovider.tilesource.XYTileSource
import java.io.File

/**
 * The tiles behind the Home map, and the osmdroid settings a map needs before it is built.
 *
 * These live here rather than in the map composable because osmdroid's User-Agent and cache paths
 * are process-wide: [configure] settles them once, when the app starts, instead of rebuilding global
 * state every time Home is composed.
 *
 * The tiles come from OpenStreetMap's own server, whose [tile usage policy]
 * (https://operations.osmfoundation.org/policies/tiles/) allows normal interactive viewing but blocks
 * clients it cannot identify. Three things keep this app inside it: a User-Agent naming the app and
 * where to reach its author ([userAgent]), a local tile cache ([configure]), and the attribution
 * line HomeScreen draws under the map.
 */
object MapTiles {
    /**
     * Where the tile cache lives under the app's files directory.
     *
     * A cache of the areas viewed on the map is still location, so both backup rule files exclude
     * this directory; `LocationBackupRulesTest` checks they keep doing it.
     */
    const val CACHE_DIRECTORY = "osmdroid"

    /**
     * What every tile request says about this app.
     *
     * The policy refuses clients it cannot identify, so this names the app, its version and the
     * project page, and stays the same between requests and releases. Change the version with the
     * app, but never the product name or the link: rotating those is treated as evasion.
     */
    val userAgent: String = "SpotConnect/${BuildConfig.VERSION_NAME} (+https://github.com/Kube-slide/5A6-group-project)"

    /**
     * OpenStreetMap's standard tiles, declared here rather than taken from `TileSourceFactory.MAPNIK`.
     *
     * MAPNIK's policy carries `FLAG_USER_AGENT_NORMALIZED`, so osmdroid replaces the app's User-Agent
     * with its own internal one, and that value then fails the policy's meaningfulness check, which
     * drops the header altogether: Android's Dalvik string goes out and the tile server answers 403
     * (seen on a device as a wall of "Access blocked" tiles). A policy with no flags sends
     * [userAgent], which is exactly what the policy asks for, and limits this source to two
     * concurrent requests so a single map stays light on the volunteer servers.
     */
    val openStreetMap: XYTileSource =
        XYTileSource(
            "SpotConnectOSM",
            0,
            19,
            256,
            ".png",
            arrayOf("https://tile.openstreetmap.org/"),
            "© OpenStreetMap contributors",
            TileSourcePolicy(2, 0),
        )

    /**
     * Prepares osmdroid for this process: its cache in app-private storage, and this app's User-Agent.
     *
     * Call once from the Application, before any MapView exists. The cache path is set explicitly
     * because, left to its own defaults here, osmdroid picked no writable tile cache at all: every
     * view re-downloaded every tile, which the tile policy does not allow. `load()` goes first
     * because it seeds the paths and stored preferences, and would otherwise reset the User-Agent.
     */
    fun configure(context: Context) {
        val configuration = Configuration.getInstance()
        configuration.load(context, PreferenceManager.getDefaultSharedPreferences(context))
        val basePath = File(context.filesDir, CACHE_DIRECTORY)
        configuration.osmdroidBasePath = basePath
        configuration.osmdroidTileCache = File(basePath, "tiles")
        configuration.userAgentValue = userAgent
    }
}
