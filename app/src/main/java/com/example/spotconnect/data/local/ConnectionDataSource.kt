package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

enum class ConnectionStatus { NONE, CONNECTED, SENT, RECEIVED }

/** The signed-in user's relationship to the person whose profile is open. */
interface ConnectionDataSource {
    fun watchConnection(
        ownerId: String,
        otherId: String,
    ): Flow<ConnectionStatus>

    suspend fun connect(
        ownerId: String,
        otherId: String,
    ): FriendRequestResult
}

class RoomConnectionDataSource(
    private val friendships: FriendshipRepository,
) : ConnectionDataSource {
    override fun watchConnection(
        ownerId: String,
        otherId: String,
    ): Flow<ConnectionStatus> =
        combine(
            friendships.watchFriends(ownerId),
            friendships.watchOutgoingRequests(ownerId),
            friendships.watchIncomingRequests(ownerId),
        ) { friends, outgoing, incoming ->
            when {
                friends.any { it.requesterId == otherId || it.receiverId == otherId } -> ConnectionStatus.CONNECTED
                outgoing.any { it.receiverId == otherId } -> ConnectionStatus.SENT
                incoming.any { it.requesterId == otherId } -> ConnectionStatus.RECEIVED
                else -> ConnectionStatus.NONE
            }
        }

    override suspend fun connect(
        ownerId: String,
        otherId: String,
    ) = friendships.sendFriendRequest(ownerId, otherId)
}
