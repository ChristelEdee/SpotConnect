package com.example.spotconnect.ui.social

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.data.local.FriendUpdateKind
import com.example.spotconnect.ui.components.DefaultAvatar

/** Shows a friend's real daily progress snapshot; Cheer is hidden until it has a backend. */
@Composable
fun FriendUpdateCard(
    update: FriendUpdate,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 72.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DefaultAvatar()
            Text(
                text = updateText(update),
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The sentence for [update], with its number picked out in the theme's green as on Home. */
@Composable
private fun updateText(update: FriendUpdate): AnnotatedString {
    val (text, number) =
        when (update.kind) {
            FriendUpdateKind.WALKED_STEPS -> {
                val steps = formatSteps(update.amount)
                stringResource(R.string.social_update_walked, update.displayName, steps) to steps
            }

            FriendUpdateKind.REACHED_STEP_GOAL -> {
                val goal = formatSteps(update.amount)
                stringResource(R.string.social_update_goal, update.displayName, goal) to goal
            }

            FriendUpdateKind.MET_SPOTS ->
                pluralStringResource(R.plurals.social_update_met, update.amount, update.displayName, update.amount) to
                    update.amount.toString()
        }
    return highlighted(text, number, MaterialTheme.colorScheme.primary)
}

/**
 * [text] with the last occurrence of [part] coloured; the last, because the number always follows
 * the name and a name may contain digits.
 */
internal fun highlighted(
    text: String,
    part: String,
    color: Color,
): AnnotatedString =
    buildAnnotatedString {
        append(text)
        val start = text.lastIndexOf(part)
        if (start >= 0) addStyle(SpanStyle(color = color), start, start + part.length)
    }
