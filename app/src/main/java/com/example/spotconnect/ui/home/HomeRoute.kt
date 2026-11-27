package com.example.spotconnect.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.R
import com.example.spotconnect.data.local.RoomConnectionDataSource
import com.example.spotconnect.data.local.RoomHomeDataSource
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.permissions.PostLoginPermissions
import com.example.spotconnect.ui.profile.ReadOnlyProfileView
import com.example.spotconnect.ui.steps.rememberStepCountState
import com.example.spotconnect.ui.viewmodels.EncounterAlertViewModel
import com.example.spotconnect.ui.viewmodels.HomeViewModel
import com.example.spotconnect.ui.viewmodels.ProfileConnectionState
import com.example.spotconnect.ui.viewmodels.ProfileConnectionViewModel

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
                        RoomHomeDataSource(services.users, services.encounters, services.dailyActivity, services.blocks),
                        services.session,
                    ) as T
            }
        }
    val homeViewModel: HomeViewModel = viewModel(factory = factory)
    val summary by homeViewModel.summary.collectAsStateWithLifecycle()
    val stepCount = rememberStepCountState()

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
