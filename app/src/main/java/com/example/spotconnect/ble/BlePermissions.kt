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
    fun required(): Array<String> {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions += Manifest.permission.BLUETOOTH_SCAN
            permissions += Manifest.permission.BLUETOOTH_CONNECT
            permissions += Manifest.permission.BLUETOOTH_ADVERTISE
        } else {
            // Below Android 12 a scan result is only delivered to an app holding a location grant.
            permissions += Manifest.permission.ACCESS_FINE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
        }
        return permissions.toTypedArray()
    }

    /** Only what is still missing, so a granted permission is never requested again. */
    fun missing(context: Context): Array<String> =
        required()
            .filter { permission ->
                ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
            }.toTypedArray()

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
