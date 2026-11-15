package com.example.spotconnect.layout

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The layout every screen is drawn inside.
 *
 * It owns the parts of the window that do not belong to a screen: the title bar, the tab bar, and
 * the padding they take up. A screen only supplies [content], so the app's look is defined once and
 * a screen cannot accidentally paint over the bars.
 *
 * The router puts this *above* the `NavHost` rather than having each screen call it, so the bars
 * stay still while screens animate underneath them. That is the hoisting step the course describes:
 * one instance of the layout, shared by every destination.
 *
 * @param title the title shown in [AppTopBar].
 * @param showsTopBar whether to draw the title bar. The sign-in screens do not want one.
 * @param showsBottomBar whether to draw the tab bar, which only makes sense behind the gate.
 * @param content the screen to draw in the space that is left.
 */
@Composable
fun MainLayout(
    title: String,
    modifier: Modifier = Modifier,
    showsTopBar: Boolean = true,
    showsBottomBar: Boolean = true,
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { if (showsTopBar) AppTopBar(title = title) },
        bottomBar = { if (showsBottomBar) AppBottomBar() },
        contentWindowInsets = contentWindowInsets,
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            content()
        }
    }
}
