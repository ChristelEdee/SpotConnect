package com.example.spotconnect.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.spotconnect.ble.BlePermissions

/**
 * Every runtime permission the signed-in app asks for in one prompt.
 *
 * Discovery is the reason for the Bluetooth and notification permissions, which come from
 * [BlePermissions]; physical activity is what the step counter reads; location places the Home
 * map's pins. All of them are asked for after log-in/sign-in, once the user reaches Home.
 */
object AppPermissions {
    fun required(): Array<String> {
        val permissions = BlePermissions.required().toMutableList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            permissions += Manifest.permission.ACTIVITY_RECOGNITION
        }
        // The Home map pins a meeting and follows the user, and an approximate fix is fuzzed by the
        // system to a street or more, which is what made a pin look offset. Android 12+ only offers
        // precise when coarse is requested in the same call; the user still chooses "approximate"
        // or "precise" in the dialog.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions += Manifest.permission.ACCESS_COARSE_LOCATION
            permissions += Manifest.permission.ACCESS_FINE_LOCATION
        }
        return permissions.distinct().toTypedArray()
    }

    /**
     * Only what is still missing, so a granted permission is never requested again.
     *
     * On Android 12+ an approximate grant is an answer, not a missing permission: asking for precise
     * again on every launch would nag a user who already chose. Precise is offered with the first
     * prompt, and is used automatically whenever it has been granted.
     */
    fun missing(context: Context): Array<String> {
        val missing =
            required().filter { permission ->
                ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
            }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hasCoarse(context)) {
            return missing.filterNot { it == Manifest.permission.ACCESS_FINE_LOCATION }.toTypedArray()
        }
        return missing.toTypedArray()
    }

    private fun hasCoarse(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
}
