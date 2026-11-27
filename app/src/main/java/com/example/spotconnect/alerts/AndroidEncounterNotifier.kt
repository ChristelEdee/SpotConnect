package com.example.spotconnect.alerts

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.spotconnect.MainActivity
import com.example.spotconnect.R
import com.example.spotconnect.ui.profile.loadProfilePhoto

/**
 * Posts the encounter notification (task 14).
 *
 * Encounters have their own channel, separate from the "Nearby discovery" one, and there is one
 * notification per person: meeting the same person again replaces theirs. Nothing is posted
 * without the notification permission or with notifications turned off.
 */
class AndroidEncounterNotifier(
    context: Context,
) : EncounterNotifier {
    private val appContext = context.applicationContext
    private val manager = NotificationManagerCompat.from(appContext)

    private val posted = mutableSetOf<String>()

    @SuppressLint("MissingPermission")
    override fun notify(
        alert: EncounterAlert,
        displayName: String?,
        photoUrl: String?,
    ) {
        if (!canPost()) return
        createChannel()

        val name = displayName?.takeIf { it.isNotBlank() } ?: appContext.getString(R.string.encounter_alert_someone)
        val picture = photoUrl?.let { url -> runCatching { loadProfilePhoto(appContext, url) }.getOrNull() }
        val notification =
            NotificationCompat
                .Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setLargeIcon(picture)
                .setContentTitle(appContext.getString(R.string.encounter_alert_title, name))
                .setContentText(appContext.getString(R.string.encounter_alert_text))
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setWhen(alert.time)
                .setShowWhen(true)
                .setAutoCancel(true)
                .setContentIntent(openProfile(alert))
                .build()

        try {
            manager.notify(alert.otherUserId, NOTIFICATION_ID, notification)
            synchronized(posted) { posted += alert.otherUserId }
        } catch (_: SecurityException) {
        }
    }

    override fun cancel(otherUserId: String) {
        manager.cancel(otherUserId, NOTIFICATION_ID)
        synchronized(posted) { posted -= otherUserId }
    }

    override fun cancelAll() {
        val people = synchronized(posted) { posted.toList().also { posted.clear() } }
        people.forEach { manager.cancel(it, NOTIFICATION_ID) }
    }

    private fun canPost(): Boolean {
        val permitted =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        return permitted && manager.areNotificationsEnabled()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                appContext.getString(R.string.encounter_alert_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = appContext.getString(R.string.encounter_alert_channel_description) }
        appContext.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun openProfile(alert: EncounterAlert): PendingIntent {
        val intent =
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OWNER_ID, alert.ownerId)
                putExtra(EXTRA_OTHER_USER_ID, alert.otherUserId)
            }
        return PendingIntent.getActivity(
            appContext,
            alert.otherUserId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "encounters"
        const val NOTIFICATION_ID = 2001
        const val EXTRA_OWNER_ID = "com.example.spotconnect.extra.ENCOUNTER_OWNER_ID"
        const val EXTRA_OTHER_USER_ID = "com.example.spotconnect.extra.ENCOUNTER_OTHER_USER_ID"
    }
}
