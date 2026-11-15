package com.example.spotconnect.ui.home

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.example.spotconnect.ui.steps.StepCountStatus
import com.example.spotconnect.ui.steps.rememberStepCountState
import com.example.spotconnect.ui.theme.SpotConnectTheme
import java.text.NumberFormat

// Home screen (issue #9), based on the Home mock-up in the Milestone 2b design document.
// Today's steps come from the phone's step counter (task 7). The step chart and the map are
// grey placeholders for now, and the other numbers come from dummy data (HomeSummary).
// The top bar (profile, notifications, settings) and the bottom navigation bar are part
// of the shared layout, so they are not drawn here.

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    summary: HomeSummary = rememberHomeSummary(),
) {
    val stepCount = rememberStepCountState()

    HomeContent(
        summary = summary,
        stepCount = stepCount.status,
        onStepCountActionClick = stepCount.onActionClick,
        modifier = modifier,
    )
}

/** The Home screen layout on its own, without the step counter, so it can be previewed. */
@Composable
fun HomeContent(
    summary: HomeSummary,
    stepCount: StepCountStatus,
    onStepCountActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        HomeGreeting()
        Spacer(modifier = Modifier.height(32.dp))
        StepsSection(
            stepCount = stepCount,
            stepGoal = summary.stepGoal,
            onActionClick = onStepCountActionClick,
        )
        Spacer(modifier = Modifier.height(16.dp))
        PlaceholderBox(
            label = stringResource(R.string.home_step_chart_placeholder),
            modifier = Modifier.fillMaxWidth().height(180.dp),
        )
        Spacer(modifier = Modifier.height(32.dp))
        SpotsCrossedText(count = summary.spotsCrossedRecently)
        Spacer(modifier = Modifier.height(16.dp))
        PlaceholderBox(
            label = stringResource(R.string.home_map_placeholder),
            modifier = Modifier.fillMaxWidth().height(240.dp),
            showBorder = true,
        )
    }
}

@Composable
private fun HomeGreeting(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.home_welcome_back),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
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
            is StepCountStatus.Counting -> StepCountWithGoal(steps = stepCount.steps, stepGoal = stepGoal)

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

// Grey stand-in for content that isn't built yet (the step chart and the map).
@Composable
private fun PlaceholderBox(
    label: String,
    modifier: Modifier = Modifier,
    showBorder: Boolean = false,
) {
    val shape = RoundedCornerShape(16.dp)
    val borderModifier =
        if (showBorder) {
            Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape)
        } else {
            Modifier
        }

    Box(
        modifier =
            modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .then(borderModifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeScreenPreview() {
    SpotConnectTheme {
        Surface {
            HomeContent(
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
            HomeContent(
                summary = dummyHomeSummary,
                stepCount = StepCountStatus.PermissionNeeded,
                onStepCountActionClick = {},
            )
        }
    }
}
