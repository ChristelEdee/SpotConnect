package com.example.spotconnect.ble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.spotconnect.R
import com.example.spotconnect.SpotConnectApp

/** Starts and stops the service that keeps discovery alive. */
interface DiscoveryService {
    fun start()

    fun stop()
}

/** [DiscoveryService] backed by [TokenForegroundService]. */
class ForegroundDiscoveryService(
    context: Context,
    private val log: (String) -> Unit = {},
) : DiscoveryService {
    private val appContext = context.applicationContext

    override fun start() {
        runCatching {
            ContextCompat.startForegroundService(appContext, Intent(appContext, TokenForegroundService::class.java))
        }.onFailure { error ->
            // Android 12+ refuses a foreground service started from the background. The next app
            // open starts it instead, so the failure only costs background discovery for now.
            log("the discovery service could not start: ${error.javaClass.simpleName}")
        }
    }

    override fun stop() {
        runCatching { appContext.stopService(Intent(appContext, TokenForegroundService::class.java)) }
    }
}

/**
 * Keeps the process, and therefore advertising and scanning, alive while the app is in the
 * background or the screen is off.
 *
 * It only ever runs for a signed-in user: the app starts it on sign-in, stops it on sign-out, and
 * the service stops itself if it is recreated with nobody signed in.
 */
class TokenForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        // Always go foreground first: the platform expects it shortly after the service starts.
        startForeground()

        val app = application as SpotConnectApp
        if (app.session.currentUserId == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        // After a process death the service comes back without the app's objects, so discovery is
        // restarted here rather than waiting for the next app open.
        if (!app.discovery.isRunning) app.discovery.recheckPermissions()
        return START_STICKY
    }

    private fun startForeground() {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )
    }

    private fun notification(): Notification =
        NotificationCompat
            .Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.discovery_notification_title))
            .setContentText(getString(R.string.discovery_notification_text))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.discovery_channel_name), NotificationManager.IMPORTANCE_LOW)
        channel.description = getString(R.string.discovery_channel_description)
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private companion object {
        const val CHANNEL_ID = "nearby_discovery"
        const val NOTIFICATION_ID = 1001
    }
}
