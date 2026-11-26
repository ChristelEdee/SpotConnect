package com.example.spotconnect.data.local

import com.example.spotconnect.provider.AppServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn

/**
 * One encounter with the cached person details needed by its card and profile sheet.
 *
 * This is the data layer's view of a row: the raw [Encounter] plus the two things the screen cannot
 * work out on its own, the other person's name and whether they are a friend already. Keeping it
 * here, rather than handing the UI model across, is what stops `data/` from depending on
 * `ui/history/`; the ViewModel turns these into `HistoryEncounter`s.
 *
 * @property id the encounter's own id, used as the list key.
 * @property otherName the other person's display name, or null while their profile hasn't synced.
 * @property time when the two phones met, used for the day heading.
 * @property isFriend true when an accepted friendship already exists.
 * @property otherUserId the person to open when the avatar or name is tapped.
 * @property profile cached profile details, or null until they have synced.
 */
data class EncounterSummary(
    val id: String,
    val otherName: String?,
    val time: Long,
    val isFriend: Boolean,
    val otherUserId: String = "",
    val profile: User? = null,
    val isPending: Boolean = false,
)

/**
 * The encounters the History screen shows, already filtered by blocks.
 *
 * The screen depends on this rather than on four repositories, so its ViewModel can be driven by a
 * test double. Adding "who was met" to the screen means changing one implementation, not every
 * caller.
 */
interface HistoryDataSource {
    /**
     * The visible encounters of [userId], newest first, emitted again whenever the cache changes.
     *
     * Encounter ids hidden by a block in either direction are left out, because a block hides both
     * people from each other.
     */
    fun watchEncounters(userId: String): Flow<List<EncounterSummary>>

    suspend fun sendRequest(
        userId: String,
        otherUserId: String,
    ): FriendRequestResult
}

/**
 * [HistoryDataSource] over the Room cache the shared sync fills from Firestore.
 *
 * Nothing here reads the network: the list is available immediately and after a restart without a
 * connection, and updates itself as the sync writes new encounters and names in.
 */
class RoomHistoryDataSource(
    private val app: AppServices,
) : HistoryDataSource {
    override suspend fun sendRequest(
        userId: String,
        otherUserId: String,
    ) = app.friendships.sendFriendRequest(userId, otherUserId)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun watchEncounters(userId: String): Flow<List<EncounterSummary>> =
        app.encounters
            .watchVisibleEncounters(userId, app.blocks.watchHiddenUserIds(userId))
            .flatMapLatest { encounters ->
                val otherUserIds = encounters.map { it.otherUserId }.distinct()
                combine(
                    app.users.watchUsers(otherUserIds),
                    app.friendships.watchFriends(userId),
                    app.friendships.watchIncomingRequests(userId),
                    app.friendships.watchOutgoingRequests(userId),
                ) { profiles, friendships, incoming, outgoing ->
                    val names = profiles.associate { it.userId to it.displayName }
                    val usersById = profiles.associateBy { it.userId }
                    val friends = friendIds(friendships, userId)
                    val pending = (incoming.map { it.requesterId } + outgoing.map { it.receiverId }).toSet()
                    encounters.map { encounter ->
                        EncounterSummary(
                            id = encounter.encounterId,
                            otherName = names[encounter.otherUserId],
                            time = encounter.time,
                            isFriend = encounter.otherUserId in friends,
                            otherUserId = encounter.otherUserId,
                            profile = usersById[encounter.otherUserId],
                            isPending = encounter.otherUserId in pending,
                        )
                    }
                }
            }.flowOn(Dispatchers.Default)
}

/** The people [userId] is friends with, whichever side of the row has their id. */
private fun friendIds(
    friendships: List<Friendship>,
    userId: String,
): Set<String> =
    friendships
        .mapNotNull { friendship ->
            when (userId) {
                friendship.requesterId -> friendship.receiverId
                friendship.receiverId -> friendship.requesterId
                else -> null
            }
        }.toSet()
