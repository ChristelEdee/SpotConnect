package com.example.spotconnect.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which way each screen change moves, and where a swipe lands (issue #73). These are the rules the
 * NavHost's transitions and the swipe gesture both read.
 */
class ScreenMotionTest {
    @Test
    fun tabsSlideInTheOrderOfTheBar() {
        assertEquals(ScreenMotion.FORWARD, motionBetween(ScreenKey.HOME, ScreenKey.SOCIAL))
        assertEquals(ScreenMotion.FORWARD, motionBetween(ScreenKey.SOCIAL, ScreenKey.HISTORY))
        assertEquals(ScreenMotion.FORWARD, motionBetween(ScreenKey.HOME, ScreenKey.HISTORY))
        assertEquals(ScreenMotion.BACKWARD, motionBetween(ScreenKey.HISTORY, ScreenKey.SOCIAL))
        assertEquals(ScreenMotion.BACKWARD, motionBetween(ScreenKey.SOCIAL, ScreenKey.HOME))
    }

    @Test
    fun openingTheProfileSlidesForwardAndReturningReversesIt() {
        assertEquals(ScreenMotion.FORWARD, motionBetween(ScreenKey.HISTORY, ScreenKey.PROFILE))
        assertEquals(ScreenMotion.BACKWARD, motionBetween(ScreenKey.PROFILE, ScreenKey.HISTORY))
        assertEquals(ScreenMotion.BACKWARD, motionBetween(ScreenKey.PROFILE, ScreenKey.HOME))
    }

    @Test
    fun theSignInScreensSlideBetweenEachOther() {
        assertEquals(ScreenMotion.FORWARD, motionBetween(ScreenKey.LOG_IN, ScreenKey.SIGN_UP))
        assertEquals(ScreenMotion.BACKWARD, motionBetween(ScreenKey.SIGN_UP, ScreenKey.LOG_IN))
        assertEquals(ScreenMotion.FORWARD, motionBetween(ScreenKey.LOG_IN, ScreenKey.ONBOARDING))
    }

    @Test
    fun signingInOrOutFadesRatherThanSlides() {
        assertEquals(ScreenMotion.FADE, motionBetween(ScreenKey.LOG_IN, ScreenKey.HOME))
        assertEquals(ScreenMotion.FADE, motionBetween(ScreenKey.ONBOARDING, ScreenKey.HOME))
        assertEquals(ScreenMotion.FADE, motionBetween(ScreenKey.PROFILE, ScreenKey.LOG_IN))
    }

    @Test
    fun anUnknownScreenFades() {
        assertEquals(ScreenMotion.FADE, motionBetween(null, ScreenKey.LOG_IN))
        assertEquals(ScreenMotion.FADE, motionBetween(ScreenKey.HOME, null))
    }

    @Test
    fun swipingLeftGoesToTheNextTabAndRightToThePrevious() {
        assertEquals(SocialRoute, tabAfterSwipe(ScreenKey.HOME, SwipeDirection.TOWARDS_NEXT))
        assertEquals(HistoryRoute, tabAfterSwipe(ScreenKey.SOCIAL, SwipeDirection.TOWARDS_NEXT))
        assertEquals(SocialRoute, tabAfterSwipe(ScreenKey.HISTORY, SwipeDirection.TOWARDS_PREVIOUS))
        assertEquals(HomeRoute, tabAfterSwipe(ScreenKey.SOCIAL, SwipeDirection.TOWARDS_PREVIOUS))
    }

    @Test
    fun swipingPastEitherEndGoesNowhere() {
        assertNull(tabAfterSwipe(ScreenKey.HOME, SwipeDirection.TOWARDS_PREVIOUS))
        assertNull(tabAfterSwipe(ScreenKey.HISTORY, SwipeDirection.TOWARDS_NEXT))
    }

    @Test
    fun onlyTheTabsAreSwipeable() {
        assertTrue(isTab(ScreenKey.HOME))
        assertTrue(isTab(ScreenKey.SOCIAL))
        assertTrue(isTab(ScreenKey.HISTORY))
        assertFalse(isTab(ScreenKey.PROFILE))
        assertFalse(isTab(ScreenKey.LOG_IN))
        assertFalse(isTab(null))
        assertNull(tabAfterSwipe(ScreenKey.PROFILE, SwipeDirection.TOWARDS_NEXT))
    }
}
