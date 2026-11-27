package com.example.spotconnect.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.sin

/** How long the wave takes to grow from flat to its full height. */
private const val WAVE_FADE_MILLIS = 600

/**
 * Draws [text] as individual characters with a sine wave moving through them.
 *
 * The row is one piece of text to a screen reader instead of one character per item. The text
 * always keeps the same per-character layout, even before the wave starts, so turning the wave on
 * never changes its width. When [animate] is false the characters sit flat; the wave fades in and
 * out rather than snapping on. Previews stay static and skip the animation entirely.
 *
 * [phaseOffset] advances the wave by that many characters, so two separately drawn pieces of one
 * sentence — a title split into two colours, say — wave as a single line.
 */
@Composable
internal fun WavyText(
    text: String,
    style: TextStyle,
    color: Color,
    waveHeight: Dp,
    waveSpacing: Float,
    waveDurationMillis: Int,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    centered: Boolean = false,
    phaseOffset: Int = 0,
) {
    if (LocalInspectionMode.current) {
        Text(
            text = text,
            modifier = modifier,
            style = style,
            color = color,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        )
        return
    }

    val wavePhase =
        if (animate) {
            val transition = rememberInfiniteTransition(label = "text-wave")
            transition.animateFloat(
                initialValue = 0f,
                targetValue = (2 * PI).toFloat(),
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = waveDurationMillis, easing = LinearEasing),
                    ),
                label = "text-wave-phase",
            )
        } else {
            null
        }
    val strength = remember { Animatable(if (animate) 1f else 0f) }
    LaunchedEffect(animate) {
        strength.animateTo(
            targetValue = if (animate) 1f else 0f,
            animationSpec = tween(durationMillis = WAVE_FADE_MILLIS),
        )
    }
    val amplitude = with(LocalDensity.current) { waveHeight.toPx() }

    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = text },
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        text.forEachIndexed { index, character ->
            Text(
                text = character.toString(),
                style = style,
                color = color,
                modifier =
                    Modifier.graphicsLayer {
                        val angle = (wavePhase?.value ?: 0f) + (index + phaseOffset) * waveSpacing
                        translationY = sin(angle.toDouble()).toFloat() * amplitude * strength.value
                    },
            )
        }
    }
}
