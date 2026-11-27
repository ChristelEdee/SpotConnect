package com.example.spotconnect

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.spotconnect.alerts.AndroidEncounterNotifier
import com.example.spotconnect.ble.BlePermissions
import com.example.spotconnect.navigation.Router
import com.example.spotconnect.provider.AppProviders
import com.example.spotconnect.ui.theme.SpotConnectTheme
import kotlinx.coroutines.launch

/**
 * The app's only activity.
 *
 * It starts the sync and discovery, keeps the permissions discovery needs in order, publishes the
 * app-wide objects, and hands the window to the router. Screens, routes and bars belong to [Router]
 * and the `navigation` package, so adding a screen never means editing this file.
 */
class MainActivity : ComponentActivity() {
    private val app: SpotConnectApp by lazy { application as SpotConnectApp }

    // Asked once per app open: a second prompt straight after a denial would only loop.
    private var askedForPermissions = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            // A grant is enough to start discovery now, without waiting for the next app open.
            if (results.values.all { granted -> granted }) app.discovery.recheckPermissions()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Keep the local cache in step with the cloud while the app is open.
        app.sync.start()
        // Discovery starts only for a signed-in, visible user, so starting it here is harmless.
        app.discovery.start()

        // Opened from an encounter notification. Only on a fresh start: after a rotation the request
        // was already handled, and the extras are removed once read.
        if (savedInstanceState == null) {
            openEncounterFrom(intent)
        }

        askForMissingPermissions()
        // Someone who signs in during this session gets the prompt then, not on the next open.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                app.session.userIdFlow.collect { userId -> if (userId != null) askForMissingPermissions() }
            }
        }

        setContent {
            SpotConnectTheme {
                AppProviders(services = app) {
                    Router()
                }
            }
        }
    }

    // A notification tapped while the app is already running arrives here instead of in onCreate.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openEncounterFrom(intent)
    }

    /** Asks Home to open the profile an encounter notification points at. */
    private fun openEncounterFrom(intent: Intent?) {
        val ownerId = intent?.getStringExtra(AndroidEncounterNotifier.EXTRA_OWNER_ID) ?: return
        val otherUserId = intent.getStringExtra(AndroidEncounterNotifier.EXTRA_OTHER_USER_ID) ?: return
        intent.removeExtra(AndroidEncounterNotifier.EXTRA_OWNER_ID)
        intent.removeExtra(AndroidEncounterNotifier.EXTRA_OTHER_USER_ID)
        app.encounterAlerts.requestProfile(ownerId, otherUserId)
    }

    override fun onResume() {
        super.onResume()
        // The user may have granted or revoked a permission in settings while the app was away.
        askForMissingPermissions()
    }

    /** Requests what discovery still needs, and starts it if nothing is missing. */
    private fun askForMissingPermissions() {
        val missing = BlePermissions.missing(this)
        if (missing.isEmpty()) {
            app.discovery.recheckPermissions()
            return
        }
        if (askedForPermissions) return

        askedForPermissions = true
        permissionLauncher.launch(missing)
    }
}

/**
 * The runtime permissions the app asks for, based on the device's Android version.
 *
 * - Location, below Android 12 only
 * - Android 12+ (API 31): Bluetooth permissions (scan, connect, advertise)
 * - Android 13+ (API 33): notification permission
 *
 * On older versions these are granted at install time, so the list may be empty.
 */
fun requiredPermissions(): Array<String> = BlePermissions.required()
