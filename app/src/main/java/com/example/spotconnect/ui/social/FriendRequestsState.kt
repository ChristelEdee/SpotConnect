package com.example.spotconnect.ui.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.data.local.RoomFriendRequestsRepository
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.viewmodels.FriendRequestsViewModel

/** Router shares this instance between the Social page and its navigation badge. */
@Composable
fun rememberFriendRequestsViewModel(): FriendRequestsViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    FriendRequestsViewModel(RoomFriendRequestsRepository(services), services.session) as T
            }
        }
    return viewModel(factory = factory)
}
