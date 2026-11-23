package com.example.spotconnect.ui.login

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/*
 * The sign-in page's halftone backdrop.
 *
 * The reference art is two horizontal bands of dots — a faint one at the top and a heavier one at the
 * bottom — with a broad, obvious blank band through the middle. Dots are largest in the bottom
 * corners and grow toward the screen edges, while the page keeps the supplied green colour ramp:
 * bright green in the top-right, medium green in the bottom-left, and almost no tint in between.
 *
 * Everything here is decoration: the page is still legible with the animation stopped, and previews
 * render a still frame. The dots drift down and to the left by one full period of their grid over a
 * slow loop, while two glassy rings rise through the bottom fifth and fade back out.
 */

private const val DOT_COLUMNS = 10
private const val DOT_ROWS = 28
private const val LOOP_MILLIS = 90_000
private const val WAVE_MILLIS = 8_000
private const val WAVE_COUNT = 2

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

private data class AuthBackgroundPalette(
    val page: Color,
    val topRightTint: Color,
    val topRightSoft: Color,
    val bottomLeftSoft: Color,
    val bottomLeftTint: Color,
    val dot: Color,
    val softDot: Color,
    val wave: Color,
    val glass: Color,
    val rim: Color,
)

/*
 * The colour ramp from the reference: 0% is the top-right corner, 100% the bottom-left. The middle
 * stops are only about 3% opaque, which leaves the page almost white where the form sits.
 */
private val lightBackground =
    AuthBackgroundPalette(
        page = Color(0xFFFBFDF3),
        topRightTint = Color(0x80AEE958),
        topRightSoft = Color(0x08AEE958),
        bottomLeftSoft = Color(0x084C9742),
        bottomLeftTint = Color(0x1F74AA56),
        dot = Color(0xFF9FCB83),
        softDot = Color(0xFFB8DCA1),
        wave = Color(0xFF9AC876),
        glass = Color(0xFFB0D28C),
        rim = Color(0xFFF8FFF0),
    )

private val darkBackground =
    AuthBackgroundPalette(
        page = Color(0xFF0F160B),
        topRightTint = Color(0x4D8FB05A),
        topRightSoft = Color(0x0A8FB05A),
        bottomLeftSoft = Color(0x0A3E5A31),
        bottomLeftTint = Color(0x263E5A31),
        dot = Color(0xFF486330),
        softDot = Color(0xFF3A5428),
        wave = Color(0xFF3E5C2C),
        glass = Color(0xFF6F8F56),
        rim = Color(0xFFC7E0AE),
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
 * Paints the reference's colour ramp, its looping bottom waves and the slowly drifting halftone.
 *
 * The animation is read inside the draw scope, so a frame only redraws the canvas instead of
 * recomposing the whole sign-in page.
 */
@Preview(showBackground = true)
@Composable
fun AuthBackground(modifier: Modifier = Modifier) {
    val inspection = LocalInspectionMode.current
    val palette = if (isSystemInDarkTheme()) darkBackground else lightBackground

    val dotProgress: State<Float> =
        if (inspection) {
            remember { mutableFloatStateOf(0f) }
        } else {
            rememberInfiniteTransition(label = "auth-background").animateFloat(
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

    val waveProgress: State<Float> =
        if (inspection) {
            remember { mutableFloatStateOf(0.25f) }
        } else {
            rememberInfiniteTransition(label = "auth-waves").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = WAVE_MILLIS, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                label = "wave-growth",
            )
        }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = palette.page)
        drawRect(
            brush =
                Brush.linearGradient(
                    colorStops =
                        arrayOf(
                            0f to palette.topRightTint,
                            0.30f to palette.topRightSoft,
                            0.70f to palette.bottomLeftSoft,
                            1f to palette.bottomLeftTint,
                        ),
                    start = Offset(size.width, 0f),
                    end = Offset(0f, size.height),
                ),
        )
        drawHalftone(palette, dotProgress.value)
        drawWaves(palette, waveProgress.value)
    }
}

/**
 * Two glass arches inset from the bottom and sides. Each one grows out of the bottom centre, rises
 * through the bottom fifth and fades from clear to bright and back to clear before it resets.
 */
