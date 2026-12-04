package com.example.spotconnect.ui.home

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.layout.LocalTopBarInset
import com.example.spotconnect.location.SpotLocation
import com.example.spotconnect.ui.components.BarChart
import com.example.spotconnect.ui.components.BarChartEntry
import com.example.spotconnect.ui.components.HalftoneBackground
import com.example.spotconnect.ui.components.barRampColor
import com.example.spotconnect.ui.steps.StepCountStatus
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.theme.activityBarHigh
import com.example.spotconnect.ui.theme.activityBarLow
import com.example.spotconnect.ui.theme.activityBarMid
import java.text.DateFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Home screen (issue #9), based on the Home mock-up in the Milestone 2b design document.
// HomeRoute supplies the step count and database summary, including the spots for the map, whose
// pins and tiles never come from the cloud. Sample data is used only by previews.

/** Draws Home from supplied state and actions, without creating a ViewModel or sensor. */
@Composable
fun HomeScreen(
    summary: HomeSummary,
    stepCount: StepCountStatus,
    onStepCountActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    alertCard: @Composable () -> Unit = {},
    // The phone's own fix, so the map opens where the user is; HomeRoute supplies it.
    userLocation: SpotLocation? = null,
    // True when location is off, so the map card says so instead of drawing an empty map.
    locationBlocked: Boolean = false,
    // Only a test turns this off, so rendering Home never calls the shared tile server.
    downloadMapTiles: Boolean = true,
) {
    val topBarInset = LocalTopBarInset.current
    Box(modifier = modifier.fillMaxSize()) {
        HalftoneBackground(modifier = Modifier.fillMaxSize(), alpha = 0.35f)
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, top = 16.dp + topBarInset, end = 24.dp, bottom = 16.dp),
        ) {
            HomeGreeting(displayName = summary.displayName)
            alertCard()
            Spacer(modifier = Modifier.height(32.dp))
            Spacer(modifier = Modifier.height(32.dp))
            StepsSection(
                stepCount = stepCount,
                stepGoal = summary.stepGoal,
                onActionClick = onStepCountActionClick,
            )
            Spacer(modifier = Modifier.height(16.dp))
            StepChart(
                steps = weeklyStepsWithToday(summary.weeklySteps, stepCount),
                modifier = Modifier.fillMaxWidth().height(180.dp),
            )
            Spacer(modifier = Modifier.height(32.dp))
            SpotsCrossedText(count = summary.spotsCrossedRecently)
            Spacer(modifier = Modifier.height(16.dp))
            // Pins come from this phone's own table of where the user met somebody, never from the
            // cloud, which is what keeps the location promise on the profile page true.
            SpotsMap(
                spots = summary.metSpots,
                userLocation = userLocation,
                locationBlocked = locationBlocked,
                modifier = Modifier.fillMaxWidth().height(240.dp),
                downloadTiles = downloadMapTiles,
            )
            // The OpenStreetMap licence requires this next to the map. It is a line of text below
            // the card rather than an overlay, so the map's own edge can never clip it.
            Text(
                text = stringResource(R.string.home_map_attribution),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.home_map_local_note),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            // Says plainly that the map never sends a position anywhere.
            Text(
                text = stringResource(R.string.privacy_location_not_uploaded),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun HomeGreeting(
    displayName: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text =
                if (displayName != null) {
                    stringResource(R.string.home_welcome_back_name, displayName)
                } else {
                    stringResource(R.string.home_welcome_back)
                },
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.home_ready_to_meet),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun StepsSection(
    stepCount: StepCountStatus,
    stepGoal: Int,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.home_steps_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        when (stepCount) {
            is StepCountStatus.Counting -> {
                StepCountWithGoal(steps = stepCount.steps, stepGoal = stepGoal)
                stepCount.countedSince?.let { CountedSinceNote(since = it) }
            }

            StepCountStatus.WaitingForSteps ->
                StepCountMessage(message = stringResource(R.string.home_steps_waiting))

            StepCountStatus.PermissionNeeded ->
                StepCountMessage(
                    message = stringResource(R.string.home_steps_permission_needed),
                    actionLabel = stringResource(R.string.home_steps_allow),
                    onActionClick = onActionClick,
                )

            StepCountStatus.PermissionDenied ->
                StepCountMessage(
                    message = stringResource(R.string.home_steps_permission_denied),
                    actionLabel = stringResource(R.string.home_steps_open_settings),
                    onActionClick = onActionClick,
                )

            StepCountStatus.SensorUnavailable ->
                StepCountMessage(message = stringResource(R.string.home_steps_sensor_unavailable))

            StepCountStatus.NotSignedIn ->
                StepCountMessage(message = stringResource(R.string.home_steps_sign_in))
        }
    }
}

// Says the count only started today at [since], so a low number isn't mistaken for the whole day.
@Composable
private fun CountedSinceNote(
    since: Long,
    modifier: Modifier = Modifier,
) {
    val time = remember(since) { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(since)) }
    Text(
        text = stringResource(R.string.home_steps_counted_since, time),
        modifier = modifier.padding(top = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// Shown instead of the step count when the steps can't be counted, with a way to fix it if
// there is one.
@Composable
private fun StepCountMessage(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: () -> Unit = {},
) {
    Column(modifier = modifier.padding(top = 8.dp)) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null) {
            Button(
                onClick = onActionClick,
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Text(text = actionLabel)
            }
        }
    }
}

@Composable
private fun StepCountWithGoal(
    steps: Int,
    stepGoal: Int,
    modifier: Modifier = Modifier,
) {
    val numberFormat = NumberFormat.getIntegerInstance()
    val remaining = (stepGoal - steps).coerceAtLeast(0)

    Column(modifier = modifier) {
        Row {
            Text(
                text = numberFormat.format(steps),
                modifier = Modifier.alignByBaseline(),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = pluralStringResource(R.plurals.home_steps_unit, steps),
                modifier = Modifier.alignByBaseline().padding(start = 8.dp),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text =
                if (remaining > 0) {
                    stringResource(
                        R.string.home_step_goal_remaining,
                        formatStepGoal(stepGoal, numberFormat),
                        numberFormat.format(remaining),
                    )
                } else {
                    stringResource(R.string.home_step_goal_reached)
                },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// Shows round goals the way the mock-up does ("10k"), and anything else as a full number.
private fun formatStepGoal(
    stepGoal: Int,
    numberFormat: NumberFormat,
): String =
    if (stepGoal >= 1000 && stepGoal % 1000 == 0) {
        "${stepGoal / 1000}k"
    } else {
        numberFormat.format(stepGoal)
    }

// Today's bar uses the live step counter, since today's row may not be saved yet.
private fun weeklyStepsWithToday(
    weeklySteps: List<Int>,
    stepCount: StepCountStatus,
): List<Int> =
    if (stepCount is StepCountStatus.Counting && weeklySteps.isNotEmpty()) {
        weeklySteps.dropLast(1) + stepCount.steps
    } else {
        weeklySteps
    }

// Bar chart of the last days' steps, oldest on the left and today on the right.
@Composable
private fun StepChart(
    steps: List<Int>,
    modifier: Modifier = Modifier,
) {
    if (steps.isEmpty() || steps.all { it == 0 }) {
        Box(
            modifier =
                modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.home_step_chart_empty),
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val dayLabels =
        remember(steps.size) {
            val format = SimpleDateFormat("EEE", Locale.getDefault())
            val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -(steps.size - 1)) }
            List(steps.size) { format.format(day.time).also { day.add(Calendar.DAY_OF_YEAR, 1) } }
        }
    val maxSteps = steps.max()

    BarChart(
        bars =
            steps.mapIndexed { index, daySteps ->
                BarChartEntry(
                    label = dayLabels[index],
                    value = daySteps,
                    // Higher days are brighter lime; lower days are darker olive.
                    color = barRampColor(activityBarLow, activityBarMid, activityBarHigh, daySteps.toFloat() / maxSteps),
                )
            },
        modifier = modifier,
        barShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
        labelStyle = MaterialTheme.typography.labelMedium,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SpotsCrossedText(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val text = pluralStringResource(R.plurals.home_spots_crossed, count, count)
    val countText = count.toString()
    val highlightColor = MaterialTheme.colorScheme.primary
    val styledText =
        buildAnnotatedString {
            append(text)
            val start = text.indexOf(countText)
            if (start >= 0) {
                addStyle(SpanStyle(color = highlightColor), start, start + countText.length)
            }
        }

    Text(
        text = styledText,
        modifier = modifier.fillMaxWidth(),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeScreenPreview() {
    SpotConnectTheme {
        Surface {
            HomeScreen(
                summary = dummyHomeSummary,
                stepCount = StepCountStatus.Counting(steps = 8150),
                onStepCountActionClick = {},
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPermissionNeededPreview() {
    SpotConnectTheme {
        Surface {
            HomeScreen(
                summary = dummyHomeSummary,
                stepCount = StepCountStatus.PermissionNeeded,
                onStepCountActionClick = {},
            )
        }
    }
}
