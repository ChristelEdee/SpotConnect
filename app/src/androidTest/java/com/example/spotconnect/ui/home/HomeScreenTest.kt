package com.example.spotconnect.ui.home

import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.spotconnect.ui.steps.StepCountStatus
import com.example.spotconnect.ui.theme.SpotConnectTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The Home screen drawn from a fixed summary, the way HomeRoute hands it the ViewModel's state. */
class HomeScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private fun show(
        summary: HomeSummary = dummyHomeSummary,
        stepCount: StepCountStatus = StepCountStatus.Counting(steps = 8150),
        onAction: () -> Unit = {},
    ) {
        rule.setContent {
            SpotConnectTheme {
                Surface {
                    HomeScreen(
                        summary = summary,
                        stepCount = stepCount,
                        onStepCountActionClick = onAction,
                        // The map is drawn, but a UI test must not call OpenStreetMap's servers.
                        downloadMapTiles = false,
                    )
                }
            }
        }
    }

    @Test
    fun aLoadedHomeGreetsTheUserAndShowsTheirDay() {
        show()

        rule.onNodeWithText("Welcome back, Jane Doe!").assertIsDisplayed()
        rule.onNodeWithText("8,150").assertIsDisplayed()
        rule.onNodeWithText("1,850 remaining", substring = true).assertIsDisplayed()
        rule.onNodeWithText("You've crossed 5 other Spots recently!").assertIsDisplayed()
    }

    @Test
    fun reachingTheGoalSaysSo() {
        show(stepCount = StepCountStatus.Counting(steps = 12000))

        rule.onNodeWithText("Goal reached!").assertIsDisplayed()
    }

    @Test
    fun oneSpotUsesTheSingular() {
        show(summary = dummyHomeSummary.copy(spotsCrossedRecently = 1))

        rule.onNodeWithText("You've crossed 1 other Spot recently!").assertIsDisplayed()
    }

    @Test
    fun aMissingPermissionOffersToAskForIt() {
        var asked = 0
        show(stepCount = StepCountStatus.PermissionNeeded, onAction = { asked++ })

        rule.onNodeWithText("Allow step counting").performClick()

        assertEquals(1, asked)
    }

    @Test
    fun beforeTheFirstReadingItWaitsInsteadOfShowingZero() {
        show(stepCount = StepCountStatus.WaitingForSteps)

        rule.onNodeWithText("Waiting for your step counter", substring = true).assertIsDisplayed()
        rule.onNodeWithText("0").assertDoesNotExist()
    }

    @Test
    fun aCountThatStartedTodaySaysSince() {
        show(stepCount = StepCountStatus.Counting(steps = 120, countedSince = 1_795_953_600_000))

        rule.onNodeWithText("Counted since", substring = true).assertIsDisplayed()
    }

    @Test
    fun aWholeDayCountHasNoSinceNote() {
        show()

        rule.onNodeWithText("Counted since", substring = true).assertDoesNotExist()
    }

    @Test
    fun aPhoneWithoutAStepCounterExplainsIt() {
        show(stepCount = StepCountStatus.SensorUnavailable)

        rule.onNodeWithText("doesn't have a step counter", substring = true).assertIsDisplayed()
    }
}
