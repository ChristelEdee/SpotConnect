package com.example.spotconnect.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class FriendRequestsFilteringTest {
    @Test fun blockedUsersInEitherDirectionAreHiddenFromBothLists() {
        val incoming =
            listOf(
                Friendship("blockedByMe", "owner", createdAt = 4),
                Friendship("blockedMe", "owner", createdAt = 3),
                Friendship("visible", "owner", createdAt = 2),
            )
        val outgoing =
            listOf(
                Friendship("owner", "blockedByMe", createdAt = 4),
                Friendship("owner", "blockedMe", createdAt = 3),
                Friendship("owner", "visible", createdAt = 2),
            )
        val (received, sent) = visiblePendingRequests("owner", incoming, outgoing, setOf("blockedByMe", "blockedMe"))
        assertEquals(listOf("visible"), received.map { it.requesterId })
        assertEquals(listOf("visible"), sent.map { it.receiverId })
    }

    @Test fun onlyOwnersPendingRequestsAreShownNewestFirst() {
        val rows =
            listOf(
                Friendship("a", "owner", createdAt = 1),
                Friendship("b", "owner", createdAt = 5),
                Friendship("c", "owner", status = FriendshipStatus.ACCEPTED, createdAt = 7),
                Friendship("d", "owner", status = FriendshipStatus.DECLINED, createdAt = 8),
                Friendship("e", "somebodyElse", createdAt = 9),
            )
        val (received, sent) = visiblePendingRequests("owner", rows, rows, emptySet())
        assertEquals(listOf("b", "a"), received.map { it.requesterId })
        assertEquals(emptyList<Friendship>(), sent)
    }
}
