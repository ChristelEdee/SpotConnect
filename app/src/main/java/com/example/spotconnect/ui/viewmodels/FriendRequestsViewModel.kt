package com.example.spotconnect.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.FriendRequestAction
import com.example.spotconnect.data.local.FriendRequests
import com.example.spotconnect.data.local.FriendRequestsRepository
import com.example.spotconnect.data.local.PendingFriendRequest
import com.example.spotconnect.data.session.SessionProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class FriendRequestsUiState(
    val requests: FriendRequests = FriendRequests(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val busy: Set<String> = emptySet(),
    val actionErrors: Map<String, String> = emptyMap(),
) {
    /** Only incoming, visible requests count as waiting for the user's attention. */
    val incomingCount: Int get() = requests.incoming.size

    /** Requests the user sent that are waiting on the other person. */
    val sentCount: Int get() = requests.outgoing.size
}

/** Observes requests for the signed-in account and handles each row's action independently. */
class FriendRequestsViewModel(
    private val repository: FriendRequestsRepository,
    private val session: SessionProvider,
) : ViewModel() {
    var uiState by mutableStateOf(FriendRequestsUiState())
        private set
    private val retries = MutableStateFlow(0)
    private val actions = mutableMapOf<String, Job>()
    private var generation = 0

    init {
        viewModelScope.launch {
            combine(session.userIdFlow, retries) { userId, _ -> userId }.collectLatest { userId ->
                generation++
                actions.values.forEach { it.cancel() }
                actions.clear()
                uiState = FriendRequestsUiState(isLoading = userId != null)
                if (userId == null) return@collectLatest
                try {
                    repository.watchRequests(userId).collect { requests ->
                        uiState = uiState.copy(requests = requests, isLoading = false, error = null)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    uiState = uiState.copy(isLoading = false, error = "Requests could not be loaded. Please try again.")
                }
            }
        }
    }

    /** Restarts an observation that failed without requiring the user to sign in again. */
    fun retry() {
        retries.value += 1
    }

    fun accept(request: PendingFriendRequest) = respond(request, FriendRequestAction.ACCEPT)

    fun decline(request: PendingFriendRequest) = respond(request, FriendRequestAction.DECLINE)

    fun cancel(request: PendingFriendRequest) = respond(request, FriendRequestAction.CANCEL)

    /** Keeps duplicate taps out and leaves failed rows available for retry. */
    private fun respond(
        request: PendingFriendRequest,
        action: FriendRequestAction,
    ) {
        val userId = session.currentUserId ?: return
        val startedIn = generation
        if (request.key in uiState.busy || uiState.isLoading) return
        val candidates = if (action == FriendRequestAction.CANCEL) uiState.requests.outgoing else uiState.requests.incoming
        if (candidates.none { it.key == request.key }) return
        if (action == FriendRequestAction.CANCEL && request.requesterId != userId) return
        if (action != FriendRequestAction.CANCEL && request.receiverId != userId) return
        uiState = uiState.copy(busy = uiState.busy + request.key, actionErrors = uiState.actionErrors - request.key)
        actions[request.key] =
            viewModelScope.launch {
                try {
                    repository.respond(userId, request, action)
                    if (startedIn != generation) return@launch
                    uiState =
                        uiState.copy(
                            requests =
                                FriendRequests(
                                    incoming = uiState.requests.incoming.filterNot { it.key == request.key },
                                    outgoing = uiState.requests.outgoing.filterNot { it.key == request.key },
                                ),
                        )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    if (startedIn == generation) {
                        uiState =
                            uiState.copy(
                                actionErrors =
                                    uiState.actionErrors + (request.key to "This request could not be updated. Please try again."),
                            )
                    }
                } finally {
                    if (startedIn == generation &&
                        session.currentUserId == userId
                    ) {
                        uiState = uiState.copy(busy = uiState.busy - request.key)
                    }
                }
            }
    }
}
