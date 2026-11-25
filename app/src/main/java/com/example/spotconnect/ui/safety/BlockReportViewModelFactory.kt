package com.example.spotconnect.ui.safety

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.data.local.RoomBlockReportDataSource
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.viewmodels.BlockReportViewModel

/**
 * Builds the block and report ViewModel from the app's repositories, scoped to the calling
 * navigation entry. History and Profile both use it, so it lives here rather than in either screen.
 */
@Composable
fun blockReportViewModel(): BlockReportViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    BlockReportViewModel(
                        RoomBlockReportDataSource(services.blocks, services.users, services.reports),
                        services.session,
                    ) as T
            }
        }
    return viewModel(factory = factory)
}
