package com.example.spotconnect.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.spotconnect.layout.MainLayout
import com.example.spotconnect.ui.history.HistoryScreen
import com.example.spotconnect.ui.home.HomeScreen
import com.example.spotconnect.ui.login.LogInScreen
import com.example.spotconnect.ui.login.SignUpScreen
import com.example.spotconnect.ui.social.SocialScreen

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
 * place that decides what the window looks like around a screen.
 */
@Composable
fun Router(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val navigator = rememberNavigator(navController)
    val chrome = chromeFor(sectionFor(navigator.currentDestination()))
    val title = stringResource(chrome.titleRes)

    CompositionLocalProvider(LocalNavigator provides navigator) {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            MainLayout(
                title = title,
                showsTopBar = chrome.showsTopBar,
                showsBottomBar = chrome.showsBottomBar,
            ) {
                NavHost(
                    navController = navController,
                    startDestination = LogInRoute,
                ) {
                    composable<LogInRoute> {
                        LogInScreen(
                            onLoginClick = navigator::completeAuthentication,
                            onSignUpClick = { navigator.navigate(SignUpRoute) },
                        )
                    }

                    // Sign Up goes back to Log In rather than starting a second copy of the gate.
                    composable<SignUpRoute> {
                        SignUpScreen(
                            onSignUpClick = navigator::completeAuthentication,
                            onLoginClick = { navigator.back() },
                        )
                    }

                    // History's add button is left at the screen's own default: adding a spot is not
                    // built yet.
                    composable<HomeRoute> { HomeScreen() }
                    composable<SocialRoute> { SocialScreen() }
                    composable<HistoryRoute> { HistoryScreen() }
                }
            }
        }
    }
}
