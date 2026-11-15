package com.example.spotconnect.layout

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The title bar shared by every screen that has one.
 *
 * It lives in its own file so the layout can change once for the whole app, and so a screen never
 * has to know which app bar is in use. [title] is passed in rather than hardcoded, because the
 * shared layout decides it from the current destination.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
) {
    TopAppBar(
        modifier = modifier,
        title = { Text(text = title) },
    )
}
