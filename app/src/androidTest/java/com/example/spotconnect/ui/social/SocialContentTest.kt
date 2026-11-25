package com.example.spotconnect.ui.social

import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.spotconnect.data.local.FriendUpdateKind
import com.example.spotconnect.data.local.FriendUpdateSummary
import com.example.spotconnect.data.local.StandingSummary
import com.example.spotconnect.data.local.StandingsPeriod
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.SocialUiState
import com.example.spotconnect.ui.viewmodels.groupUpdatesByDay
import com.example.spotconnect.ui.viewmodels.rankStandings
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The Social screen drawn from fixed standings and updates. */
class SocialContentTest {
    @get:Rule
    val rule = createComposeRule()

    private val standings =
        listOf(
            StandingSummary("1", "Jeff", 12450, isSelf = false),
            StandingSummary("2", "Eli", 10100, isSelf = false),
            StandingSummary("me", null, 5400, isSelf = true),
        )
    private val updates = listOf(FriendUpdateSummary("u1", "John", FriendUpdateKind.WALKED_STEPS, 6500, 1_790_784_000_000))

    @Test
    fun theLeaderAndTheGapAreShown() {
        rule.setContent {
            SpotConnectTheme { Surface { SocialContent(SocialUiState(standings = rankStandings(standings))) } }
        }

        rule.onNodeWithText("Today's standings").assertIsDisplayed()
        rule.onNodeWithText("Jeff is winning by 2,350 steps!").assertIsDisplayed()
        // The chart is read out as one sentence instead of seven bars.
        rule.onNodeWithContentDescription("1. Jeff, 12,450 steps", substring = true).assertIsDisplayed()
    }

    @Test
    fun choosingAPeriodReportsIt() {
        val picked = mutableListOf<StandingsPeriod>()
        rule.setContent {
            SpotConnectTheme {
                Surface { SocialContent(SocialUiState(standings = rankStandings(standings)), onPeriodSelect = { picked += it }) }
            }
        }

        rule.onNodeWithText("This month").performClick()

        assertEquals(listOf(StandingsPeriod.THIS_MONTH), picked)
    }

    @Test
    fun aCheerReportsTheUpdateAndShowsAsGiven() {
        val cheered = mutableListOf<String>()
        rule.setContent {
            SpotConnectTheme {
                Surface {
                    SocialContent(
                        SocialUiState(updateDays = groupUpdatesByDay(updates), cheered = setOf("u1")),
                        onCheerClick = { cheered += it },
                    )
                }
            }
        }

        rule.onNodeWithText("John walked 6,500 steps!").assertIsDisplayed()
        rule.onNodeWithContentDescription("Cheer for John").assertIsOn().performClick()

        assertEquals(listOf("u1"), cheered)
    }

    @Test
    fun noFriendsAndNoUpdatesShowTheEmptyMessages() {
        rule.setContent { SpotConnectTheme { Surface { SocialContent(SocialUiState()) } } }

        rule.onNodeWithText("No Spots to compete with yet", substring = true).assertIsDisplayed()
        rule.onNodeWithText("No updates from your Spots yet.").assertIsDisplayed()
    }

    @Test
    fun anUpdateNotCheeredYetIsOff() {
        rule.setContent {
            SpotConnectTheme { Surface { SocialContent(SocialUiState(updateDays = groupUpdatesByDay(updates))) } }
        }

        rule.onNodeWithContentDescription("Cheer for John").assertIsOff()
    }
}
