package com.example.spotconnect.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.NotificationItem
import com.example.spotconnect.data.local.NotificationRepository
import com.example.spotconnect.data.local.User
import com.example.spotconnect.data.session.SessionProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the bell and its panel show. The badge is the number of items. */
data class NotificationsUiState(
    val isLoading: Boolean = true,
    val items: List<NotificationItem> = emptyList(),
    val hasError: Boolean = false,
)

/**
 * The notifications panel: recent connections, without dismissed ones, blocked people, or anything
 * older than 48 hours.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModel(
    private val session: SessionProvider,
    private val notifications: NotificationRepository,
    private val hiddenUserIds: (userId: String) -> Flow<Set<String>>,
    private val profileOf: suspend (userId: String) -> User?,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    // Ticks every minute, so items pass the 48-hour mark without the user doing anything.
    private val now: Flow<Long> =
        flow {
            while (true) {
                emit(clock())
                delay(TICK_MILLIS)
            }
        }

    val uiState: StateFlow<NotificationsUiState> =
        session.userIdFlow
            .flatMapLatest { ownerId ->
                if (ownerId == null) {
                    flowOf(NotificationsUiState(isLoading = false))
                } else {
                    watch(ownerId)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), NotificationsUiState())

    fun dismiss(item: NotificationItem) = dismissIds(listOf(item.id))

    fun clearAll() = dismissIds(uiState.value.items.map { it.id })

    private fun watch(ownerId: String): Flow<NotificationsUiState> =
        combine(
            notifications.watchRecent(ownerId, clock() - NotificationRepository.WINDOW_MILLIS),
            hiddenUserIds(ownerId),
            now,
        ) { items, hidden, time ->
            items.filter { it.otherUserId !in hidden && time - it.time < NotificationRepository.WINDOW_MILLIS }
        }.mapLatest { items ->
            NotificationsUiState(isLoading = false, items = items.map { it.withProfile() })
        }.catch {
            emit(NotificationsUiState(isLoading = false, hasError = true))
        }

    private fun dismissIds(ids: List<String>) {
        val ownerId = session.currentUserId ?: return
        viewModelScope.launch { runCatching { notifications.dismiss(ownerId, ids, clock()) } }
    }

    // The name and picture come from the cached profile; a missing one falls back to "Someone".
    private suspend fun NotificationItem.withProfile(): NotificationItem {
        val profile = runCatching { profileOf(otherUserId) }.getOrNull()
        return copy(displayName = profile?.displayName, photoUrl = profile?.photoUrl)
    }

    private companion object {
        const val TICK_MILLIS = 60_000L
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
