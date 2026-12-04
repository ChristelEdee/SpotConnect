package com.example.spotconnect.ui.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.layout.LocalTopBarInset
import com.example.spotconnect.ui.theme.SpotConnectTheme

/**
 * The About us screen, reached from the info button in the top bar.
 *
 * The page is empty for now: the green "About us" heading is its whole content. The top bar and the
 * tab bar are part of the shared layout around the screen, so they are not drawn here; the heading
 * is inset for the bar so it sits below it at rest, the same way the other screens do.
 */
@Composable
fun AboutUsScreen(modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(start = 24.dp, top = 24.dp + LocalTopBarInset.current, end = 24.dp),
    ) {
        Text(
            text = stringResource(R.string.about_us_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AboutUsScreenPreview() {
    SpotConnectTheme {
        Surface {
            AboutUsScreen()
        }
    }
}
