package com.example.spotconnect.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One bar in a [BarChart].
 *
 * The screen's own model: each caller decides what a bar means and how it looks, so the chart can
 * stay a layout that only knows about labels, values and presentation.
 *
 * @property label the text under the bar.
 * @property value how tall the bar is, relative to the tallest bar in the chart.
 * @property color the bar's fill.
 * @property outline an optional border drawn around the bar, using the chart's shape.
 * @property labelWeight an optional weight override for the label; null keeps the chart's label style.
 * @property badge optional text shown above the bar, such as a crown for the leader.
 */
data class BarChartEntry(
    val label: String,
    val value: Int,
    val color: Color,
    val outline: BorderStroke? = null,
    val labelWeight: FontWeight? = null,
    val badge: String? = null,
)

/**
 * Picks a colour from a three-stop ramp: 0f is [low], 0.5f is [mid], and 1f is [high].
 *
 * Callers use this to turn a bar's value or rank into its colour without the chart needing to know
 * what the colour means.
 */
fun barRampColor(
    low: Color,
    mid: Color,
    high: Color,
    fraction: Float,
): Color {
    val position = fraction.coerceIn(0f, 1f)
    return if (position < 0.5f) {
        lerp(low, mid, position * 2f)
    } else {
        lerp(mid, high, (position - 0.5f) * 2f)
    }
}

/**
 * A row of vertical bars, scaled against the tallest value and labelled underneath.
 *
 * This is only the graphics: bars, labels and optional badges. The caller supplies the entries
 * already in draw order, decides any empty state, and must constrain the height through [modifier]
 * (the bars fill it).
 *
 * @param bars the bars to draw, left to right.
 * @param barShape the rounded shape shared by every bar.
 * @param minBarFraction the shortest a bar may be drawn, so a small value stays visible.
 * @param labelStyle the text style under every bar, before [BarChartEntry.labelWeight] is applied.
 * @param labelColor the label colour; [Color.Unspecified] keeps the surrounding content colour.
 * @param badgeSpace the height reserved above every bar for a badge; 0dp draws no badge row.
 * @param description when set, replaces the chart's child semantics with this one sentence.
 */
@Composable
fun BarChart(
    bars: List<BarChartEntry>,
    modifier: Modifier = Modifier,
    barShape: Shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
    minBarFraction: Float = 0f,
    labelStyle: TextStyle = MaterialTheme.typography.labelMedium,
    labelColor: Color = Color.Unspecified,
    badgeSpace: Dp = 0.dp,
    description: String? = null,
) {
    if (bars.isEmpty()) return

    val maxValue = bars.maxOfOrNull { it.value }?.coerceAtLeast(1) ?: 1
    val semanticsModifier =
        if (description == null) {
            Modifier
        } else {
            Modifier.clearAndSetSemantics { this.contentDescription = description }
        }

    Row(
        modifier = modifier.fillMaxWidth().then(semanticsModifier),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        bars.forEach { entry ->
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (badgeSpace > 0.dp) {
                    Text(
                        text = entry.badge.orEmpty(),
                        modifier = Modifier.height(badgeSpace),
                        fontSize = 20.sp,
                    )
                }
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val border = entry.outline
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(
                                    (entry.value.toFloat() / maxValue).coerceIn(minBarFraction, 1f),
                                ).clip(barShape)
                                .background(entry.color)
                                .then(if (border != null) Modifier.border(border, barShape) else Modifier),
                    )
                }
                Text(
                    text = entry.label,
                    modifier = Modifier.padding(top = 4.dp),
                    style = entry.labelWeight?.let { labelStyle.copy(fontWeight = it) } ?: labelStyle,
                    color = labelColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
