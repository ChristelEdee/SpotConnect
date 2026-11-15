package com.example.spotconnect.ui.social

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * The Social tab.
 *
 * A placeholder that was previously drawn by the activity: the tab bar needs a destination, and the
 * route needs a screen. The real screen (friends, requests, people met recently) is issue #11, and
 * replaces this file's body without touching routing.
 */
@Composable
fun SocialScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = "Social", style = MaterialTheme.typography.headlineLarge)
    }
}
