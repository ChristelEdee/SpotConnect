package com.example.spotconnect.ui.history

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.data.local.RoomConnectionDataSource
import com.example.spotconnect.data.local.RoomHistoryDataSource
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.profile.ProfileConnectionAction
import com.example.spotconnect.ui.profile.ReadOnlyProfileView
import com.example.spotconnect.ui.viewmodels.HistoryViewModel
import com.example.spotconnect.ui.viewmodels.ProfileConnectionState
import com.example.spotconnect.ui.viewmodels.ProfileConnectionViewModel

/**
 * The History screen (issue #14), based on the History mock-up in the Milestone 2b design document.
 *
 * This is the stateful half, and it has no layout of its own: it builds the [HistoryViewModel] from
 * the app's repositories, hands its state to [HistoryContent], and forwards the search and Add taps.
 * The top bar and the bottom navigation are part of the shared layout around the screen, so they are
 * not drawn here.
 *
 * @param onAddClick what to do when a card's Add button is pressed; nothing is wired up yet.
 * @param viewModel the list and the search text behind the screen.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun HistoryScreen(
    modifier: Modifier = Modifier,
    onAddClick: (HistoryEncounter) -> Unit = {},
    viewModel: HistoryViewModel = historyViewModel(),
) {
    val connection = profileConnectionViewModel()
    val selected = viewModel.selectedProfile
    LaunchedEffect(selected?.otherUserId) { connection.showProfile(selected?.otherUserId) }
    DisposableEffect(connection) { onDispose { connection.showProfile(null) } }
    HistoryContent(
        state = viewModel.uiState,
        modifier = modifier,
        onQueryChange = viewModel::setQuery,
        onFilterChange = viewModel::setFilter,
        onRetry = viewModel::retry,
        onAddClick = onAddClick,
        onProfileClick = viewModel::openProfile,
    )
    selected?.let { encounter ->
        ModalBottomSheet(onDismissRequest = viewModel::closeProfile) {
            ReadOnlyProfileView(profile = encounter.profile, fallbackName = encounter.displayName) {
                val state = connection.uiState.takeIf { it.userId == encounter.otherUserId } ?: ProfileConnectionState()
                ProfileConnectionAction(state, connection::connect)
            }
        }
    }
}

/** Scopes the connection action to History while reusing the shared friendship repository. */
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

/**
 * Builds the History ViewModel from the repositories the app already created.
 *
 * The services arrive through [LocalAppServices], so the screen never reaches for the
 * `Application`, and the ViewModel is scoped to this navigation entry.
 */
@Composable
private fun historyViewModel(): HistoryViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HistoryViewModel(RoomHistoryDataSource(services), services.session) as T
            }
        }
    return viewModel(factory = factory)
}
