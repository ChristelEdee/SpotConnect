package com.example.spotconnect.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.ProfileConnectionState
import com.example.spotconnect.ui.viewmodels.ProfileDetails

/** Shows another user's cached details without editing or account controls. */
@Composable
fun ReadOnlyProfileView(
    profile: ProfileDetails?,
    fallbackName: String,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    val displayed = profile ?: ProfileDetails(displayName = fallbackName)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ),
                ).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProfilePhoto(displayed)

        Text(displayed.displayName, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)

        if (profile == null) {
            Text(stringResource(R.string.history_profile_not_cached), textAlign = TextAlign.Center)
        } else {
            Text("@${profile.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                profile.bio.ifBlank { stringResource(R.string.history_profile_no_bio) },
                textAlign = TextAlign.Center,
            )
        }
        actions()
    }
}

@Preview(showBackground = true)
@Composable
private fun ReadOnlyProfilePreview() {
    SpotConnectTheme {
        Surface {
            ReadOnlyProfileView(ProfileDetails("Alex Morgan", "alexmorgan", "Enjoying the outdoors."), "Alex Morgan") {
                ProfileConnectionAction(ProfileConnectionState(userId = "alex", isLoading = false), onConnect = {})
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun UncachedReadOnlyProfilePreview() {
    SpotConnectTheme {
        Surface {
            ReadOnlyProfileView(null, "Someone") {
                ProfileConnectionAction(ProfileConnectionState(userId = "someone", isLoading = false), onConnect = {})
            }
        }
    }
}
