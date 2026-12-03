package com.example.spotconnect.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute

/** How long every screen change takes: long enough to read as motion, short enough not to slow anyone down. */
const val SCREEN_MOTION_MILLIS = 250

/**
 * The screens the transitions and the swipe know about, each with its place in its row.
 *
 * A row is a set of screens that sit side by side: the sign-in screens, and the tabs followed by the
 * profile. Moving to a screen further along a row slides forwards, moving back slides back, and
 * moving between rows fades, because signing in or out is not a step sideways.
 */
enum class ScreenKey(
    val row: Int,
    val place: Int,
) {
    LOG_IN(row = 0, place = 0),
    SIGN_UP(row = 0, place = 1),
    ONBOARDING(row = 0, place = 2),
    HOME(row = 1, place = 0),
    SOCIAL(row = 1, place = 1),
    HISTORY(row = 1, place = 2),
    PROFILE(row = 1, place = 3),
}

/** The tabs in the order the bar shows them; swiping left goes one tab further along this list. */
private val tabs: List<Pair<ScreenKey, Route>> =
    listOf(
        ScreenKey.HOME to HomeRoute,
        ScreenKey.SOCIAL to SocialRoute,
        ScreenKey.HISTORY to HistoryRoute,
    )

/** Which way a screen change moves. */
enum class ScreenMotion {
    /** The new screen comes in from the right, as for the next tab or opening the profile. */
    FORWARD,

    /** The new screen comes in from the left, as for the previous tab or going back. */
    BACKWARD,

    /** The screens cross-fade, as when signing in or out. */
    FADE,
}

/** Which way a swipe went, as the user sees it. */
enum class SwipeDirection(
    val step: Int,
) {
    /** A swipe to the left, bringing in the next tab. */
    TOWARDS_NEXT(step = 1),

    /** A swipe to the right, bringing back the previous tab. */
    TOWARDS_PREVIOUS(step = -1),
}

/** The key for [destination], or null for a destination the motion doesn't know. */
fun screenKeyOf(destination: NavDestination?): ScreenKey? =
    when {
        destination == null -> null
        destination.hasRoute<LogInRoute>() -> ScreenKey.LOG_IN
        destination.hasRoute<SignUpRoute>() -> ScreenKey.SIGN_UP
        destination.hasRoute<OnboardingRoute>() ||
            destination.hasRoute<OnboardingReplayRoute>() -> ScreenKey.ONBOARDING
        destination.hasRoute<HomeRoute>() -> ScreenKey.HOME
        destination.hasRoute<SocialRoute>() -> ScreenKey.SOCIAL
        destination.hasRoute<HistoryRoute>() -> ScreenKey.HISTORY
        destination.hasRoute<ProfileRoute>() -> ScreenKey.PROFILE
        else -> null
    }

/**
 * How moving from [from] to [to] should look.
 *
 * Going back is the same change in reverse, so it gets the opposite motion without a separate rule:
 * Home to Profile is [ScreenMotion.FORWARD], so Profile back to Home is [ScreenMotion.BACKWARD].
 */
fun motionBetween(
    from: ScreenKey?,
    to: ScreenKey?,
): ScreenMotion =
    when {
        from == null || to == null || from.row != to.row -> ScreenMotion.FADE
        to.place >= from.place -> ScreenMotion.FORWARD
        else -> ScreenMotion.BACKWARD
    }

/** The tab a swipe in [direction] lands on from [current], or null when there is no tab that way. */
fun tabAfterSwipe(
    current: ScreenKey?,
    direction: SwipeDirection,
): Route? {
    val index = tabs.indexOfFirst { it.first == current }
    if (index < 0) return null
    return tabs.getOrNull(index + direction.step)?.second
}

/** True when [key] is one of the tabs, the only screens a swipe moves between. */
fun isTab(key: ScreenKey?): Boolean = tabs.any { it.first == key }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.motion(): ScreenMotion =
    motionBetween(screenKeyOf(initialState.destination), screenKeyOf(targetState.destination))

/**
 * The screen coming in. Slides cover the full width, so the two screens sit side by side instead of
 * overlapping, and there is never a frame where both are drawn on top of each other.
 */
val screenEnterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    when (motion()) {
        ScreenMotion.FORWARD -> slideInHorizontally(tween(SCREEN_MOTION_MILLIS, easing = FastOutSlowInEasing)) { width -> width }
        ScreenMotion.BACKWARD -> slideInHorizontally(tween(SCREEN_MOTION_MILLIS, easing = FastOutSlowInEasing)) { width -> -width }
        ScreenMotion.FADE -> fadeIn(tween(SCREEN_MOTION_MILLIS))
    }
}

/** The screen going out, moving the same way as the one coming in. */
val screenExitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    when (motion()) {
        ScreenMotion.FORWARD -> slideOutHorizontally(tween(SCREEN_MOTION_MILLIS, easing = FastOutSlowInEasing)) { width -> -width }
        ScreenMotion.BACKWARD -> slideOutHorizontally(tween(SCREEN_MOTION_MILLIS, easing = FastOutSlowInEasing)) { width -> width }
        ScreenMotion.FADE -> fadeOut(tween(SCREEN_MOTION_MILLIS))
    }
}
