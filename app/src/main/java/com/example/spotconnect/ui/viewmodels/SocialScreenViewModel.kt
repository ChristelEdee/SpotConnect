package com.example.spotconnect.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/**
 * Everything the Social screen shows.
 *
 * Empty for now: the screen is still the placeholder the tab bar needs. The Social skeleton
 * (issue #11) adds the standings and the friends' updates here, so the layout keeps reading one
 * object.
 */
class SocialUiState

/**
 * The state behind the Social screen.
 *
 * The screen only draws [uiState] and reports taps, the same split as the History screen, so the
 * layout can be previewed with fixed data and this can be tested without Compose.
 */
class SocialViewModel : ViewModel() {
    var uiState by mutableStateOf(SocialUiState())
        private set
}
