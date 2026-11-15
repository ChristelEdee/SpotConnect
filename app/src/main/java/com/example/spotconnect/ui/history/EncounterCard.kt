package com.example.spotconnect.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R

/**
 * One encounter in the list: a pill-shaped card with the person's avatar, "You met <name>!" and the
 * Add / Added action on the right.
 *
 * The card draws the two pieces it needs — [DefaultAvatar] and [AddSpotButton] — privately, because
 * nothing else uses them yet. A second screen wanting either is the moment to move it to a shared
 * component file, rather than copying it here.
 *
 * @param encounter who was met and whether they are a friend already.
 * @param onAddClick runs when the Add action is pressed; an existing friend's card ignores taps.
 */
@Composable
fun EncounterCard(
    encounter: HistoryEncounter,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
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
            DefaultAvatar(modifier = Modifier.padding(start = 12.dp))
            Text(
                text = stringResource(R.string.history_you_met, encounter.displayName),
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            AddSpotButton(isFriend = encounter.isFriend, onClick = onAddClick)
        }
    }
}

/** Placeholder avatar until profile pictures are drawn on this screen. */
@Composable
private fun DefaultAvatar(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_person),
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
                .clickable(enabled = !isFriend, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(if (isFriend) R.string.history_added else R.string.history_add),
            color = contentColor,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}
