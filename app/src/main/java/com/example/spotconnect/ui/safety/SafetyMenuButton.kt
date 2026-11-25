package com.example.spotconnect.ui.safety

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.example.spotconnect.R

/**
 * The "⋮" button that opens Block and Report for one person, used on the History cards.
 *
 * Whether the small menu is open is the only state kept here: it means nothing outside this button
 * and resets when the card scrolls away. The dialogs it leads to are driven by the ViewModel.
 *
 * @param name who the menu is about, so a screen reader says "More options for Alex".
 */
@Composable
fun SafetyMenuButton(
    name: String,
    onBlock: () -> Unit,
    onReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.safety_more_options, name),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.safety_block)) },
                onClick = {
                    expanded = false
                    onBlock()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.safety_report)) },
                onClick = {
                    expanded = false
                    onReport()
                },
            )
        }
    }
}
