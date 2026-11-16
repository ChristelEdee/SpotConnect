package com.example.spotconnect.ui.social

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.ui.viewmodels.SocialViewModel

/**
 * The Social tab.
 *
 * This is the stateful half, and it has no layout of its own: it gets the [SocialViewModel] and
 * hands its state to [SocialContent]. The top bar and the bottom navigation are part of the shared
 * layout around the screen, so they are not drawn here.
 *
 * @param viewModel the state behind the screen, scoped to this navigation entry.
 */
@Composable
fun SocialScreen(
    modifier: Modifier = Modifier,
    viewModel: SocialViewModel = viewModel(),
) {
    SocialContent(
        state = viewModel.uiState,
        modifier = modifier,
    )
}
