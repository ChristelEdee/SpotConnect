package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

enum class NotificationKind { MET, NEW_FRIEND }

data class NotificationItem(
    val id: String,
    val kind: NotificationKind,
    val otherUserId: String,
    val time: Long,
    val displayName: String? = null,
    val photoUrl: String? = null,
)

class NotificationRepository(
    private val encounterDao: EncounterDao,
    private val friendshipDao: FriendshipDao,
    private val dismissedDao: DismissedNotificationDao,
) {
    fun watchRecent(
        ownerId: String,
        since: Long,
    ): Flow<List<NotificationItem>> =
        combine(
            encounterDao.watchEncountersSince(ownerId, since),
            friendshipDao.watchFriends(ownerId),
            dismissedDao.watchDismissedIds(ownerId),
        ) { encounters, friends, dismissed ->
            val met =
                encounters.distinctBy { it.otherUserId }.map { encounter ->
                    NotificationItem(
                        // The ID has to be same every time the list is rebuilt, or a dismissal wouldn't stick.
                        id = "met:${encounter.encounterId}",
                        kind = NotificationKind.MET,
                        otherUserId = encounter.otherUserId,
                        time = encounter.time,
                    )
                }
            val newFriends =
                friends.filter { it.createdAt >= since }.map { friendship ->
                    NotificationItem(
                        id = "friend:${friendship.requesterId}:${friendship.receiverId}",
                        kind = NotificationKind.NEW_FRIEND,
                        otherUserId = if (friendship.requesterId == ownerId) friendship.receiverId else friendship.requesterId,
                        time = friendship.createdAt,
                    )
                }
            val hidden = dismissed.toSet()
            (met + newFriends).filter { it.id !in hidden }.sortedByDescending { it.time }
        }

    suspend fun dismiss(
        ownerId: String,
        itemIds: List<String>,
        now: Long = System.currentTimeMillis(),
    ) {
        if (itemIds.isEmpty()) return
        dismissedDao.saveDismissed(itemIds.map { DismissedNotification(ownerId, it, now) })
        dismissedDao.deleteDismissedBefore(ownerId, now - WINDOW_MILLIS)
    }

    companion object {
        const val WINDOW_MILLIS = 48 * 60 * 60 * 1000L
    }
}
