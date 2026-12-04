package com.example.spotconnect.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.spotconnect.layout.LogOutPrompt
import com.example.spotconnect.layout.MainLayout
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.about.AboutUsScreen
import com.example.spotconnect.ui.history.HistoryScreen
import com.example.spotconnect.ui.login.LogInScreen
import com.example.spotconnect.ui.login.SignUpScreen
import com.example.spotconnect.ui.onboarding.OnboardingScreen
import com.example.spotconnect.ui.profile.ProfileScreen
import com.example.spotconnect.ui.social.SocialScreen
import com.example.spotconnect.ui.social.rememberFriendRequestsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.spotconnect.ui.home.HomeRoute as HomeScreenRoute

/**
 * The app's routing, and the only `NavHost` in the app.
 *
 * Everything routing-related is here: which screen answers which route, and what each screen does
 * when it wants to move. Screens receive those actions as callbacks, so a screen can be previewed
 * and tested without a back stack.
 *
 * The order of the three layers matters:
 * 1. [CompositionLocalProvider] publishes the [Navigator] as [LocalNavigator], so bars and screens
 *    can navigate without the navigator being threaded through their parameters.
 * 2. [MainLayout] wraps the `NavHost` instead of sitting inside it, so the bars are drawn once and
 *    do not animate with each screen change.
 * 3. The `NavHost` holds the destinations from [Route].
 *
 * All destinations are siblings here on purpose. Grouping sign-in under a nested graph is the
 * tidier structure, but this Navigation version resolves a graph's start destination only among its
 * own direct children, so a start destination inside a nested graph fails at launch with
 * "Cannot find startDestination". [Navigator.completeAuthentication] reproduces the behaviour a
 * nested auth graph would have given: signing in pops through Log In inclusively, leaving no way
 * back to the gate.
 *
 * The layout's bars are chosen from the current destination by [chromeFor], which is the single
 * place that decides what the window looks like around a screen. How each change moves is decided by
 * [motionBetween], and swiping between the tabs by [swipeBetweenTabs].
 */
@Composable
fun Router(modifier: Modifier = Modifier) {
    val requestsViewModel = rememberFriendRequestsViewModel()
    val navController = rememberNavController()
    val navigator = rememberNavigator(navController)
    val destination = navigator.currentDestination()
    val section = sectionFor(destination)
    val chrome = chromeFor(section)

    val profileRequest by LocalAppServices.current.encounterAlerts.profileRequest
        .collectAsStateWithLifecycle()
    val isOnHome = destination?.hasRoute<HomeRoute>() == true
    LaunchedEffect(profileRequest, section, isOnHome) {
        if (profileRequest != null && section == ScreenSection.MAIN && !isOnHome) navigator.selectTab(HomeRoute)
    }
    // Signing out is asked for twice — by the profile's Log out button, and by backing out of the
    // tabs — so the work is written once and both callers use it.
    val signOut = {
        Firebase.auth.signOut()
        navigator.completeSignOut()
    }
    var isLeavingApp by rememberSaveable { mutableStateOf(false) }

    // Back from the tabs is the one back press that would leave the app and end the session, so it
    // asks first instead of closing silently. Inside the tabs there is a destination underneath,
    // and back belongs to it: History returns to Home, and the profile editor cancels its draft.
    BackHandler(enabled = section == ScreenSection.MAIN && !navigator.canGoBack()) {
        isLeavingApp = true
    }

    if (isLeavingApp) {
        LogOutPrompt(
            onConfirm = {
                isLeavingApp = false
                signOut()
            },
            onDismiss = { isLeavingApp = false },
        )
    }

    CompositionLocalProvider(LocalNavigator provides navigator) {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            MainLayout(
                showsTopBar = chrome.showsTopBar,
                showsBottomBar = chrome.showsBottomBar,
                incomingRequests = requestsViewModel.uiState.incomingCount,
            ) {
                // Every change slides or fades as ScreenMotion decides, and a sideways swipe on a tab
                // moves to the next or previous one (issue #73).
                NavHost(
                    navController = navController,
                    startDestination = LogInRoute,
                    modifier = Modifier.swipeBetweenTabs(enabled = isTab(screenKeyOf(destination)), onSwipe = navigator::swipeTab),
                    enterTransition = screenEnterTransition,
                    exitTransition = screenExitTransition,
                    popEnterTransition = screenEnterTransition,
                    popExitTransition = screenExitTransition,
                ) {
                    composable<LogInRoute> {
                        LogInScreen(
                            onLoginClick = { needsOnboarding ->
                                navigator.completeAuthentication(needsOnboarding)
                            },
                            onSignUpClick = { navigator.navigate(SignUpRoute) },
                        )
                    }

                    // Sign Up goes back to Log In rather than starting a second copy of the gate.
                    composable<SignUpRoute> {
                        SignUpScreen(
                            // Signing up always means a new account, so the welcome pages come next.
                            onSignUpClick = { navigator.completeAuthentication(needsOnboarding = true) },
                            onLoginClick = { navigator.back() },
                        )
                    }

                    // Home brings its own ViewModel and step counter; the graph only answers the
                    // route, so the screen keeps its screen-scoped state.
                    composable<OnboardingRoute> {
                        OnboardingScreen(onFinished = navigator::completeOnboarding)
                    }

                    // The same pages, opened from the profile: finishing them goes back there instead
                    // of into the app, and the onboarding flag is already saved.
                    composable<OnboardingReplayRoute> {
                        OnboardingScreen(onFinished = { navigator.back() })
                    }

                    composable<HomeRoute> { HomeScreenRoute() }
                    composable<SocialRoute> { SocialScreen(requestsViewModel = requestsViewModel) }
                    composable<HistoryRoute> { HistoryScreen() }

                    // Opened from the info button in the top bar; back returns to the screen below.
                    composable<AboutUsRoute> { AboutUsScreen() }

                    // Logging out from the profile shares the sign-out above, so the button and a
                    // confirmed back press cannot drift apart.
                    composable<ProfileRoute> {
                        ProfileScreen(onLogout = signOut, onViewIntro = navigator::replayOnboarding)
                    }
                }
            }
        }
    }
}
