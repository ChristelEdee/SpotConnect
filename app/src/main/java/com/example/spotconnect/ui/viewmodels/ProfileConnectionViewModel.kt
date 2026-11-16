package com.example.spotconnect.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.ConnectionDataSource
import com.example.spotconnect.data.local.ConnectionStatus
import com.example.spotconnect.data.local.FriendRequestResult
import com.example.spotconnect.data.session.SessionProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class ProfileConnectionState(
    val userId: String? = null,
    val status: ConnectionStatus = ConnectionStatus.NONE,
    val isLoading: Boolean = true,
    val isSending: Boolean = false,
    val error: String? = null,
)

/** Tracks only the open profile's connection; account and selection changes cancel old work. */
class ProfileConnectionViewModel(
    private val source: ConnectionDataSource,
    private val session: SessionProvider,
) : ViewModel() {
    var uiState by mutableStateOf(ProfileConnectionState())
        private set
    private val selected = MutableStateFlow<String?>(null)
    private var request: Job? = null

    init {
        viewModelScope.launch {
            combine(session.userIdFlow, selected) { owner, other -> owner to other }.collectLatest { (owner, other) ->
                request?.cancel()
                uiState = ProfileConnectionState(userId = other)
                if (owner == null || other == null || owner == other) return@collectLatest
                try {
                    source.watchConnection(owner, other).collect {
                        uiState = uiState.copy(status = it, isLoading = false, error = null)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    uiState = uiState.copy(error = "Connection status could not be loaded.")
                }
            }
        }
    }

    /** Changes the person observed when a sheet opens or closes. */
    fun showProfile(userId: String?) {
        selected.value = userId
    }

    /** Sends a request through the existing repository and its offline sync queue. */
    fun connect() {
        val owner = session.currentUserId ?: return
        val other = selected.value ?: return
        if (uiState.isLoading || uiState.isSending || uiState.status != ConnectionStatus.NONE || owner == other) return
        uiState = uiState.copy(isSending = true, error = null)
        request =
            viewModelScope.launch {
                try {
                    when (source.connect(owner, other)) {
                        FriendRequestResult.SENT -> uiState = uiState.copy(status = ConnectionStatus.SENT)
                        FriendRequestResult.ALREADY_EXISTS -> uiState = uiState.copy(error = "A connection or request already exists.")
                        FriendRequestResult.NEVER_MET -> uiState = uiState.copy(error = "You can connect after meeting this person.")
                        FriendRequestResult.BLOCKED -> uiState = uiState.copy(error = "This connection is unavailable because of a block.")
                        FriendRequestResult.CANNOT_ADD_SELF -> uiState = uiState.copy(error = "You cannot connect with yourself.")
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    uiState = uiState.copy(error = "Your request could not be sent. Please try again.")
                } finally {
                    if (session.currentUserId == owner && selected.value == other) uiState = uiState.copy(isSending = false)
                }
            }
    }
}
