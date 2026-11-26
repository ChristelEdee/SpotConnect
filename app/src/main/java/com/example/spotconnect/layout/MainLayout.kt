package com.example.spotconnect.layout

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp

/**
 * How much of the window the top bar covers, including the status bar.
 *
 * The bar floats over the page so that content can slide under it and fade away. A screen therefore
 * adds this to the top padding *inside* its scrolling content: its first line sits below the bar at
 * rest and travels under it when the page scrolls. Previews get 0 dp, so a screen renders exactly as
 * it would with no bar above it.
 */
val LocalTopBarInset = staticCompositionLocalOf { 0.dp }

/**
 * The layout every screen is drawn inside.
 *
 * It owns the parts of the window that do not belong to a screen: the top bar, the tab bar, and
 * the padding they take up. A screen only supplies [content], so the app's look is defined once and
 * a screen cannot accidentally paint over the bars.
 *
 * The router puts this *above* the `NavHost` rather than having each screen call it, so the bars
 * stay still while screens animate underneath them. That is the hoisting step the course describes:
 * one instance of the layout, shared by every destination.
 *
 * The top bar is deliberately not part of the content inset: it is drawn over the page and fades out
 * towards its bottom, so scrolled content dissolves into it instead of ending at a hard line. Screens
 * keep their first line clear of it with [LocalTopBarInset], applied inside their scroll.
 *
 * @param showsTopBar whether to draw the top bar. The sign-in screens do not want one.
 * @param showsBottomBar whether to draw the tab bar, which only makes sense behind the gate.
 * @param content the screen to draw in the space that is left.
 */
@Composable
fun MainLayout(
    modifier: Modifier = Modifier,
    showsTopBar: Boolean = true,
    showsBottomBar: Boolean = true,
    incomingRequests: Int = 0,
    content: @Composable () -> Unit,
) {
    // The sign-in screens paint their own gradient over the whole window and have no bars, so they
    // must not be inset for bars that are not there.
    val contentWindowInsets =
        if (showsTopBar) {
            ScaffoldDefaults.contentWindowInsets
        } else {
            WindowInsets(0, 0, 0, 0)
        }

    val topBarInset =
        if (showsTopBar) {
            WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + AppTopBarHeight
        } else {
            0.dp
        }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { if (showsTopBar) AppTopBar() },
        bottomBar = { if (showsBottomBar) AppBottomBar(incomingRequests = incomingRequests) },
        contentWindowInsets = contentWindowInsets,
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        CompositionLocalProvider(LocalTopBarInset provides topBarInset) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(
                            start = innerPadding.calculateStartPadding(layoutDirection),
                            // The top bar floats over the page, so it does not inset the content:
                            // each screen leaves room for it inside its own scroll.
                            top = if (showsTopBar) 0.dp else innerPadding.calculateTopPadding(),
                            end = innerPadding.calculateEndPadding(layoutDirection),
                            bottom = innerPadding.calculateBottomPadding(),
                        ),
            ) {
                content()
            }
        }
    }
}
