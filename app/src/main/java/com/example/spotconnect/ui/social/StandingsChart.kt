package com.example.spotconnect.ui.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.ui.components.BarChart
import com.example.spotconnect.ui.components.BarChartEntry
import com.example.spotconnect.ui.components.barRampColor
import com.example.spotconnect.ui.theme.standingsBarHigh
import com.example.spotconnect.ui.theme.standingsBarLow
import com.example.spotconnect.ui.theme.standingsBarMid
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
    val description =
        top
            .mapIndexed { index, standing ->
                stringResource(R.string.social_standing_description, index + 1, standingName(standing), formatSteps(standing.steps))
            }.joinToString("; ")
    val colors = MaterialTheme.colorScheme
    val bars =
        top.asReversed().mapIndexed { index, standing ->
            val isLeader = index == top.lastIndex
            // Lower places are green; the leader turns golden yellow.
            val rank = if (top.size > 1) index.toFloat() / top.lastIndex else 1f
            BarChartEntry(
                label = standingName(standing),
                value = standing.steps,
                color = barRampColor(standingsBarLow, standingsBarMid, standingsBarHigh, rank),
                outline = if (standing.isSelf) BorderStroke(3.dp, colors.onSurface) else null,
                labelWeight = if (standing.isSelf) FontWeight.Bold else FontWeight.Normal,
                badge = if (isLeader) "👑" else null,
            )
        }

    BarChart(
        bars = bars,
        modifier = modifier.fillMaxWidth().height(200.dp),
        barShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
        minBarFraction = 0.04f,
        labelStyle = MaterialTheme.typography.labelSmall,
        badgeSpace = 28.dp,
        description = description,
    )
}

/** The name to show for [standing]: "You" for the signed-in user. */
@Composable
internal fun standingName(standing: SocialStanding): String =
    if (standing.isSelf) stringResource(R.string.social_you) else standing.displayName

/** Writes a step count with the phone's thousands separator, as the Home screen does. */
internal fun formatSteps(steps: Int): String = NumberFormat.getIntegerInstance().format(steps)
