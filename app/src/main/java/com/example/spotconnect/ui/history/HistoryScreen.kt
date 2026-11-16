package com.example.spotconnect.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.SpotConnectApp
import com.example.spotconnect.data.local.RoomHistoryDataSource
import com.example.spotconnect.ui.viewmodels.HistoryViewModel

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
fun HistoryScreen(
    modifier: Modifier = Modifier,
    onAddClick: (HistoryEncounter) -> Unit = {},
    viewModel: HistoryViewModel = historyViewModel(),
) {
    HistoryContent(
        state = viewModel.uiState,
        modifier = modifier,
        onQueryChange = viewModel::setQuery,
        onAddClick = onAddClick,
    )
}

/**
 * Builds the History ViewModel from the repositories the app already created.
 *
 * This factory is the one place the screen touches the `Application`. The ViewModel itself takes
 * interfaces, so when the routing refactor lands, the only change here is reading
 * `LocalAppServices.current` instead of casting the context.
 */
@Composable
private fun historyViewModel(): HistoryViewModel {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as SpotConnectApp }
    val factory =
        remember(app) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HistoryViewModel(RoomHistoryDataSource(app), app.session) as T
            }
        }
    return viewModel(factory = factory)
}
