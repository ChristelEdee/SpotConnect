package com.example.spotconnect.ui.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.R
import com.example.spotconnect.data.local.SampleSocialDataSource
import com.example.spotconnect.layout.LocalTopBarInset
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.viewmodels.FriendRequestsViewModel
import com.example.spotconnect.ui.viewmodels.SocialViewModel

/**
 * The Social tab (issue #11), based on the Social mock-up in the Milestone 2b design document.
 *
 * Owns the Activity / Requests sub-tabs. Activity uses [SocialContent]; Requests uses the shared
 * [FriendRequestsViewModel] so actions and the navigation badge follow the same cached data.
 * The app's top bar and bottom navigation remain part of the surrounding shared layout.
 *
 * @param viewModel the standings, the friends' updates and the selected period behind the screen.
 */
@Composable
fun SocialScreen(
    modifier: Modifier = Modifier,
    viewModel: SocialViewModel = socialViewModel(),
    requestsViewModel: FriendRequestsViewModel = rememberFriendRequestsViewModel(),
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier.fillMaxSize().padding(top = LocalTopBarInset.current)) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(stringResource(R.string.social_tab_activity)) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.social_tab_requests))
                    if (requestsViewModel.uiState.incomingCount > 0) {
                        Badge { Text(requestsViewModel.uiState.incomingCount.toString()) }
                    }
                }
            })
        }
        // The shared floating top-bar inset has already been consumed above the sub-tabs.
        CompositionLocalProvider(LocalTopBarInset provides 0.dp) {
            if (selectedTab == 0) {
                SocialContent(
                    state = viewModel.uiState,
                    modifier = Modifier.weight(1f),
                    onPeriodSelect = viewModel::selectPeriod,
                    onCheerClick = viewModel::toggleCheer,
                )
            } else {
                FriendRequestsContent(
                    state = requestsViewModel.uiState,
                    modifier = Modifier.weight(1f),
                    onAccept = requestsViewModel::accept,
                    onDecline = requestsViewModel::decline,
                    onCancel = requestsViewModel::cancel,
                    onRetry = requestsViewModel::retry,
                )
            }
        }
    }
}

/**
 * Builds the Social ViewModel with the signed-in session from [LocalAppServices].
 *
 * The standings and updates are sample data for now ([SampleSocialDataSource] says why); swapping in
 * a real source is a change to this function only.
 */
@Composable
private fun socialViewModel(): SocialViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SocialViewModel(SampleSocialDataSource(), services.session) as T
            }
        }
    return viewModel(factory = factory)
}
