package com.example.spotconnect.ui.social

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.example.spotconnect.data.local.FriendRequests
import com.example.spotconnect.data.local.PendingFriendRequest
import com.example.spotconnect.data.local.User
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.FriendRequestsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Request controls against fixed state; no real accounts or database writes are used. */
class FriendRequestsContentTest {
    @get:Rule val rule = createComposeRule()
    private val incoming = PendingFriendRequest("alex", "me", 1, User("alex", "alex", "Alex Morgan"))
    private val outgoing = PendingFriendRequest("me", "sam", 2, User("sam", "sam", "Sam"))
    private val pending = FriendRequestsUiState(FriendRequests(listOf(incoming), listOf(outgoing)), isLoading = false)
    private val events = mutableListOf<String>()

    private val incomingHeading = hasText("Incoming requests") and isHeading()
    private val sentHeading = hasText("Sent requests") and isHeading()

    private fun show(
        state: FriendRequestsUiState,
        fontScale: Float = 1f,
    ) {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                SpotConnectTheme {
                    // A small phone's width, so large text has as little room as it would in real use.
                    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.width(360.dp).testTag(FRAME)) {
                        Box {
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

    @Test fun eachSectionSaysWhoHasToAnswerAndHowMany() {
        val second = PendingFriendRequest("jo", "me", 3, User("jo", "jo", "Jo"))
        show(pending.copy(requests = FriendRequests(listOf(incoming, second), listOf(outgoing))))
        rule
            .onNode(incomingHeading and hasContentDescription("2 requests"))
            .assertIsDisplayed()
        rule.onNode(incomingHeading and hasText("They asked to connect with you. Accept or decline.")).assertIsDisplayed()
        rule.onNode(sentHeading and hasContentDescription("1 request")).assertIsDisplayed()
        rule.onNode(sentHeading and hasText("You asked to connect. Waiting for them to answer.")).assertIsDisplayed()
    }

    @Test fun onlySentRequestsAreMarkedAsWaiting() {
        show(pending)
        rule.onAllNodesWithText("Waiting for a reply").assertCountEquals(1)
        val label = rule.onNodeWithText("Waiting for a reply").getUnclippedBoundsInRoot()
        val sam = rule.onNodeWithText("Sam").getUnclippedBoundsInRoot()
        val alex = rule.onNodeWithText("Alex Morgan").getUnclippedBoundsInRoot()
        assertTrue("the label should sit under Sam's name", label.top >= sam.bottom && label.top - sam.bottom < 48.dp)
        assertTrue("the label should not be on Alex's card", label.top > alex.bottom + 48.dp)
    }

    @Test fun screenReadersFindExactlyTwoSectionHeadings() {
        show(pending)
        rule.onAllNodes(isHeading()).assertCountEquals(2)
        rule.onNode(incomingHeading).assertIsDisplayed()
        rule.onNode(sentHeading).assertIsDisplayed()
    }

    @Test fun emptySectionsHaveUsefulMessagesAndNoCount() {
        show(FriendRequestsUiState(isLoading = false))
        rule.onNodeWithText("No incoming requests. New requests will appear here.").assertIsDisplayed()
        rule.onNodeWithText("No sent requests. Connect with people from History to send one.").assertIsDisplayed()
        rule.onAllNodes(hasContentDescription("request", substring = true)).assertCountEquals(0)
    }

    @Test fun eachHeadingStaysAtTheTopWhileItsSectionScrolls() {
        // Long enough in both sections that each heading would scroll away if it were not pinned.
        val received = (1..12).map { PendingFriendRequest("in$it", "me", it.toLong(), User("in$it", "in$it", "Person $it")) }
        val sent = (1..12).map { PendingFriendRequest("me", "out$it", it.toLong(), User("out$it", "out$it", "Friend $it")) }
        show(FriendRequestsUiState(FriendRequests(received, sent), isLoading = false))
        val list = rule.onNode(hasScrollToKeyAction())
        val top = list.getUnclippedBoundsInRoot().top

        list.performScrollToKey("incoming-in8:me")
        val incomingTop =
            rule
                .onNode(incomingHeading)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
                .top
        assertTrue("Incoming requests should be pinned to the top", incomingTop - top <= 16.dp)

        list.performScrollToKey("outgoing-me:out4")
        val sentTop =
            rule
                .onNode(sentHeading)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
                .top
        assertTrue("Sent requests should be pinned to the top", sentTop - top <= 16.dp)
    }

    @Test fun oneAndAHalfTimesTextFitsWithoutClipping() = checkFits(1.5f)

    @Test fun doubleTextFitsWithoutClipping() = checkFits(2f)

    private fun checkFits(fontScale: Float) {
        show(pending.copy(busy = setOf(incoming.key)), fontScale)
        assertNothingClipped()
        rule.onNodeWithText("Decline").assertIsDisplayed()
        rule.onNode(hasScrollToKeyAction()).performScrollToKey("outgoing-me:sam")
        assertNothingClipped()
        rule.onNodeWithText("Cancel request").assertIsDisplayed()
        rule.onNodeWithText("Waiting for a reply").assertIsDisplayed()
    }

    /**
     * Every piece of text on screen is whole: not cut off, not split mid-word, and not past the edge.
     *
     * Widths are checked line by line rather than with hasVisualOverflow, which reports any text
     * narrower than the space it was offered (a single letter in an avatar, say) as overflowing.
     */
    private fun assertNothingClipped() {
        val right = rule.onNodeWithTag(FRAME).getUnclippedBoundsInRoot().right
        val texts =
            rule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                .fetchSemanticsNodes()
        assertTrue(texts.isNotEmpty())
        texts.forEach { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.single()
            val text = layout.layoutInput.text.text
            assertFalse("\"$text\" is cut off at the bottom", layout.didOverflowHeight)
            for (line in 0 until layout.lineCount) {
                assertTrue("\"$text\" is cut off at the side", layout.getLineRight(line) <= layout.size.width + 1f)
                val end = layout.getLineEnd(line)
                if (end < text.length) {
                    assertFalse("\"$text\" is split mid-word", text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit())
                }
            }
            val textRight = with(rule.density) { node.boundsInRoot.right.toDp() }
            assertTrue("\"$text\" runs past the screen edge", textRight <= right + 1.dp)
        }
    }

    @Test fun busyIncomingRowDisablesBothActionsWithoutDisablingOtherRows() {
        show(pending.copy(busy = setOf(incoming.key)))
        rule.onNodeWithText("Accept").assertIsNotEnabled()
        rule.onNodeWithText("Decline").assertIsNotEnabled()
        rule.onNodeWithText("Cancel request").assertIsEnabled()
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

    private companion object {
        const val FRAME = "requests-frame"
    }
}
