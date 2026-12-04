package com.example.spotconnect.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.navigation.LocalNavigator
import com.example.spotconnect.navigation.ProfileRoute
import com.example.spotconnect.ui.notifications.NotificationsButton

/** The height of the bar below the status bar; [MainLayout] adds the status bar to it. */
internal val AppTopBarHeight = 56.dp

/**
 * The bar above every screen behind the sign-in gate.
 *
 * The mock-up puts no title here: the screen's own heading is the page's title, so the bar only
 * holds the controls that belong to the app rather than to a screen. The info button sits on the left;
 * notifications, which is styled but not wired up yet, and the profile picture button sit on the right,
 * which is how the profile is reached now that it is no longer a tab.
 *
 * The bar is painted in the page's own background and fades out towards its bottom edge. It floats
 * over the page instead of insetting it, so scrolling content slides under the bar and dissolves as
 * it goes. The fade stays fully opaque for the top three quarters and only gives way over the last
 * quarter. The icons are drawn after the background, so the fade never touches them.
 */
@Composable
fun AppTopBar(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val barColor = MaterialTheme.colorScheme.background

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to barColor,
                        0.5f to barColor,
                        1f to barColor.copy(alpha = 0f),
                    ),
                ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(AppTopBarHeight)
                    .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AboutButton(onClick = navigator::openAboutUs)
            Spacer(modifier = Modifier.weight(1f))
            NotificationsButton()
            Spacer(modifier = Modifier.width(4.dp))
            ProfileButton(onClick = { navigator.selectTab(ProfileRoute) })
        }
    }
}

/** The small info button on the left of the top bar: opens the About us screen. */
@Composable
private fun AboutButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            painter = painterResource(R.drawable.ic_info),
            contentDescription = stringResource(R.string.about_us_title),
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** The round profile picture button in the top bar, drawn over the person placeholder icon. */
@Composable
private fun ProfileButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_person),
                contentDescription = "Profile",
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