private fun DrawScope.drawWaves(
    palette: AuthBackgroundPalette,
    progress: Float,
) {
    val bandWidth = 8.dp.toPx()
    val minRadius = 14.dp.toPx()
    val bottomMargin = 18.dp.toPx()
    val sideMargin = 18.dp.toPx()
    val centre = Offset(size.width / 2f, size.height - bottomMargin)
    val maxRadiusX =
        (size.width / 2f - sideMargin).coerceAtLeast(minRadius + 1.dp.toPx())
    val maxRadiusY =
        (size.height * 0.20f - bottomMargin - bandWidth * 0.5f)
            .coerceAtLeast(minRadius + 1.dp.toPx())
    val outerRimRadius = bandWidth * 0.5f

    repeat(WAVE_COUNT) { index ->
        // The second wave is half a cycle behind, so there is always one arch growing while the
        // other one is fading out.
        val phase = (progress + index * 0.5f) % 1f
        val visibility = sin(phase * PI).toFloat()
        if (visibility <= 0.01f) return@repeat

        val radiusX = minRadius + (maxRadiusX - minRadius) * phase
        val radiusY = minRadius + (maxRadiusY - minRadius) * phase
        val clearGlass = palette.glass.copy(alpha = 0f)

        // Outer soft glow, clipped to the upper half so the arch never reaches the screen edges.
        drawRimArc(
            color = palette.wave.copy(alpha = 0.14f * visibility),
            radiusX = radiusX,
            radiusY = radiusY,
            centre = centre,
            startAngle = 180f,
            sweepAngle = 180f,
            strokeWidth = bandWidth * 2.4f,
        )

        // The glass body: a translucent band with a moving sheen around the rim.
        drawRimArc(
            color = palette.glass.copy(alpha = 0.24f * visibility),
            radiusX = radiusX,
            radiusY = radiusY,
            centre = centre,
            startAngle = 180f,
            sweepAngle = 180f,
            strokeWidth = bandWidth,
        )
        val glassBrush =
            Brush.sweepGradient(
                colorStops =
                    arrayOf(
                        0f to clearGlass,
                        0.22f to palette.glass.copy(alpha = 0.34f * visibility),
                        0.46f to clearGlass,
                        0.68f to palette.rim.copy(alpha = 0.52f * visibility),
                        0.82f to palette.glass.copy(alpha = 0.40f * visibility),
                        1f to clearGlass,
                    ),
                center = centre,
            )
        drawArc(
            brush = glassBrush,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(centre.x - radiusX, centre.y - radiusY),
            size = Size(radiusX * 2f, radiusY * 2f),
            style = Stroke(width = bandWidth, cap = StrokeCap.Round),
        )

        // Bright inner and outer edges define the thickness of the glass.
        drawRimArc(
            color = palette.rim.copy(alpha = 0.55f * visibility),
            radiusX = radiusX - outerRimRadius,
            radiusY = radiusY - outerRimRadius,
            centre = centre,
            startAngle = 180f,
            sweepAngle = 180f,
            strokeWidth = 1.dp.toPx(),
        )
        drawRimArc(
            color = palette.rim.copy(alpha = 0.85f * visibility),
            radiusX = radiusX + outerRimRadius,
            radiusY = radiusY + outerRimRadius,
            centre = centre,
            startAngle = 180f,
            sweepAngle = 180f,
            strokeWidth = 1.1.dp.toPx(),
        )

        // Rim-light shine on the upper-left and a softer catch on the upper-right.
        drawRimArc(
            color = palette.rim.copy(alpha = 0.95f * visibility),
            radiusX = radiusX + outerRimRadius,
            radiusY = radiusY + outerRimRadius,
            centre = centre,
            startAngle = 196f,
            sweepAngle = 72f,
            strokeWidth = 1.8.dp.toPx(),
        )
        drawRimArc(
            color = palette.rim.copy(alpha = 0.50f * visibility),
            radiusX = radiusX + outerRimRadius,
            radiusY = radiusY + outerRimRadius,
            centre = centre,
            startAngle = 288f,
            sweepAngle = 42f,
            strokeWidth = 1.dp.toPx(),
        )
    }
}

private fun DrawScope.drawRimArc(
    color: Color,
    radiusX: Float,
    radiusY: Float,
    centre: Offset,
    startAngle: Float,
    sweepAngle: Float,
    strokeWidth: Float,
) {
    drawArc(
        color = color,
        startAngle = startAngle,
        sweepAngle = sweepAngle,
        useCenter = false,
        topLeft = Offset(centre.x - radiusX, centre.y - radiusY),
        size = Size(radiusX * 2f, radiusY * 2f),
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawHalftone(
    palette: AuthBackgroundPalette,
    progress: Float,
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

        val alpha = (0.22f + 0.43f * depth) * band
        val color = if (dot.soft) palette.softDot else palette.dot
        drawCircle(color = color.copy(alpha = alpha), radius = radius, center = Offset(x, y))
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
