package com.example.spotconnect.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.alerts.EncounterAlert
import com.example.spotconnect.alerts.EncounterAlerts
import com.example.spotconnect.data.local.User
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** The card at the top of Home: who was met, and their cached profile once it has synced. */
data class EncounterAlertCardState(
    val alert: EncounterAlert,
    val profile: ProfileDetails? = null,
)

/** The profile sheet Home opens from the card or from the notification. */
data class EncounterProfileSheetState(
    val otherUserId: String,
    val profile: ProfileDetails? = null,
)

/**
 * Turns [EncounterAlerts] into what Home draws: the card and the profile sheet.
 *
 * Adds the person's cached profile to both, and hides either one as soon as the person is blocked
 * in either direction, so blocking from the sheet removes the card as well.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EncounterAlertViewModel(
    private val alerts: EncounterAlerts,
    private val profiles: (userId: String) -> Flow<User?>,
    private val hiddenUserIds: (ownerId: String) -> Flow<Set<String>>,
) : ViewModel() {
    val card: StateFlow<EncounterAlertCardState?> =
        alerts.latest
            .flatMapLatest { alert ->
                if (alert == null) {
                    flowOf(null)
                } else {
                    visibleProfile(alert.ownerId, alert.otherUserId) { profile -> EncounterAlertCardState(alert, profile) }
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val sheet: StateFlow<EncounterProfileSheetState?> =
        alerts.profileRequest
            .flatMapLatest { request ->
                if (request == null) {
                    flowOf(null)
                } else {
                    visibleProfile(request.ownerId, request.otherUserId) { profile ->
                        EncounterProfileSheetState(request.otherUserId, profile)
                    }
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun dismiss(alert: EncounterAlert) = alerts.dismiss(alert.encounterId)

    fun viewProfile(alert: EncounterAlert) = alerts.requestProfile(alert.ownerId, alert.otherUserId)

    fun closeProfile() = alerts.closeProfile()

    private fun <T> visibleProfile(
        ownerId: String,
        otherUserId: String,
        build: (ProfileDetails?) -> T,
    ): Flow<T?> =
        combine(
            profiles(otherUserId).onStart { emit(null) },
            hiddenUserIds(ownerId).onStart { emit(emptySet()) },
        ) { user, hidden ->
            if (otherUserId in hidden) null else build(user?.toDetails())
        }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

private fun User.toDetails() = ProfileDetails(displayName, username, bio.orEmpty(), photoUrl)
