package com.example.spotconnect.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.R
import com.example.spotconnect.data.local.RoomConnectionDataSource
import com.example.spotconnect.data.local.RoomHomeDataSource
import com.example.spotconnect.location.SpotLocation
import com.example.spotconnect.location.canLocate
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.permissions.PostLoginPermissions
import com.example.spotconnect.ui.profile.ReadOnlyProfileView
import com.example.spotconnect.ui.steps.rememberStepCountState
import com.example.spotconnect.ui.viewmodels.EncounterAlertViewModel
import com.example.spotconnect.ui.viewmodels.HomeViewModel
import com.example.spotconnect.ui.viewmodels.ProfileConnectionState
import com.example.spotconnect.ui.viewmodels.ProfileConnectionViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Connects Home's ViewModel and step counter to the layout, plus the encounter alert (task 14):
 * the "just met" card, and the profile that View profile or a notification opens.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun HomeRoute(modifier: Modifier = Modifier) {
    // Home is the first screen after sign-in and after the welcome pages, so the permissions the
    // app needs are asked for here rather than on the gate or during onboarding.
    PostLoginPermissions()

    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HomeViewModel(
                        RoomHomeDataSource(
                            services.users,
                            services.encounters,
                            services.dailyActivity,
                            services.blocks,
                            services.metSpots,
                        ),
                        services.session,
                    ) as T
            }
        }
    val homeViewModel: HomeViewModel = viewModel(factory = factory)
    val summary by homeViewModel.summary.collectAsStateWithLifecycle()
    val stepCount = rememberStepCountState()
    // The map's own clock: a fix on arriving at Home, then one every 30 s while it stays on screen.
    val location = rememberPolledLocation()

    val alerts = encounterAlertViewModel()
    val card by alerts.card.collectAsStateWithLifecycle()
    val sheet by alerts.sheet.collectAsStateWithLifecycle()

    // Add friend on the card goes through the same friend-request rules as History.
    val connection = profileConnectionViewModel()
    LaunchedEffect(card?.alert?.otherUserId) { connection.showProfile(card?.alert?.otherUserId) }

    HomeScreen(
        summary = summary,
        stepCount = stepCount.status,
        onStepCountActionClick = stepCount.onActionClick,
        userLocation = location.fix,
        locationBlocked = location.blocked,
        modifier = modifier,
        alertCard = {
            card?.let { current ->
                Spacer(modifier = Modifier.height(24.dp))
                EncounterAlertCard(
                    state = current,
                    connection = connection.uiState.forUser(current.alert.otherUserId),
                    onViewProfile = { alerts.viewProfile(current.alert) },
                    onAddFriend = connection::connect,
                    onDismiss = { alerts.dismiss(current.alert) },
                )
            }
        },
    )

    sheet?.let { open ->
        ModalBottomSheet(onDismissRequest = alerts::closeProfile) {
            ReadOnlyProfileView(
                profile = open.profile,
                fallbackName = stringResource(R.string.encounter_alert_card_someone),
            )
        }
    }
}

/** The connection state, but only once it is about [userId], so a stale one never shows. */
private fun ProfileConnectionState.forUser(userId: String) = takeIf { it.userId == userId } ?: ProfileConnectionState()

/** What Home knows about its own fix, and whether location is off altogether. */
private data class PolledLocation(
    val fix: SpotLocation?,
    val blocked: Boolean,
)

/**
 * The user's own fix, polled while Home is on screen and not at all once it is not.
 *
 * Home asks for a fix as soon as it is resumed — which is also what picks up a grant answered in the
 * permission prompt, since that pauses the app — and again every [LOCATION_POLL_MILLIS]. The loop is
 * cancelled when Home is paused or leaves composition, so nothing wakes the radio in the background,
 * and a tick that finds no fix leaves the previous one in place instead of moving the map.
 *
 * It also reports whether location is off (a refused grant, or the phone-wide switch), because Home
 * has to say so: without it the map would look empty with no reason given. The check runs on the same
 * clock, so turning location on in Settings and coming back clears the message on the first tick.
 */
@Composable
private fun rememberPolledLocation(): PolledLocation {
    val context = LocalContext.current.applicationContext
    val locator = LocalAppServices.current.spotLocator
    val scope = rememberCoroutineScope()
    val polled = remember { mutableStateOf(PolledLocation(fix = null, blocked = !canLocate(context))) }
    LifecycleResumeEffect(locator) {
        val poll =
            scope.launch {
                while (true) {
                    val blocked = !canLocate(context)
                    val fix =
                        if (blocked) {
                            // No fix is kept while location is off, so nothing stale outlives the dot.
                            null
                        } else {
                            runCatching { locator.currentLocation() }.getOrNull() ?: polled.value.fix
                        }
                    polled.value = PolledLocation(fix = fix, blocked = blocked)
                    delay(LOCATION_POLL_MILLIS)
                }
            }
        onPauseOrDispose { poll.cancel() }
    }
    return polled.value
}

/** Slow enough that polling costs almost nothing, often enough that the map still follows the user. */
private const val LOCATION_POLL_MILLIS = 30_000L

@Composable
private fun encounterAlertViewModel(): EncounterAlertViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    EncounterAlertViewModel(
                        alerts = services.encounterAlerts,
                        profiles = services.users::watchProfile,
                        hiddenUserIds = services.blocks::watchHiddenUserIds,
                    ) as T
            }
        }
    return viewModel(factory = factory)
}

@Composable
private fun profileConnectionViewModel(): ProfileConnectionViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ProfileConnectionViewModel(RoomConnectionDataSource(services.friendships), services.session) as T
            }
        }
    return viewModel(factory = factory)
}
