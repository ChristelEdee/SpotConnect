package com.example.spotconnect.ui.components

import android.content.res.Configuration
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.spotconnect.ui.theme.SpotConnectTheme
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/*
 * The app's halftone backdrop.
 *
 * The reference art is two horizontal bands of dots — a faint one at the top and a heavier one at the
 * bottom — with a broad, obvious blank band through the middle. Dots are largest in the bottom
 * corners and grow toward the screen edges. The dots drift down and to the left by one full period
 * of their grid over a slow loop.
 *
 * This is the pattern the sign-in pages use behind their green ramp and glass waves, exposed on its
 * own so any screen can share it. It paints only the dots, never a page colour, so the screen keeps
 * its own background and the caller decides how strong the pattern is with [alpha].
 *
 * Everything here is decoration: the page is still legible with the animation stopped, and previews
 * render a still frame.
 */

private const val DOT_COLUMNS = 10
private const val DOT_ROWS = 28
private const val LOOP_MILLIS = 90_000

/** How far the horizontal bands lean clockwise across the screen, in fractions of its height. */
private const val BAND_TILT = 0.25f

/** One dot on the fixed grid: where it sits inside its cell and how much its size varies. */
private data class DotSpec(
    val column: Int,
    val row: Int,
    val jitterX: Float,
    val jitterY: Float,
    val scale: Float,
    val soft: Boolean,
)

private data class HalftonePalette(
    val dot: Color,
    val softDot: Color,
)

private val lightDots =
    HalftonePalette(
        dot = Color(0xFF9FCB83),
        softDot = Color(0xFFB8DCA1),
    )

private val darkDots =
    HalftonePalette(
        dot = Color(0xFF486330),
        softDot = Color(0xFF3A5428),
    )

// A fixed seed keeps the dots in the same place between launches and previews.
private val dotSpecs: List<DotSpec> =
    buildList {
        val random = Random(73)
        repeat(DOT_COLUMNS) { column ->
            repeat(DOT_ROWS) { row ->
                add(
                    DotSpec(
                        column = column,
                        row = row,
                        jitterX = random.nextFloat() * 0.24f - 0.12f,
                        jitterY = random.nextFloat() * 0.24f - 0.12f,
                        scale = 0.88f + random.nextFloat() * 0.24f,
                        soft = random.nextFloat() < 0.30f,
                    ),
                )
            }
        }
    }

/**
 * Paints the slowly drifting halftone the app uses as its backdrop.
 *
 * @param alpha how strong the pattern is: 1 is the sign-in page's look, 0.5 is the subtle version
 *   behind the tabs, and 0 hides it. It multiplies each dot's own opacity, so the pattern keeps its
 *   shading and only its overall weight changes.
 */
@Composable
fun HalftoneBackground(
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
) {
    val inspection = LocalInspectionMode.current
    val palette = if (isSystemInDarkTheme()) darkDots else lightDots
    val strength = alpha.coerceIn(0f, 1f)

    // The animation is read inside the draw scope, so a frame only redraws the canvas instead of
    // recomposing the whole screen.
    val dotProgress: State<Float> =
        if (inspection) {
            remember { mutableFloatStateOf(0f) }
        } else {
            rememberInfiniteTransition(label = "halftone-background").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = LOOP_MILLIS, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                label = "halftone-scroll",
            )
        }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (strength <= 0f) return@Canvas
        drawHalftone(palette, dotProgress.value, strength)
    }
}

private fun DrawScope.drawHalftone(
    palette: HalftonePalette,
    progress: Float,
    alpha: Float,
) {
    val margin = 48.dp.toPx()
    val periodX = size.width + margin * 2f
    val periodY = size.height + margin * 2f
    val cellWidth = periodX / DOT_COLUMNS
    val cellHeight = periodY / DOT_ROWS
    val offsetX = -progress * periodX
    val offsetY = progress * periodY
    val maxRadius = 12.5.dp.toPx()

    dotSpecs.forEach { dot ->
        // The offset rows make a honeycomb instead of a square grid; the small jitter keeps the
        // pattern from looking machined without turning it back into scattered dots.
        val stagger = if (dot.row % 2 == 0) 0f else 0.5f
        val x =
            wrap(
                -margin + (dot.column + 0.5f + stagger + dot.jitterX) * cellWidth + offsetX,
                -margin,
                size.width + margin,
            )
        val y =
            wrap(
                -margin + (dot.row + 0.5f + dot.jitterY) * cellHeight + offsetY,
                -margin,
                size.height + margin,
            )

        val horizontal = (x / size.width).coerceIn(0f, 1f)
        val vertical = (y / size.height).coerceIn(0f, 1f)

        // The reference's shader mask has two visible bands and a long black band between them, so
        // the middle of the page stays empty across its whole width rather than having a hole in
        // the centre. The bands are stacked vertically and then tilted clockwise, which puts their
        // right-hand ends slightly lower than their left-hand ends.
        val bandAxis = (vertical - BAND_TILT * (horizontal - 0.5f)).coerceIn(0f, 1f)
        val topBand = 1f - smoothstep(0.08f, 0.20f, bandAxis)
        val bottomBand = smoothstep(0.80f, 0.94f, bandAxis)
        val band = max(topBand, bottomBand)
        if (band < 0.01f) return@forEach

        // Dots grow toward the bottom and toward the left and right screen edges, which makes the
        // four corners the largest circles on the page.
        val depth = smoothstep(0.55f, 0.95f, bandAxis)
        val edge = abs(horizontal - 0.5f) * 2f
        val corner = smoothstep(0.72f, 1f, edge)
        val topCorner = corner * (1f - smoothstep(0.06f, 0.22f, vertical))
        val sizeFactor =
            (0.42f + 0.58f * depth) * (0.92f + 0.16f * edge) * (1f + 0.60f * topCorner)
        val radius = maxRadius * sizeFactor * band * dot.scale
        if (radius < 0.6.dp.toPx()) return@forEach

        val dotAlpha = (0.22f + 0.43f * depth) * band * alpha
        val color = if (dot.soft) palette.softDot else palette.dot
        drawCircle(color = color.copy(alpha = dotAlpha), radius = radius, center = Offset(x, y))
    }
}

/** A smooth 0-to-1 fade between [edge0] and [edge1]. */
private fun smoothstep(
    edge0: Float,
    edge1: Float,
    value: Float,
): Float {
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Wraps [value] into [start] until [end], keeping the drift seamless when it loops. */
private fun wrap(
    value: Float,
    start: Float,
    end: Float,
): Float {
    val period = end - start
    if (period <= 0f) return start
    val wrapped = (value - start) % period
    return start + if (wrapped < 0f) wrapped + period else wrapped
}

@Preview(showBackground = true, heightDp = 900)
@Preview(showBackground = true, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HalftoneBackgroundPreview() {
    SpotConnectTheme {
        Surface {
            HalftoneBackground(modifier = Modifier.fillMaxSize(), alpha = 0.5f)
        }
    }
}
