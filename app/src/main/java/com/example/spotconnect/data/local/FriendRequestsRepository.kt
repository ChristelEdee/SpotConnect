package com.example.spotconnect.data.local

import com.example.spotconnect.provider.AppServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** A pending relationship and the other person's cached profile. */
data class PendingFriendRequest(
    val requesterId: String,
    val receiverId: String,
    val createdAt: Long,
    val profile: User? = null,
) {
    val key: String get() = "$requesterId:$receiverId"
}

data class FriendRequests(
    val incoming: List<PendingFriendRequest> = emptyList(),
    val outgoing: List<PendingFriendRequest> = emptyList(),
)

enum class FriendRequestAction { ACCEPT, DECLINE, CANCEL }

/** Request operations exposed to the UI, independent of Room and Firebase. */
interface FriendRequestsRepository {
    fun watchRequests(userId: String): Flow<FriendRequests>

    suspend fun respond(
        userId: String,
        request: PendingFriendRequest,
        action: FriendRequestAction,
    )
}

/** Reads the shared Room cache and uses the existing friendship repository's queued writes. */
class RoomFriendRequestsRepository(
    private val services: AppServices,
) : FriendRequestsRepository {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun watchRequests(userId: String): Flow<FriendRequests> =
        combine(
            services.friendships.watchIncomingRequests(userId),
            services.friendships.watchOutgoingRequests(userId),
            services.blocks.watchHiddenUserIds(userId),
        ) { incoming, outgoing, hidden ->
            visiblePendingRequests(userId, incoming, outgoing, hidden)
        }.flatMapLatest { (incoming, outgoing) ->
            val otherIds = (incoming.map { it.requesterId } + outgoing.map { it.receiverId }).distinct()
            services.users.watchUsers(otherIds).map { profiles ->
                val byId = profiles.associateBy { it.userId }

                fun Friendship.row(otherId: String) = PendingFriendRequest(requesterId, receiverId, createdAt, byId[otherId])
                FriendRequests(
                    incoming = incoming.map { it.row(it.requesterId) },
                    outgoing = outgoing.map { it.row(it.receiverId) },
                )
            }
        }.flowOn(Dispatchers.Default)

    /** Rechecks direction, pending status, and blocks so stale buttons cannot act on hidden rows. */
    override suspend fun respond(
        userId: String,
        request: PendingFriendRequest,
        action: FriendRequestAction,
    ) {
        val incoming = action != FriendRequestAction.CANCEL
        require(if (incoming) request.receiverId == userId else request.requesterId == userId)
        val otherId = if (incoming) request.requesterId else request.receiverId
        check(!services.blocks.isBlockedBetween(userId, otherId)) { "This request is no longer available." }
        val current =
            if (incoming) {
                services.friendships.watchIncomingRequests(userId).first()
            } else {
                services.friendships.watchOutgoingRequests(userId).first()
            }
        check(current.any { it.requesterId == request.requesterId && it.receiverId == request.receiverId }) {
            "This request is no longer pending."
        }
        when (action) {
            FriendRequestAction.ACCEPT -> services.friendships.acceptRequest(request.requesterId, userId)
            FriendRequestAction.DECLINE -> services.friendships.declineRequest(request.requesterId, userId)
            FriendRequestAction.CANCEL -> services.friendships.cancelRequest(userId, request.receiverId)
        }
    }
}

/** Both block directions are represented in hiddenIds; neither belongs in a visible request list. */
internal fun visiblePendingRequests(
    userId: String,
    incoming: List<Friendship>,
    outgoing: List<Friendship>,
    hiddenIds: Set<String>,
): Pair<List<Friendship>, List<Friendship>> =
    incoming
        .filter { it.receiverId == userId && it.status == FriendshipStatus.PENDING && it.requesterId !in hiddenIds }
        .sortedByDescending { it.createdAt } to
        outgoing
            .filter { it.requesterId == userId && it.status == FriendshipStatus.PENDING && it.receiverId !in hiddenIds }
            .sortedByDescending { it.createdAt }
