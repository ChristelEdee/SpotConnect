package com.example.spotconnect

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.spotconnect.navigation.Router
import com.example.spotconnect.provider.AppProviders
import com.example.spotconnect.ui.theme.SpotConnectTheme

/**
 * The app's only activity.
 *
 * It does three things and nothing else: start the sync, publish the app-wide objects, and hand the
 * window to the router. Screens, routes and bars belong to [Router] and the `navigation` package,
 * so adding a screen never means editing this file.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as SpotConnectApp

        // Keep the local cache in step with the cloud while the app is open.
        app.sync.start()

        setContent {
            SpotConnectTheme {
                AppProviders(services = app) {
                    Router()
                }
            }
        }
    }
}

/*
 * Builds the list of runtime permissions to request, based on the device's Android version.
 *
 * - Location permissions
 * - Android 12+ (API 31): Bluetooth permissions (scan, connect, advertise)
 * - Android 13+ (API 33): notification permission
 *
 * On older versions these are either granted at install time or not required,
 * so the list may be empty.
 *
 * Returns the permissions to pass to the permission launcher
 */
fun requiredPermissions(): Array<String> {
    val perms =
        mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) { // Android 12+
        perms += Manifest.permission.BLUETOOTH_SCAN
        perms += Manifest.permission.BLUETOOTH_CONNECT
        perms += Manifest.permission.BLUETOOTH_ADVERTISE
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { // Android 13+
        perms += Manifest.permission.POST_NOTIFICATIONS
    }
    return perms.toTypedArray()
}
