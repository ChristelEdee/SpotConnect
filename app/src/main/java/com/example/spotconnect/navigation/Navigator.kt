package com.example.spotconnect.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

/**
 * The app's navigation, behind one small interface.
 *
 * Screens and bars never touch a [NavController]. They ask the provider for this class instead, so
 * every rule about what a destination means lives here: which stack signing in replaces, how a tab
 * is selected, what the back button does. Without that, each screen would have to repeat the
 * options it passes to `navigate`, and the rules would drift apart.
 */
class Navigator(
    private val navController: NavController,
) {
    /**
     * The destination on top right now.
     *
     * This is read during composition, so the layout and the tab bar redraw when the destination
     * changes. It is null for the first frame, before the back stack has a destination.
     */
    @Composable
    fun currentDestination(): NavDestination? = navController.currentBackStackEntryAsState().value?.destination

    /** Go to [route], leaving the back stack as it is. */
    fun navigate(route: Route) {
        navController.navigate(route)
    }

    /**
     * Go back one destination.
     *
     * Returns false when there was nothing to go back to, which is the case on the start
     * destination; the caller decides what that means.
     */
    fun back(): Boolean = navController.popBackStack()

    /**
     * Whether there is a destination underneath the current one.
     *
     * This tells back apart from leaving: with nothing underneath, going back ends the session
     * rather than moving within the app, so the caller asks the user before that happens.
     */
    fun canGoBack(): Boolean = navController.previousBackStackEntry != null

    /**
     * Open the About us screen.
     *
     * `launchSingleTop` keeps a second tap on the info button from stacking another copy while the
     * screen is already open; back then returns to the screen the user came from.
     */
    fun openAboutUs() {
        navController.navigate(AboutUsRoute) {
            launchSingleTop = true
        }
    }

    /**
     * Take the user into the app after they log in or sign up.
     *
     * The stack is popped through Log In inclusively, so both the sign-in screen and Sign Up (when
     * the user came that way) leave the back stack. This is the behaviour a nested sign-in graph
     * would give, without needing one: after signing in, back cannot return to the gate.
     * `launchSingleTop` keeps a double tap from opening two Home destinations.
     */
    fun completeAuthentication(needsOnboarding: Boolean = false) {
        navController.navigate(if (needsOnboarding) OnboardingRoute else HomeRoute) {
            popUpTo<LogInRoute> { inclusive = true }
            launchSingleTop = true
        }
    }

    /**
     * Leave onboarding for the first tab.
     *
     * Onboarding is popped off the stack, so back from Home cannot return to it. The flag saved
     * when the user pressed Get started is what keeps it from appearing again on the next sign-in.
     */
    fun completeOnboarding() {
        navController.navigate(HomeRoute) {
            popUpTo<OnboardingRoute> { inclusive = true }
            launchSingleTop = true
        }
    }

    /**
     * Replay the welcome pages over the screen the user is on (issue #82).
     *
     * The pages are pushed onto the stack rather than replacing it, so closing them returns to the
     * profile they were opened from. The onboarding flag is left alone: the flag was already saved,
     * and finishing the pages again only writes the same value.
     */
    fun replayOnboarding() {
        navController.navigate(OnboardingReplayRoute) {
            launchSingleTop = true
        }
    }

    /**
     * Select a tab.
     *
     * The tabs are siblings and Home is the first of them, so the stack is popped back to Home
     * while each tab's state is saved; the target tab's saved state is then restored. That keeps an
     * open History list and a scrolled Home exactly as the user left them when they come back, and
     * keeps the stack from growing with every tab tap.
     */
    fun selectTab(route: Route) {
        navController.navigate(route) {
            popUpTo<HomeRoute> { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    /**
     * Move one tab along after a swipe (issue #73), the same way tapping that tab in the bar would.
     *
     * Going through [selectTab] is what keeps the back stack identical whether the user taps or
     * swipes. A swipe off either end, or on a screen that isn't a tab, does nothing.
     */
    fun swipeTab(direction: SwipeDirection) {
        val target = tabAfterSwipe(screenKeyOf(navController.currentDestination), direction) ?: return
        selectTab(target)
    }

    /**
     * Return to the sign-in gate after the user logs out.
     *
     * Nothing of the signed-in session may stay on the back stack, or back would walk into the
     * previous account's screens. Home is the first tab, so popping through it inclusively empties
     * the tabs along with the state [selectTab] saved for them, and the gate is pushed onto what
     * is left. Interacting with the app is the only way here, which is why the sign-out itself is
     * the caller's job.
     */
    fun completeSignOut() {
        navController.navigate(LogInRoute) {
            popUpTo<HomeRoute> { inclusive = true }
            launchSingleTop = true
        }
    }
}

/**
 * The navigator every screen and bar reads.
 *
 * It is provided once above the [Router]'s `NavHost`, which is why any screen can navigate without
 * one being handed to it through three layers of parameters. Reading it without a provider is a
 * programming mistake rather than a state the app can be in, so the default throws.
 */
val LocalNavigator =
    compositionLocalOf<Navigator> {
        error("No Navigator provided. Wrap the UI with CompositionLocalProvider(LocalNavigator provides navigator).")
    }

/**
 * Builds the navigator that [LocalNavigator] provides.
 *
 * The controller is created here by default so a caller that only wants routing does not have to
 * keep one around; the [Router] passes its own, because the `NavHost` has to share it.
 */
@Composable
fun rememberNavigator(navController: NavController = rememberNavController()): Navigator =
    remember(navController) { Navigator(navController) }
