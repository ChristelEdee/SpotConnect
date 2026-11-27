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
 * [BlePermissions]; physical activity is what the step counter reads, so it is added here. All of
 * them are asked for after log-in/sign-in, once the user reaches Home.
 */
object AppPermissions {
    fun required(): Array<String> {
        val permissions = BlePermissions.required().toMutableList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            permissions += Manifest.permission.ACTIVITY_RECOGNITION
        }
        return permissions.toTypedArray()
    }

    /** Only what is still missing, so a granted permission is never requested again. */
    fun missing(context: Context): Array<String> =
        required()
            .filter { permission ->
                ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
            }.toTypedArray()
}
