package com.example.spotconnect.ble

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * The runtime permissions discovery needs on this version of Android.
 *
 * The manifest drops the legacy Bluetooth and location permissions on Android 12 and later
 * (`maxSdkVersion="30"`), where they would otherwise be requested for no reason: `BLUETOOTH_SCAN`
 * is declared with `neverForLocation`, so the platform does not need a location grant at all.
 */
object BlePermissions {
    /** What discovery itself needs: Bluetooth on Android 12+, location before that. */
    fun requiredForDiscovery(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE,
            )
        } else {
            // Below Android 12 a scan result is only delivered to an app holding a location grant.
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    /** Everything asked for after sign-in: discovery's permissions and the notification one. */
    fun required(): Array<String> {
        val permissions = requiredForDiscovery().toMutableList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
        }
        return permissions.toTypedArray()
    }

    /** Only what is still missing, so a granted permission is never requested again. */
    fun missing(context: Context): Array<String> = missingFrom(context, required())

    /** The discovery permissions still missing; these are the ones the Bluetooth dialog covers. */
    fun missingForDiscovery(context: Context): Array<String> = missingFrom(context, requiredForDiscovery())

    /**
     * True when a permission is missing and the system will not show a prompt for it any more, so
     * the app has to point at its settings page instead of asking again.
     */
    fun isPermanentlyDenied(context: Context): Boolean {
        val activity = context.findActivity() ?: return false
        val missing = missing(activity)
        if (missing.isEmpty()) return false
        return missing.none { permission -> activity.shouldShowRequestPermissionRationale(permission) }
    }

    private fun missingFrom(
        context: Context,
        permissions: Array<String>,
    ): Array<String> =
        permissions
            .filter { permission ->
                ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
            }.toTypedArray()
}

/** The [Activity] hosting this context, if there is one. */
fun Context.findActivity(): Activity? {
    var context: Context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}
