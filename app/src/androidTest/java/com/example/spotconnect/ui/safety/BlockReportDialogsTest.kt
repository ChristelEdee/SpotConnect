package com.example.spotconnect.ui.safety

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.spotconnect.data.local.BlockedUser
import com.example.spotconnect.data.remote.ReportReason
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.BlockReportUiState
import com.example.spotconnect.ui.viewmodels.ReportDraft
import com.example.spotconnect.ui.viewmodels.SafetyTarget
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The block and report dialogs and the blocked users list, drawn from the ViewModel's state. */
class BlockReportDialogsTest {
    @get:Rule
    val rule = createComposeRule()

    private val alex = SafetyTarget("b", "Alex")
    private val events = mutableListOf<String>()

    private fun show(state: BlockReportUiState) {
        rule.setContent {
            SpotConnectTheme {
                BlockReportDialogs(
                    state = state,
                    onConfirmBlock = { events += "confirm" },
                    onReasonSelect = { events += "reason:$it" },
                    onAlsoBlockChange = { events += "alsoBlock:$it" },
                    onSubmitReport = { events += "send" },
                    onDismiss = { events += "dismiss" },
                )
            }
        }
    }

    @Test
    fun blockingExplainsWhatHappensAndAsksToConfirm() {
        show(BlockReportUiState(confirmingBlock = alex))

        rule.onNodeWithText("Block Alex?").assertIsDisplayed()
        rule.onNodeWithText("You can unblock them from your profile", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Block").performClick()
        rule.onNodeWithText("Cancel").performClick()

        assertEquals(listOf("confirm", "dismiss"), events)
    }

    @Test
    fun theBlockButtonsWaitWhileSaving() {
        show(BlockReportUiState(confirmingBlock = alex, isWorking = true))

        rule.onNodeWithText("Block").assertIsNotEnabled()
        rule.onNodeWithText("Cancel").assertIsNotEnabled()
    }

    @Test
    fun aReportCannotBeSentWithoutAReason() {
        show(BlockReportUiState(report = ReportDraft(alex)))

        rule.onNodeWithText("Send report").assertIsNotEnabled()
        rule.onNodeWithText("Harassment or bullying").performClick()
        rule.onNodeWithText("Also block Alex").performClick()

        assertEquals(listOf("reason:${ReportReason.HARASSMENT}", "alsoBlock:false"), events)
    }

    @Test
    fun aReportWithAReasonCanBeSent() {
        show(BlockReportUiState(report = ReportDraft(alex, reason = ReportReason.SPAM)))

        rule.onNodeWithText("Send report").assertIsEnabled().performClick()

        assertEquals(listOf("send"), events)
    }

    @Test
    fun theBlockedListUnblocksTheRightPerson() {
        var users by mutableStateOf(listOf(BlockedUser("b", "Alex Morgan", "alexmorgan"), BlockedUser("c", null, null)))
        val unblocked = mutableListOf<String>()
        rule.setContent {
            SpotConnectTheme {
                Surface {
                    BlockedUsersList(users = users, isWorking = false, onUnblock = {
                        unblocked += it.userId
                        users = users - it
                    })
                }
            }
        }

        rule.onNodeWithText("Someone").assertIsDisplayed()
        rule.onNodeWithText("@alexmorgan").assertIsDisplayed()
        rule.onNodeWithText("Alex Morgan").assertIsDisplayed()
        rule.onAllNodesWithText("Unblock")[0].performClick()

        assertEquals(listOf("b"), unblocked)
        rule.onNodeWithText("Alex Morgan").assertDoesNotExist()
    }

    @Test
    fun anEmptyBlockedListSaysSo() {
        rule.setContent { SpotConnectTheme { Surface { BlockedUsersList(emptyList(), isWorking = false, onUnblock = {}) } } }

        rule.onNodeWithText("You haven't blocked anyone.").assertIsDisplayed()
    }
}
