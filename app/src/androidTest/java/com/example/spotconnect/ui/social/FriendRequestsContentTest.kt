package com.example.spotconnect.ui.social

import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.spotconnect.data.local.FriendRequests
import com.example.spotconnect.data.local.PendingFriendRequest
import com.example.spotconnect.data.local.User
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.FriendRequestsUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Request controls against fixed state; no real accounts or database writes are used. */
class FriendRequestsContentTest {
    @get:Rule val rule = createComposeRule()
    private val incoming = PendingFriendRequest("alex", "me", 1, User("alex", "alex", "Alex Morgan"))
    private val outgoing = PendingFriendRequest("me", "sam", 2, User("sam", "sam", "Sam"))
    private val pending = FriendRequestsUiState(FriendRequests(listOf(incoming), listOf(outgoing)), isLoading = false)
    private val events = mutableListOf<String>()

    private fun show(state: FriendRequestsUiState) {
        rule.setContent {
            SpotConnectTheme {
                Surface {
                    FriendRequestsContent(
                        state,
                        onAccept = { events += "accept:${it.key}" },
                        onDecline = { events += "decline:${it.key}" },
                        onCancel = { events += "cancel:${it.key}" },
                        onRetry = { events += "retry" },
                    )
                }
            }
        }
    }

    @Test fun showsProfilesAndForwardsAllRequestActions() {
        show(pending)
        rule.onNodeWithText("Alex Morgan").assertIsDisplayed()
        rule.onNodeWithText("Sam").assertIsDisplayed()
        rule.onNodeWithText("Accept").performClick()
        rule.onNodeWithText("Decline").performClick()
        rule.onNodeWithText("Cancel request").performClick()
        assertEquals(listOf("accept:alex:me", "decline:alex:me", "cancel:me:sam"), events)
    }

    @Test fun busyIncomingRowDisablesBothActionsWithoutDisablingOtherRows() {
        show(pending.copy(busy = setOf(incoming.key)))
        rule.onNodeWithText("Accept").assertIsNotEnabled()
        rule.onNodeWithText("Decline").assertIsNotEnabled()
        rule.onNodeWithText("Cancel request").assertIsEnabled()
    }

    @Test fun emptySectionsHaveUsefulMessages() {
        show(FriendRequestsUiState(isLoading = false))
        rule.onNodeWithText("No incoming requests. New requests will appear here.").assertIsDisplayed()
        rule.onNodeWithText("No sent requests. Connect with people from History to send one.").assertIsDisplayed()
    }

    @Test fun readFailureOffersRetry() {
        show(FriendRequestsUiState(isLoading = false, error = "Requests could not be loaded."))
        rule.onNodeWithText("Requests could not be loaded.").assertIsDisplayed()
        rule.onNodeWithText("Retry").performClick()
        assertEquals(listOf("retry"), events)
    }

    @Test fun failedActionStaysVisibleForRetry() {
        show(pending.copy(actionErrors = mapOf(incoming.key to "Please try again.")))
        rule.onNodeWithText("Please try again.").assertIsDisplayed()
        rule.onNodeWithText("Accept").assertIsEnabled()
    }
}
