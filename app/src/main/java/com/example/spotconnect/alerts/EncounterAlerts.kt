package com.example.spotconnect.alerts

import com.example.spotconnect.data.local.Encounter
import com.example.spotconnect.data.local.User
import com.example.spotconnect.data.session.SessionProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// No areaName for privacy reasons.
data class EncounterAlert(
    val encounterId: String,
    val ownerId: String,
    val otherUserId: String,
    // The time at which the encounter happened.
    val time: Long,
)

// Used when the ViewProfile button on the alert is pressed.
data class ProfileRequest(
    val ownerId: String,
    val otherUserId: String,
)

interface EncounterNotifier {
    fun notify(
        alert: EncounterAlert,
        displayName: String?,
        photoUrl: String?,
    )

    fun cancel(otherUserId: String)

    fun cancelAll()
}

class EncounterAlerts(
    private val session: SessionProvider,
    private val notifier: EncounterNotifier,
    // A function parameter.
    private val profileOf: suspend (userId: String) -> User?,
    // Same as BleDiscovery.
    private val clock: () -> Long = System::currentTimeMillis,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val latestAlert = MutableStateFlow<EncounterAlert?>(null)
    private val requestedProfile = MutableStateFlow<ProfileRequest?>(null)

    val latest: StateFlow<EncounterAlert?> = latestAlert.asStateFlow()
    val profileRequest: StateFlow<ProfileRequest?> = requestedProfile.asStateFlow()

    fun onEncounterSaved(encounter: Encounter) {
        if (clock() - encounter.time > FRESH_MILLIS) return
        if (session.currentUserId != encounter.ownerId) return

        val alert = EncounterAlert(encounter.encounterId, encounter.ownerId, encounter.otherUserId, encounter.time)
        latestAlert.value = alert

        scope.launch {
            val profile = runCatching { profileOf(alert.otherUserId) }.getOrNull()
            if (session.currentUserId != alert.ownerId) return@launch
            runCatching { notifier.notify(alert, profile?.displayName, profile?.photoUrl) }
        }
    }

    companion object {
        const val FRESH_MILLIS = 10 * 60 * 1000L
    }

    fun dismiss(encounterId: String) {
        latestAlert.update { current -> if (current?.encounterId == encounterId) null else current }
    }

    // Cancel notification after the profile has been seen, because it is not new anymore!
    fun requestProfile(
        ownerId: String,
        otherUserId: String,
    ) {
        if (session.currentUserId != ownerId || ownerId == otherUserId) {
            return
        }
        requestedProfile.value = ProfileRequest(ownerId, otherUserId)
        runCatching { notifier.cancel(otherUserId) }
    }

    fun closeProfile() {
        requestedProfile.value = null
    }

    fun clear() {
        latestAlert.value = null
        requestedProfile.value = null
        runCatching { notifier.cancelAll() }
    }

    private var sessionWatcher: Job? = null

    // If the owner of what's on the screen is no longer the signed-in user, everything is removed.
    fun start() {
        if (sessionWatcher?.isActive == true) return
        sessionWatcher =
            scope.launch {
                session.userIdFlow.collect { userId ->
                    val alertOwner = latestAlert.value?.ownerId
                    val requestOwner = requestedProfile.value?.ownerId
                    if ((alertOwner != null && alertOwner != userId) ||
                        (requestOwner != null && requestOwner != userId)
                    ) {
                        clear()
                    }
                }
            }
    }
}
