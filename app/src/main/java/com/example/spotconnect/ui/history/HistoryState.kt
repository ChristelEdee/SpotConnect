package com.example.spotconnect.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.spotconnect.SpotConnectApp
import com.example.spotconnect.data.local.Encounter
import com.example.spotconnect.data.local.Friendship
import com.example.spotconnect.data.local.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The signed-in user's History, read from the Room cache.
 *
 * Nothing here asks Firestore: the cache is filled by the sync while the app is online, so the list
 * is available immediately, and after a restart, without a connection. A user whose profile hasn't
 * arrived yet is shown as [UNKNOWN_NAME] rather than dropped, because the encounter itself is real.
 */
@Composable
fun rememberHistoryState(): List<HistoryEncounter> {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as SpotConnectApp }
    val userId by app.session.userIdFlow.collectAsStateWithLifecycle(initialValue = app.session.currentUserId)

    // The user's encounters, minus anyone hidden by a block in either direction.
    val encountersFlow: Flow<List<Encounter>> =
        remember(userId) {
            userId?.let { app.encounters.watchVisibleEncounters(it, app.blocks.watchHiddenUserIds(it)) } ?: flowOf(emptyList())
        }
    val encounters by encountersFlow.collectAsStateWithLifecycle(emptyList())

    // Accepted friends, so a card can show "Added" instead of "Add?".
    val friendsFlow: Flow<List<Friendship>> =
        remember(userId) {
            userId?.let { app.friendships.watchFriends(it) } ?: flowOf(emptyList())
        }
    val friendships by friendsFlow.collectAsStateWithLifecycle(emptyList())

    // The names of the people in the list, cached from the cloud by the sync.
    val otherUserIds = remember(encounters) { encounters.map { it.otherUserId }.distinct() }
    val profilesFlow: Flow<List<User>> = remember(otherUserIds) { app.users.watchUsers(otherUserIds) }
    val profiles by profilesFlow.collectAsStateWithLifecycle(emptyList())

    val names = remember(profiles) { profiles.associate { it.userId to it.displayName } }
    val friendIds =
        remember(friendships, userId) {
            val currentUserId = userId
            friendships
                .mapNotNull { friendship ->
                    when (currentUserId) {
                        friendship.requesterId -> friendship.receiverId
                        friendship.receiverId -> friendship.requesterId
                        else -> null
                    }
                }.toSet()
        }

    return remember(encounters, names, friendIds) {
        encounters.map { encounter ->
            HistoryEncounter(
                id = encounter.encounterId,
                displayName = names[encounter.otherUserId] ?: UNKNOWN_NAME,
                dateLabel = dayLabel(encounter.time),
                isFriend = encounter.otherUserId in friendIds,
            )
        }
    }
}

// The mock-up groups the list by day, written day-month-year.
private fun dayLabel(time: Long): String = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(time))

private const val UNKNOWN_NAME = "Someone"
