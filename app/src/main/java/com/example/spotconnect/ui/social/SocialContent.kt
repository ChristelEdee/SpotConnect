package com.example.spotconnect.ui.social

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.example.spotconnect.R
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.SocialUiState

/**
 * The Social screen, drawn from [state] alone.
 *
 * This is the stateless half, so a preview can render it without a ViewModel. It still shows the
 * placeholder title; the real layout (standings and friends' updates) is issue #11 and replaces this
 * body without touching [SocialScreen] or the routing.
 */
@Composable
fun SocialContent(
    @Suppress("UNUSED_PARAMETER") state: SocialUiState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = stringResource(R.string.social_title), style = MaterialTheme.typography.headlineLarge)
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SocialContentPreview() {
    SpotConnectTheme {
        Surface {
            SocialContent(state = SocialUiState())
        }
    }
}
