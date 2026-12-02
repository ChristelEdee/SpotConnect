package com.example.spotconnect.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * The real screen transitions and tab swipe, on a NavHost set up like the Router's but with plain
 * pages, so no sign-in or Firebase is needed (issue #73). Each change is stopped half-way to check
 * which way the pages are moving.
 */
class ScreenTransitionsTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var navController: NavHostController
    private lateinit var navigator: Navigator

    @Before
    fun setup() {
        rule.setContent {
            val controller = rememberNavController()
            navController = controller
            navigator = rememberNavigator(controller)
            val destination = controller.currentBackStackEntryAsState().value?.destination
            NavHost(
                navController = controller,
                startDestination = HomeRoute,
                modifier = Modifier.swipeBetweenTabs(enabled = isTab(screenKeyOf(destination)), onSwipe = navigator::swipeTab),
                enterTransition = screenEnterTransition,
                exitTransition = screenExitTransition,
                popEnterTransition = screenEnterTransition,
                popExitTransition = screenExitTransition,
            ) {
                composable<HomeRoute> { Page("Home") }
                composable<SocialRoute> { Page("Social") }
                composable<HistoryRoute> { Page("History") }
                composable<ProfileRoute> { Page("Profile") }
            }
        }
        rule.waitForIdle()
    }

    @Composable
    private fun Page(name: String) {
        Box(Modifier.fillMaxSize().testTag(name)) { Text(name) }
    }

    private fun left(name: String) =
        rule
            .onNodeWithTag(name)
            .fetchSemanticsNode()
            .boundsInRoot.left

    /** Starts [change] and stops the clock half-way through its transition. */
    private fun halfway(change: Navigator.() -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { navigator.change() }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(SCREEN_MOTION_MILLIS / 2L)
    }

    private fun finish() {
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    @Test
    fun theNextTabComesInFromTheRight() {
        halfway { selectTab(SocialRoute) }

        assertTrue("Social should be coming in from the right", left("Social") > 0f)
        assertTrue("Home should be leaving to the left", left("Home") < 0f)

        finish()
        assertEquals(0f, left("Social"))
        rule.onNodeWithTag("Home").assertDoesNotExist()
    }

    @Test
    fun thePreviousTabComesInFromTheLeft() {
        rule.runOnIdle { navigator.selectTab(HistoryRoute) }
        rule.waitForIdle()

        halfway { selectTab(SocialRoute) }

        assertTrue("Social should be coming in from the left", left("Social") < 0f)
        assertTrue("History should be leaving to the right", left("History") > 0f)
        finish()
    }

    @Test
    fun theProfileOpensForwardsAndBackReversesIt() {
        halfway { navigate(ProfileRoute) }
        assertTrue("Profile should come in from the right", left("Profile") > 0f)
        finish()

        halfway { back() }
        assertTrue("Home should come back from the left", left("Home") < 0f)
        assertTrue("Profile should leave to the right", left("Profile") > 0f)
        finish()
    }

    @Test
    fun swipingMovesBetweenTabsWithTheSameBackStackAsTapping() {
        rule.onRoot().performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipeLeft() }
        rule.waitForIdle()

        rule.runOnIdle {
            assertTrue(navController.currentDestination?.hasRoute<HistoryRoute>() == true)
            // Selecting a tab keeps only Home underneath, so back still goes straight to Home.
            assertTrue(navController.previousBackStackEntry?.destination?.hasRoute<HomeRoute>() == true)
        }
    }

    @Test
    fun swipingPastTheLastTabStaysPut() {
        rule.runOnIdle { navigator.selectTab(HistoryRoute) }
        rule.waitForIdle()

        rule.onRoot().performTouchInput { swipeLeft() }
        rule.waitForIdle()

        rule.runOnIdle { assertTrue(navController.currentDestination?.hasRoute<HistoryRoute>() == true) }
    }
}
