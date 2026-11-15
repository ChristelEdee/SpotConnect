package com.example.spotconnect.ui.history

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.ui.theme.SpotConnectTheme

// History screen (issue #14), based on the History mock-up in the Milestone 2b design
// document. The list comes from the Room cache, which the sync fills from Firestore, so it is
// available offline and updates itself when new encounters arrive.
// The top bar (profile, notifications, settings) and the bottom navigation bar are part
// of the shared layout, so they are not drawn here.

@Composable
fun HistoryScreen(
    modifier: Modifier = Modifier,
    onAddClick: (HistoryEncounter) -> Unit = {},
) {
    HistoryContent(
        encounters = rememberHistoryState(),
        modifier = modifier,
        onAddClick = onAddClick,
    )
}

/** The list on its own, so it can be previewed with fixed data. */
@Composable
private fun HistoryContent(
    encounters: List<HistoryEncounter>,
    modifier: Modifier = Modifier,
    onAddClick: (HistoryEncounter) -> Unit = {},
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val encountersByDate =
        encounters
            .filter { it.displayName.contains(searchQuery.trim(), ignoreCase = true) }
            .groupBy { it.dateLabel }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        HistorySearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
        )

        if (encountersByDate.isEmpty()) {
            Text(
                text = stringResource(R.string.history_empty),
                modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                encountersByDate.forEach { (date, encountersOnDate) ->
                    item(key = date) {
                        HistoryDateHeader(date = date)
                    }
                    items(items = encountersOnDate, key = { it.id }) { encounter ->
                        EncounterCard(
                            encounter = encounter,
                            onAddClick = { onAddClick(encounter) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.history_search_placeholder)) },
        trailingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
            )
        },
        singleLine = true,
        shape = CircleShape,
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
    )
}

@Composable
private fun HistoryDateHeader(
    date: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = date,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 4.dp)
                .semantics { heading() },
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** One pill-shaped card: avatar, "You met <name>!" and the Add / Added button. */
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

// Placeholder avatar until profile pictures are available.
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

@Composable
private fun AddSpotButton(
    isFriend: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // "Added" uses a muted green so the "Add?" action stands out, like in the mock-up.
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

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HistoryScreenPreview() {
    SpotConnectTheme {
        Surface {
            HistoryContent(encounters = dummyHistoryEncounters)
        }
    }
}
