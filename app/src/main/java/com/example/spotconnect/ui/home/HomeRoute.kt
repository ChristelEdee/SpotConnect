package com.example.spotconnect.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.data.local.RoomHomeDataSource
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.steps.rememberStepCountState
import com.example.spotconnect.ui.viewmodels.HomeViewModel

/** Connects Home's ViewModel and screen-scoped step counter to the layout. */
@Composable
fun HomeRoute(modifier: Modifier = Modifier) {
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
    HomeScreen(
        summary = summary,
        stepCount = stepCount.status,
        onStepCountActionClick = stepCount.onActionClick,
        modifier = modifier,
    )
}
