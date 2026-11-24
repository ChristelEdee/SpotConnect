package com.example.spotconnect.ui.login

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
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
import com.example.spotconnect.ui.components.HalftoneBackground
import kotlin.math.PI
import kotlin.math.sin

/*
 * The sign-in page's backdrop.
 *
 * This file owns only what is specific to Log In and Sign Up: the supplied green colour ramp —
 * bright green in the top-right, medium green in the bottom-left, almost no tint in between — and
 * the two glassy rings that rise through the bottom fifth and fade back out.
 *
 * The scrolling halftone those layers sit on is not auth-only: it lives in HalftoneBackground under
 * ui/components, because the rest of the app uses the same pattern at a lower strength. It is drawn
 * here at full strength between the ramp and the waves.
 *
 * Everything is decoration: the page is still legible with the animation stopped, and previews render
 * a still frame.
 */

private const val WAVE_MILLIS = 8_000
private const val WAVE_COUNT = 2

private data class AuthBackgroundPalette(
    val page: Color,
    val topRightTint: Color,
    val topRightSoft: Color,
    val bottomLeftSoft: Color,
    val bottomLeftTint: Color,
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
        wave = Color(0xFF3E5C2C),
        glass = Color(0xFF6F8F56),
        rim = Color(0xFFC7E0AE),
    )

/**
 * Paints the reference's colour ramp, its looping bottom waves and the shared halftone between them.
 *
 * The wave animation is read inside the draw scope, so a frame only redraws the canvas instead of
 * recomposing the whole sign-in page.
 */
@Preview(showBackground = true)
@Composable
fun AuthBackground(modifier: Modifier = Modifier) {
    val inspection = LocalInspectionMode.current
    val palette = if (isSystemInDarkTheme()) darkBackground else lightBackground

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

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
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
        }

        HalftoneBackground(modifier = Modifier.fillMaxSize())

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawWaves(palette, waveProgress.value)
        }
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
