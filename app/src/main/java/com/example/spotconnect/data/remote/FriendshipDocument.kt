package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.Friendship
import com.example.spotconnect.data.local.FriendshipStatus

/**
 * Maps [Friendship] to and from a `friendships/{requesterId}_{receiverId}` document.
 *
 * A friendship belongs to two users, so it can't live under either one's path. The document id
 * joins the two Firebase uids with an underscore, which is safe because a uid never contains one.
 * The ids are also written in the body, so a document stays readable even when it is fetched by id.
 */
object FriendshipDocument {
    const val COLLECTION = "friendships"

    fun documentId(
        requesterId: String,
        receiverId: String,
    ): String = "${requesterId}_$receiverId"

    fun documentId(friendship: Friendship): String = documentId(friendship.requesterId, friendship.receiverId)

    fun toDocument(friendship: Friendship): Map<String, Any?> =
        mapOf(
            "requesterId" to friendship.requesterId,
            "receiverId" to friendship.receiverId,
            "status" to friendship.status.name,
            "createdAt" to friendship.createdAt,
        )

    /** Returns null when the document is missing a field or holds a status this app doesn't know. */
    fun fromDocument(document: Map<String, Any?>): Friendship? {
        val requesterId = document.documentString("requesterId") ?: return null
        val receiverId = document.documentString("receiverId") ?: return null
        val statusName = document.documentString("status") ?: return null
        val createdAt = document.documentLong("createdAt") ?: return null

        // An unknown status means the document was written by a newer version of the app, so it is
        // treated as unreadable rather than silently becoming a pending request.
        val status = FriendshipStatus.entries.firstOrNull { it.name == statusName } ?: return null

        return Friendship(
            requesterId = requesterId,
            receiverId = receiverId,
            status = status,
            createdAt = createdAt,
        )
    }
}
