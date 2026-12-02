package com.example.spotconnect.ui.history

import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.HistoryFilter
import com.example.spotconnect.ui.viewmodels.HistoryUiState
import com.example.spotconnect.ui.viewmodels.groupByDay
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The History list drawn from fixed state: grouping, empty states, and every tap reaching its callback. */
class HistoryContentTest {
    @get:Rule
    val rule = createComposeRule()

    private val encounters =
        listOf(
            HistoryEncounter("1", "John", "30-09-2026", isFriend = false, otherUserId = "u1"),
            HistoryEncounter("2", "Sam", "30-09-2026", isFriend = true, otherUserId = "u2"),
            HistoryEncounter("3", "Eli", "29-09-2026", isFriend = false, otherUserId = "u3"),
        )

    private val events = mutableListOf<String>()

    // "Friends" is both the label on a friend's card and the name of a filter chip, so each lookup
    // says which one it means: the card's label is a button, the chip is a checkbox.
    private val friendsOnACard = hasText("Friends") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    private val friendsFilterChip = hasText("Friends") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)

    private fun show(state: HistoryUiState = HistoryUiState(days = groupByDay(encounters))) {
        rule.setContent {
            SpotConnectTheme {
                Surface {
                    HistoryContent(
                        state = state,
                        onQueryChange = { events += "query:$it" },
                        onFilterChange = { events += "filter:$it" },
                        onAddClick = { events += "add:${it.displayName}" },
                        onProfileClick = { events += "profile:${it.displayName}" },
                        onBlockClick = { events += "block:${it.displayName}" },
                        onReportClick = { events += "report:${it.displayName}" },
                    )
                }
            }
        }
    }

    @Test
    fun encountersAreGroupedUnderTheirDay() {
        show()

        rule.onNodeWithText("30-09-2026").assertIsDisplayed()
        rule.onNodeWithText("29-09-2026").assertIsDisplayed()
        rule.onNodeWithText("You met John!").assertIsDisplayed()
        rule.onNodeWithText("You met Sam!").assertIsDisplayed()
        rule.onNodeWithText("You met Eli!").assertIsDisplayed()
    }

    @Test
    fun onlyPeopleWhoAreNotFriendsCanBeAdded() {
        show()

        assertEquals(2, rule.onAllNodesWithText("Add?").fetchSemanticsNodes().size)
        rule.onNode(friendsOnACard).assertIsNotEnabled()

        rule.onAllNodesWithText("Add?")[0].performClick()
        assertEquals(listOf("add:John"), events)
    }

    @Test
    fun pendingRequestsCannotBeSentAgain() {
        val pending = encounters.map { if (it.otherUserId == "u1") it.copy(isPending = true) else it }
        show(HistoryUiState(days = groupByDay(pending)))
        rule.onNodeWithText("Pending").assertIsNotEnabled()
        rule.onNode(friendsOnACard).assertIsNotEnabled()
        assertEquals(1, rule.onAllNodesWithText("Add?").fetchSemanticsNodes().size)
    }

    @Test
    fun tappingAPersonOpensTheirProfile() {
        show()

        rule.onNodeWithText("You met Eli!").performClick()

        assertEquals(listOf("profile:Eli"), events)
    }

    @Test
    fun theCardMenuOffersBlockAndReport() {
        show()

        rule.onNodeWithContentDescription("More options for John").performClick()
        rule.onNodeWithText("Block").performClick()
        rule.onNodeWithContentDescription("More options for Eli").performClick()
        rule.onNodeWithText("Report").performClick()

        assertEquals(listOf("block:John", "report:Eli"), events)
    }

    @Test
    fun searchingAndFilteringReportWhatWasAsked() {
        show()

        rule.onNodeWithText("Search for spots").performTextInput("Jo")
        rule.onNode(friendsFilterChip).performClick()

        assertEquals(listOf("query:Jo", "filter:${HistoryFilter.FRIENDS}"), events)
    }

    @Test
    fun aNewUserSeesTheEmptyMessage() {
        show(HistoryUiState())

        rule.onNodeWithText("No encounters to show").assertIsDisplayed()
    }

    @Test
    fun aSearchWithNoResultsSaysSo() {
        show(HistoryUiState(query = "Zed"))

        rule.onNodeWithText("No encounters match your search or filter").assertIsDisplayed()
    }

    @Test
    fun aFailedLoadOffersRetry() {
        var retried = 0
        rule.setContent {
            SpotConnectTheme {
                Surface { HistoryContent(HistoryUiState(error = "History could not be loaded."), onRetry = { retried++ }) }
            }
        }

        rule.onNodeWithText("Retry").performClick()

        assertEquals(1, retried)
    }
}
