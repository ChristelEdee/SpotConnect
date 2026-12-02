package com.example.spotconnect.navigation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The swipe between tabs on a real touch pipeline (issue #73): sideways swipes are reported, and a
 * vertical scroll underneath keeps working without ever turning into a swipe.
 */
class TabSwipeTest {
    @get:Rule
    val rule = createComposeRule()

    private val swipes = mutableListOf<SwipeDirection>()
    private val scroll = ScrollState(0)

    private fun show(enabled: Boolean = true) {
        rule.setContent {
            Box(
                Modifier
                    .fillMaxSize()
                    .testTag("tab")
                    .swipeBetweenTabs(enabled = enabled, onSwipe = { swipes += it }),
            ) {
                // A tall scrolling column, like Home and the History list.
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    repeat(40) { Text("Row $it", Modifier.height(48.dp)) }
                }
            }
        }
    }

    @Test
    fun swipingLeftAsksForTheNextTab() {
        show()

        rule.onNodeWithTag("tab").performTouchInput { swipeLeft() }

        assertEquals(listOf(SwipeDirection.TOWARDS_NEXT), swipes)
    }

    @Test
    fun swipingRightAsksForThePreviousTab() {
        show()

        rule.onNodeWithTag("tab").performTouchInput { swipeRight() }

        assertEquals(listOf(SwipeDirection.TOWARDS_PREVIOUS), swipes)
    }

    @Test
    fun scrollingUpAndDownStillScrollsAndIsNotASwipe() {
        show()

        rule.onNodeWithTag("tab").performTouchInput { swipeUp() }
        rule.waitForIdle()
        val scrolled = scroll.value
        rule.onNodeWithTag("tab").performTouchInput { swipeDown() }

        assertTrue("the list should have scrolled, was $scrolled", scrolled > 0)
        assertTrue(swipes.isEmpty())
    }

    @Test
    fun aSmallSlowNudgeIsNotASwipe() {
        show()

        rule.onNodeWithTag("tab").performTouchInput {
            swipeLeft(startX = centerX, endX = centerX - 40f, durationMillis = 600)
        }

        assertTrue(swipes.isEmpty())
    }

    @Test
    fun nothingIsReportedWhereSwipingIsOff() {
        show(enabled = false)

        rule.onNodeWithTag("tab").performTouchInput { swipeLeft() }

        assertTrue(swipes.isEmpty())
    }
}
