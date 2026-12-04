package com.example.spotconnect.navigation

import kotlinx.serialization.Serializable

/*
 * Every place the app can navigate to.
 *
 * A destination is identified by a type, never by a string: the routes below are the only place a
 * destination's identity is written down. Renaming a screen renames a class, and code that tries to
 * open a route that no longer exists fails to compile instead of navigating into nothing.
 *
 * Navigation Compose turns a @Serializable type into a route, so a screen is declared here and then
 * consumed by the same type in the graph. A screen that needs arguments declares a data class, and
 * its constructor parameters become the route's arguments:
 *
 *     @Serializable
 *     data class EncounterDetailRoute(val encounterId: String) : Route
 *
 *     composable<EncounterDetailRoute> { entry ->
 *         EncounterDetailScreen(encounterId = entry.toRoute<EncounterDetailRoute>().encounterId)
 *     }
 *
 * The screens below take no arguments yet, so they are declared as data objects: one instance, and
 * nothing to encode in the back stack. The first screen that needs an argument becomes a data class
 * exactly as above, without changing how the graph is written.
 *
 * Every route here is a direct child of the app's single `NavHost`. Log In and Sign Up would
 * naturally be a nested graph, but the Navigation version this project uses resolves the start
 * destination only among the root graph's direct children, so a nested Log In cannot be where the
 * app starts. `Navigator.completeAuthentication` gives the same behaviour instead: signing in pops
 * through Log In inclusively, so the gate is behind the user either way.
 */

/**
 * A destination the user can be on.
 *
 * Every screen adds a subtype here, and the graph in [Router] answers it with a composable, so the
 * set of places the app can go is one file long and stays finite.
 */
sealed interface Route

/** The sign-in screen, and the app's start destination. */
@Serializable
data object LogInRoute : Route

/** Account creation. Reached from Log In, and returns to it with the system back button. */
@Serializable
data object SignUpRoute : Route

/**
 * The four welcome pages shown once to a new account, before its first Home.
 *
 * It is a full-window screen beside Log In and Sign Up rather than part of the tabs: it has no
 * bars, and it is reached from authentication so nobody who already finished it sees it again.
 */
@Serializable
data object OnboardingRoute : Route

/**
 * The welcome pages, replayed from the profile (issue #82).
 *
 * It shows the same pages as [OnboardingRoute], but it is pushed over the screen the user is on and
 * closes back to it, so watching the intro again neither enters the app at Home nor changes the
 * account's onboarding flag.
 */
@Serializable
data object OnboardingReplayRoute : Route

/** Today's steps, the step goal and the people met recently. */
@Serializable
data object HomeRoute : Route

/** The friends' step standings and their updates (issue #11); sample data until steps sync. */
@Serializable
data object SocialRoute : Route

/** The people the signed-in user has met, read from the Room cache. */
@Serializable
data object HistoryRoute : Route

/**
 * The signed-in user's profile: picture, name, bio, friends, and the account actions.
 *
 * Editing happens inside this destination rather than on a route of its own: the screen shows the
 * editor whenever the ViewModel holds a draft, so there is no second screen to navigate to and no
 * half-edited profile to leave behind.
 */
@Serializable
data object ProfileRoute : Route

/**
 * What the app is, opened from the info button in the top bar.
 *
 * The screen is pushed over the tab the user is on, so back returns there. Its page is empty for
 * now: the green "About us" heading is the whole content.
 */
@Serializable
data object AboutUsRoute : Route
