package com.example.spotconnect.data.sync

import com.example.spotconnect.data.local.SharedActivitySyncStore
import com.example.spotconnect.data.local.SharedDailyActivity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class SocialActivityWindow(
    val start: String,
    val end: String,
)

/** Synchronizes the current month and any earlier days needed for the current Monday-based week. */
class SharedActivitySyncer(
    private val store: SharedActivitySyncStore,
    private val watchRemote: (String, String, String) -> Flow<List<SharedDailyActivity>>,
    private val windows: () -> Flow<SocialActivityWindow> = ::socialActivityWindows,
    private val onError: (String, Throwable) -> Unit = { _, _ -> },
    private val accessRevoked: (Throwable) -> Boolean = {
        it is FirebaseFirestoreException && it.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
    },
    private val retryMillis: Long = 30_000,
) {
    /** Called inside the signed-in user's sync job; canceling that job stops every child listener. */
    suspend fun run(owner: String) {
        windows().distinctUntilChanged().collectLatest { window ->
            coroutineScope {
                launch {
                    combine(
                        store.watchOwnDays(owner, window.start, window.end).distinctUntilChanged(),
                        store.watchGoal(owner).distinctUntilChanged(),
                    ) { days, goal -> days to goal }.collect { (days, goal) ->
                        if (goal != null && goal > 0) store.stageOwnDays(owner, days, goal, window.end)
                    }
                }
                launch {
                    store.watchFriends(owner).distinctUntilChanged().collectLatest { friends ->
                        store.retainFriends(owner, friends, window.start)
                        coroutineScope {
                            friends.forEach { friend ->
                                launch { observeFriend(owner, friend, window) }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Network failures keep the cache; permission failures discard it before retrying. */
    private suspend fun observeFriend(
        owner: String,
        friend: String,
        window: SocialActivityWindow,
    ) {
        while (true) {
            try {
                watchRemote(friend, window.start, window.end).collect {
                    store.replaceFriendDays(owner, friend, window.start, window.end, it)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (accessRevoked(error)) store.forgetFriend(owner, friend)
                onError(friend, error)
            }
            delay(retryMillis)
        }
    }
}

/** Checks for local midnight/month boundaries even if the app remains open all night. */
private fun socialActivityWindows(): Flow<SocialActivityWindow> =
    flow {
        while (true) {
            emit(socialActivityWindow())
            delay(60_000)
        }
    }

internal fun socialActivityWindow(now: Calendar = Calendar.getInstance()): SocialActivityWindow {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = now.timeZone }
    val month = (now.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val monday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -((get(Calendar.DAY_OF_WEEK) + 5) % 7)) }
    return SocialActivityWindow(minOf(format.format(month.time), format.format(monday.time)), format.format(now.time))
}
