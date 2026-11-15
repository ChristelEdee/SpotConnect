package com.example.spotconnect.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.SpotConnectApp
import com.example.spotconnect.data.local.RoomHomeDataSource
import com.example.spotconnect.ui.viewmodels.HomeViewModel

/** Connects the existing Home screen to its ViewModel using lifecycle-aware collection. */
@Composable
fun rememberHomeSummary(): HomeSummary {
    val app = LocalContext.current.applicationContext as SpotConnectApp
    val factory =
        remember(app) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HomeViewModel(RoomHomeDataSource(app.users, app.encounters), app.session) as T
            }
        }
    val homeViewModel: HomeViewModel = viewModel(factory = factory)
    val summary by homeViewModel.summary.collectAsStateWithLifecycle()
    return summary
}
