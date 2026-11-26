package com.example.spotconnect.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.ui.profile.ProfilePhoto
import com.example.spotconnect.ui.safety.SafetyMenuButton
import com.example.spotconnect.ui.viewmodels.ProfileDetails

/**
 * One encounter in the list: a pill-shaped card with the person's avatar, "You met <name>!" and the
 * Add / Added action on the right.
 *
 * The avatar uses the cached profile's image URL. [AddSpotButton] stays
 * private because nothing else uses it yet; a second screen wanting it is the moment to move it to
 * `ui/components/` as well, rather than copying it.
 *
 * @param encounter who was met and whether they are a friend already.
 * @param onAddClick runs when the Add action is pressed; an existing friend's card ignores taps.
 * @param onBlockClick runs when Block is picked from the card's menu.
 * @param onReportClick runs when Report is picked from the card's menu.
 */
@Composable
fun EncounterCard(
    encounter: HistoryEncounter,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSending: Boolean = false,
    pendingOverride: Boolean = false,
    onProfileClick: () -> Unit = {},
    onBlockClick: () -> Unit = {},
    onReportClick: () -> Unit = {},
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 72.dp).height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfilePhoto(
                profile = encounter.profile ?: ProfileDetails(displayName = encounter.displayName),
                modifier =
                    Modifier
                        .padding(start = 12.dp)
                        .size(48.dp)
                        .clickable(enabled = encounter.otherUserId.isNotBlank(), onClickLabel = "View profile", onClick = onProfileClick),
            )
            Text(
                text = stringResource(R.string.history_you_met, encounter.displayName),
                modifier =
                    Modifier
                        .weight(1f)
                        .clickable(enabled = encounter.otherUserId.isNotBlank(), onClickLabel = "View profile", onClick = onProfileClick)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // An encounter whose person is unknown has nobody to block or report.
            if (encounter.otherUserId.isNotBlank()) {
                SafetyMenuButton(name = encounter.displayName, onBlock = onBlockClick, onReport = onReportClick)
            }
            AddSpotButton(
                isFriend = encounter.isFriend,
                isPending = encounter.isPending || pendingOverride,
                isSending = isSending,
                enabled = encounter.otherUserId.isNotBlank(),
                onClick = onAddClick,
            )
        }
    }
}

/**
 * The Add / Added action at the end of a card.
 *
 * "Added" uses a muted green so the "Add?" action stands out, as in the mock-up, and is not
 * clickable: the tap that matters is adding someone who is not a friend yet.
 */
@Composable
private fun AddSpotButton(
    isFriend: Boolean,
    isPending: Boolean,
    isSending: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (isFriend) MaterialTheme.colorScheme.inversePrimary else MaterialTheme.colorScheme.primary
    val contentColor = if (isFriend) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary

    Box(
        modifier =
            modifier
                .fillMaxHeight()
                .width(96.dp)
                .background(containerColor)
                .clickable(enabled = enabled && !isFriend && !isPending && !isSending, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text =
                stringResource(
                    when {
                        isFriend -> R.string.history_added
                        isPending -> R.string.history_pending
                        isSending -> R.string.profile_connection_sending
                        else -> R.string.history_add
                    },
                ),
            color = contentColor,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}
