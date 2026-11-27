package com.example.spotconnect

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.spotconnect.alerts.AndroidEncounterNotifier
import com.example.spotconnect.navigation.Router
import com.example.spotconnect.provider.AppProviders
import com.example.spotconnect.ui.theme.SpotConnectTheme

/**
 * The app's only activity.
 *
 * It starts the sync and discovery, opens the profile an encounter notification points at,
 * publishes the app-wide objects, and hands the window to the router. Permission prompts are not
 * asked for here: they belong to the signed-in experience, and Home requests them once the user
 * gets there (see `PostLoginPermissions`).
 */
class MainActivity : ComponentActivity() {
    private val app: SpotConnectApp by lazy { application as SpotConnectApp }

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
}
