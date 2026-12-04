package com.example.spotconnect.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** A fix on the map: where the phone was, in degrees. */
data class SpotLocation(
    val latitude: Double,
    val longitude: Double,
)

/**
 * Reads where the phone is, for the one purpose of pinning a spot on the Home map.
 *
 * It is an interface with no Android types in its signature so the encounter pipeline can be tested
 * without a phone, and so nothing in the data layer can reach a location provider by accident.
 */
fun interface SpotLocator {
    /** The best fix available now, or null when there is none or the grant is missing. */
    suspend fun currentLocation(): SpotLocation?
}

/**
 * Whether a fix is possible at all: the location grant is present and location is on in Settings.
 *
 * Home uses this to explain itself instead of drawing a map that can never show the user. A refused
 * grant and the phone-wide switch mean the same thing to the user — either is turned on in Settings —
 * so both get the same message. It reads state only, and asks for nothing.
 */
fun canLocate(context: Context): Boolean {
    val coarse =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    val fine =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    if (!coarse && !fine) return false
    val manager = context.getSystemService(LocationManager::class.java) ?: return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        manager.isLocationEnabled
    } else {
        runCatching {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }
}

/**
 * A fix as the selector sees it, without any Android type, so the choice between providers can be
 * tested on the JVM.
 */
internal data class RawFix(
    val latitude: Double,
    val longitude: Double,
    val time: Long,
    val accuracyMeters: Float,
)

/**
 * How old a fix may be before the map or a new spot asks for a current one. Two minutes of walking
 * is a few hundred metres, which is exactly the offset a pin used to show when the newest stored fix
 * came from a provider the phone had stopped using.
 */
internal const val FRESH_FIX_MAX_AGE_MILLIS = 2L * 60L * 1000L

/**
 * The fix worth reporting: the most accurate one taken inside [FRESH_FIX_MAX_AGE_MILLIS], or the
 * newest when every copy is older than that.
 *
 * Age alone is the wrong tie-breaker. `getLastKnownLocation` often holds a network fix with a
 * kilometre of error and a GPS fix from a minute ago; taking whichever is newer put the pin away
 * from the user. Accuracy decides among fresh fixes, and age only decides when none is fresh.
 */
internal fun bestFix(
    fixes: List<RawFix>,
    now: Long,
): RawFix? {
    val fresh = fixes.filter { fix -> now - fix.time <= FRESH_FIX_MAX_AGE_MILLIS }
    return fresh.minByOrNull { fix -> fix.accuracyMeters } ?: fixes.maxByOrNull { fix -> fix.time }
}

/**
 * Reads fixes from the platform [LocationManager].
 *
 * A recent fix is used without waking the radio, which is what the phone usually has: nearby
 * discovery runs while the app is open, so an encounter almost always happens when some other app
 * has asked for location in the last couple of minutes. When the best stored fix is older than
 * [FRESH_FIX_MAX_AGE_MILLIS], one update is requested with a short timeout, because a fix from
 * another part of town is worse than a fresh one with a wider accuracy circle; that request is
 * exactly what puts the dot, and the next pin, where the user actually is. If it fails, the stored
 * fix is still used rather than no pin at all.
 *
 * The app asks for precise location, so a pin lands where the meeting actually happened; an
 * approximate grant is still accepted, it just gives a wider fix. A refusal is the only answer that
 * costs the map.
 *
 * The fix is handed to [com.example.spotconnect.data.local.MetSpotRepository], which stores it in
 * Room. This class never writes, and never sends anything anywhere.
 */
class AndroidSpotLocator(
    context: Context,
) : SpotLocator {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(LocationManager::class.java)

    override suspend fun currentLocation(): SpotLocation? =
        withContext(Dispatchers.IO) {
            // Checked here, not only in canLocate, because the grant can be revoked between the
            // screen's check and this call; without it the provider calls throw SecurityException.
            val coarse =
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
            val fine =
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
            if (!coarse && !fine) return@withContext null
            val known = lastKnown()
            if (known != null && System.currentTimeMillis() - known.time <= FRESH_FIX_MAX_AGE_MILLIS) {
                return@withContext known.toSpotLocation()
            }
            // The stored fix is old enough to be somewhere else, so ask for one; fall back to it if
            // the phone cannot produce a fresh fix in time (indoors, provider off, no grant).
            val fresh = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) requestOne() else null
            fresh ?: known?.toSpotLocation()
        }

    /**
     * The most accurate fix the providers already have, within the freshness window when possible.
     *
     * A denial is not an error here: it just means no spot is recorded, and the map shows the others.
     */
    @RequiresPermission(
        anyOf = [Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION],
    )
    @SuppressLint("MissingPermission")
    private fun lastKnown(): RawFix? {
        val manager = locationManager ?: return null
        val fixes =
            runCatching { manager.getProviders(true) }
                .getOrDefault(emptyList())
                .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
                .map { location ->
                    RawFix(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        time = location.time,
                        accuracyMeters = location.accuracy,
                    )
                }
        return bestFix(fixes, System.currentTimeMillis())
    }

    /** Asks for one fix, because the stored ones are too old to be where the user is. */
    @RequiresApi(Build.VERSION_CODES.R)
    @RequiresPermission(
        anyOf = [Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION],
    )
    @SuppressLint("MissingPermission")
    private suspend fun requestOne(): SpotLocation? {
        val manager = locationManager ?: return null
        // A coarse-only grant cannot use GPS at all, so asking it first would just fail and waste
        // the timeout; without precise location the network provider is the one that works.
        val provider = bestProvider() ?: return null

        val fix =
            withTimeoutOrNull(ONE_FIX_TIMEOUT_MILLIS) {
                suspendCancellableCoroutine<Location?> { continuation ->
                    val signal = android.os.CancellationSignal()
                    runCatching {
                        manager.getCurrentLocation(provider, signal, appContext.mainExecutor) { location ->
                            continuation.resume(location)
                        }
                    }.onFailure { continuation.resume(null) }
                    continuation.invokeOnCancellation { signal.cancel() }
                }
            }
        return fix?.let { SpotLocation(it.latitude, it.longitude) }
    }

    /** The provider worth asking: GPS when precise was granted, otherwise network or passive. */
    private fun bestProvider(): String? {
        val manager = locationManager ?: return null
        val providers = runCatching { manager.getProviders(true) }.getOrDefault(emptyList())
        val precise = hasPreciseLocation()
        if (precise) {
            providers.firstOrNull { it == LocationManager.GPS_PROVIDER }?.let { return it }
        }
        return providers.firstOrNull { it == LocationManager.NETWORK_PROVIDER }
            ?: providers.firstOrNull { it == LocationManager.PASSIVE_PROVIDER }
    }

    private fun hasPreciseLocation(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private companion object {
        /** Long enough for a coarse fix, short enough that a meeting is never held up by it. */
        const val ONE_FIX_TIMEOUT_MILLIS = 5_000L
    }
}

private fun RawFix.toSpotLocation() = SpotLocation(latitude, longitude)
