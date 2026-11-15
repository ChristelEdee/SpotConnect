package com.example.spotconnect.layout

import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.example.spotconnect.navigation.HistoryRoute
import com.example.spotconnect.navigation.HomeRoute
import com.example.spotconnect.navigation.LocalNavigator
import com.example.spotconnect.navigation.ProfileRoute
import com.example.spotconnect.navigation.SocialRoute

/**
 * One tab in the bottom bar.
 *
 * @property label the tab's name, used as both its label and its placeholder icon.
 * @property matcher decides whether this tab is the selected one, given the destination on top.
 * When a tab's screen has children of its own, the matcher is the only thing that has to change
 * for the tab to stay highlighted on them.
 * @property onSelect what the tab does when it is tapped.
 */
data class NavBarItemSpec(
    val label: String,
    val matcher: (NavDestination?) -> Boolean,
    val onSelect: () -> Unit,
)

/**
 * The tab bar for the destinations behind the sign-in gate.
 *
 * Selection is derived from the current destination rather than kept as separate state, so the
 * highlighted tab can never disagree with the screen that is showing. Tapping the tab that is
 * already selected does nothing, which avoids rebuilding the screen the user is looking at.
 *
 * The icon is the tab's first letter for now: Material 3 no longer bundles the icon set, and a
 * letter needs no new dependency.
 */
@Composable
fun AppBottomBar(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val currentDestination = navigator.currentDestination()

    val items =
        listOf(
            NavBarItemSpec(
                label = "Home",
                matcher = { destination -> destination?.hasRoute<HomeRoute>() == true },
                onSelect = { navigator.selectTab(HomeRoute) },
            ),
            NavBarItemSpec(
                label = "Social",
                matcher = { destination -> destination?.hasRoute<SocialRoute>() == true },
                onSelect = { navigator.selectTab(SocialRoute) },
            ),
            NavBarItemSpec(
                label = "History",
                matcher = { destination -> destination?.hasRoute<HistoryRoute>() == true },
                onSelect = { navigator.selectTab(HistoryRoute) },
            ),
            NavBarItemSpec(
                label = "Profile",
                matcher = { destination -> destination?.hasRoute<ProfileRoute>() == true },
                onSelect = { navigator.selectTab(ProfileRoute) },
            ),
        )

    NavigationBar(modifier = modifier) {
        items.forEach { item ->
            val selected = item.matcher(currentDestination)
            NavigationBarItem(
                selected = selected,
                onClick = { if (!selected) item.onSelect() },
                icon = { Text(text = item.label.take(1)) },
                label = { Text(text = item.label) },
            )
        }
    }
}
