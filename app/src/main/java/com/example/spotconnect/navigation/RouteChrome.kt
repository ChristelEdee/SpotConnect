package com.example.spotconnect.navigation

import androidx.annotation.StringRes
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.example.spotconnect.R

/**
 * The part of the app a destination belongs to.
 *
 * Screens are grouped rather than listed one by one because the shared layout only needs to know
 * whether a screen sits behind the sign-in gate. A new screen inside a group therefore needs no
 * change to the layout at all.
 */
enum class ScreenSection {
    /** Log In and Sign Up: full-window screens with no bars above or below them. */
    AUTH,

    /** The tabs: a title bar above and the tab bar below. */
    MAIN,
}

/**
 * What the shared layout draws around the current screen.
 *
 * @property titleRes the top bar title, taken from the app's string resources so it is translated
 * with the rest of the app.
 * @property showsTopBar whether the title bar is drawn.
 * @property showsBottomBar whether the tab bar is drawn.
 */
data class RouteChrome(
    @get:StringRes val titleRes: Int,
    val showsTopBar: Boolean,
    val showsBottomBar: Boolean,
)

/**
 * The chrome for [section]. This is the single source of truth for which bars a screen gets.
 *
 * The sign-in screens paint their own gradient over the whole window, so they get no bars. `null`
 * means no destination has resolved yet: drawing bars for that first frame would flash them over
 * the sign-in screen, so it draws none until there is a destination to frame.
 */
fun chromeFor(section: ScreenSection?): RouteChrome =
    when (section) {
        ScreenSection.MAIN ->
            RouteChrome(
                titleRes = R.string.app_name,
                showsTopBar = true,
                showsBottomBar = true,
            )

        ScreenSection.AUTH, null ->
            RouteChrome(
                titleRes = R.string.app_name,
                showsTopBar = false,
                showsBottomBar = false,
            )
    }

/**
 * Which section [destination] belongs to, or null when it is not one the layout knows about.
 *
 * Routes are matched by type. A screen that moves into another graph changes its route and the
 * answer here, and nothing else; a destination that matches nothing gets no bars, which fails
 * visibly instead of framing the wrong screen.
 */
fun sectionFor(destination: NavDestination?): ScreenSection? =
    when {
        destination == null -> null

        destination.hasRoute<HomeRoute>() ||
            destination.hasRoute<SocialRoute>() ||
            destination.hasRoute<HistoryRoute>() ||
            destination.hasRoute<ProfileRoute>() -> ScreenSection.MAIN

        destination.hasRoute<LogInRoute>() ||
            destination.hasRoute<SignUpRoute>() -> ScreenSection.AUTH

        else -> null
    }
