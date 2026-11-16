package com.example.spotconnect.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.spotconnect.R
import java.text.NumberFormat

/** The mock-up shows seven bars; more would be too thin to read on a phone. */
private const val MAX_BARS = 7

/**
 * The bar chart of the standings: one bar per person, tallest on the right with a crown, as in the
 * Social mock-up.
 *
 * The bars are decorative to a screen reader, which hears the ranking as one sentence instead. The
 * user's own bar is outlined and labelled "You".
 *
 * @param standings everyone in the standings, most steps first; only the top [MAX_BARS] are drawn.
 */
@Composable
fun StandingsChart(
    standings: List<SocialStanding>,
    modifier: Modifier = Modifier,
) {
    val top = standings.take(MAX_BARS)
    val mostSteps = top.maxOfOrNull { it.steps }?.coerceAtLeast(1) ?: 1
    val description =
        top
            .mapIndexed { index, standing ->
                stringResource(R.string.social_standing_description, index + 1, standingName(standing), formatSteps(standing.steps))
            }.joinToString("; ")

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(200.dp)
                .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Lowest on the left, leader on the right, like the mock-up.
        top.asReversed().forEachIndexed { index, standing ->
            val isLeader = index == top.lastIndex
            StandingBar(
                label = standingName(standing),
                fraction = standing.steps.toFloat() / mostSteps,
                // Shorter bars are lighter, so the eye lands on the leader.
                rank = if (top.size > 1) index.toFloat() / top.lastIndex else 1f,
                isLeader = isLeader,
                isSelf = standing.isSelf,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StandingBar(
    label: String,
    fraction: Float,
    rank: Float,
    isLeader: Boolean,
    isSelf: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
    // The user's own bar keeps its rank colour and gets an outline, so it stands out in any theme.
    val selfOutline = if (isSelf) Modifier.border(3.dp, colors.onSurface, shape) else Modifier

    Column(modifier = modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        // The crown's space is kept for every bar so the bars all start from the same baseline.
        Text(text = if (isLeader) "👑" else "", fontSize = 20.sp, modifier = Modifier.height(28.dp))
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fraction.coerceIn(0.04f, 1f))
                        .clip(shape)
                        .background(lerp(colors.primaryContainer, colors.primary, rank))
                        .then(selfOutline),
            )
        }
        Text(
            text = label,
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelf) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The name to show for [standing]: "You" for the signed-in user. */
@Composable
internal fun standingName(standing: SocialStanding): String =
    if (standing.isSelf) stringResource(R.string.social_you) else standing.displayName

/** Writes a step count with the phone's thousands separator, as the Home screen does. */
internal fun formatSteps(steps: Int): String = NumberFormat.getIntegerInstance().format(steps)
