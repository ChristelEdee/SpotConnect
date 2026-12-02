package com.example.spotconnect.layout

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.example.spotconnect.R
import com.example.spotconnect.navigation.HistoryRoute
import com.example.spotconnect.navigation.HomeRoute
import com.example.spotconnect.navigation.LocalNavigator
import com.example.spotconnect.navigation.SocialRoute
import com.example.spotconnect.ui.theme.Jersey20

/**
 * One tab in the bottom bar.
 *
 * @property label the tab's name, used as both its label and its accessibility text.
 * @property iconRes the picture drawn above the label.
 * @property matcher decides whether this tab is the selected one, given the destination on top.
 * When a tab's screen has children of its own, the matcher is the only thing that has to change
 * for the tab to stay highlighted on them.
 * @property onSelect what the tab does when it is tapped.
 */
data class NavBarItemSpec(
    val label: String,
    @param:DrawableRes val iconRes: Int,
    val matcher: (NavDestination?) -> Boolean,
    val onSelect: () -> Unit,
    val badgeCount: Int = 0,
)

/**
 * The tab bar for the destinations behind the sign-in gate.
 *
 * It follows the mock-up: a light green bar with rounded top corners, and a raised capsule behind
 * the selected tab. The profile is not a tab any more; it is reached from the picture button in
 * [AppTopBar], so backing out of it returns to the tab that was open.
 *
 * Selection is derived from the current destination rather than kept as separate state, so the
 * highlighted tab can never disagree with the screen that is showing. The tabs are in the same order
 * as the tab list in `navigation/ScreenMotion.kt`, which decides where a swipe lands and which way
 * the screens slide; a tab added or moved here has to be added or moved there too. Tapping the tab that is
 * already selected does nothing, which avoids rebuilding the screen the user is looking at.
 */
@Composable
fun AppBottomBar(
    modifier: Modifier = Modifier,
    incomingRequests: Int = 0,
) {
    val navigator = LocalNavigator.current
    val currentDestination = navigator.currentDestination()

    val items =
        listOf(
            NavBarItemSpec(
                label = "Home",
                iconRes = R.drawable.ic_home,
                matcher = { destination -> destination?.hasRoute<HomeRoute>() == true },
                onSelect = { navigator.selectTab(HomeRoute) },
            ),
            NavBarItemSpec(
                label = "Social",
                iconRes = R.drawable.ic_people,
                matcher = { destination -> destination?.hasRoute<SocialRoute>() == true },
                onSelect = { navigator.selectTab(SocialRoute) },
                badgeCount = incomingRequests,
            ),
            NavBarItemSpec(
                label = "History",
                iconRes = R.drawable.ic_history,
                matcher = { destination -> destination?.hasRoute<HistoryRoute>() == true },
                onSelect = { navigator.selectTab(HistoryRoute) },
            ),
        )

    // Nudged from the scheme's container towards the accent: a little darker on the light theme
    // and a little lighter on the dark one, so the bar separates from the page in both.
    val barColor =
        lerp(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
            0.15f,
        )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = barColor,
        shape = RoundedCornerShape(topStart = 21.dp, topEnd = 21.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 9.dp, vertical = 7.5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                // Equal widths keep the three tabs in place when the selected capsule moves.
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    BottomBarItem(item = item, selected = item.matcher(currentDestination))
                }
            }
        }
    }
}

/** One tab: its picture over its Jersey 20 label, on a capsule when it is the selected tab. */
@Composable
private fun BottomBarItem(
    item: NavBarItemSpec,
    selected: Boolean,
) {
    val contentColor =
        if (selected) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
        }
    Column(
        modifier =
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                .selectable(selected = selected, role = Role.Tab, onClick = item.onSelect)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        BadgedBox(badge = {
            if (item.badgeCount > 0) Badge { Text(if (item.badgeCount > 99) "99+" else item.badgeCount.toString()) }
        }) {
            Icon(
                painter = painterResource(item.iconRes),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = contentColor,
            )
        }
        Text(
            text = item.label,
            color = contentColor,
            fontFamily = Jersey20,
            fontSize = 13.5.sp,
            lineHeight = 15.sp,
        )
    }
}
