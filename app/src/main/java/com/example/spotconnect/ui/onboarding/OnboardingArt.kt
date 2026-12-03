package com.example.spotconnect.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.spotconnect.R
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * The four welcome illustrations, built from the supplied artwork.
 *
 * Page 1 places the two Spots inside the orbit rings the mock-up draws around them: each set of
 * rings reaches the middle of the art, so the outermost rings meet there. Pages 2 and 4 show the
 * Bluetooth and trophy artwork as it is; page 3 draws the two reaction emoji instead.
 */

/** Page 1: the blue and green Spots, their orbit rings meeting at the centre. */
@Composable
internal fun MeetIllustration(modifier: Modifier = Modifier) {
    val palette = onboardingPalette()
    val greenSpot = ImageBitmap.imageResource(R.drawable.onboarding_spot_green)
    val blueSpot = ImageBitmap.imageResource(R.drawable.onboarding_spot_blue)

    Canvas(modifier = modifier) {
        val ringRadius = size.minDimension * 0.285f
        // Each centre sits on an opposite diagonal. Pulling them slightly closer than the distance
        // at which the outer rings would only touch makes the two sets of waves cross in the middle.
        val reach = ringRadius * 0.85f / sqrt(2f)
        val greenCenter = center + Offset(reach, reach)
        val blueCenter = center - Offset(reach, reach)

        drawSpotRings(center = greenCenter, ringRadius = ringRadius, color = palette.green)
        drawSpotRings(center = blueCenter, ringRadius = ringRadius, color = palette.blue)

        // The bodies sit on top of every ring, so neither Spot is hidden by the other's orbit.
        drawSpotBody(center = greenCenter, ringRadius = ringRadius, image = greenSpot)
        drawSpotBody(center = blueCenter, ringRadius = ringRadius, image = blueSpot)
    }
}

/** The three concentric rings of one Spot's orbit, fading from solid at the body outwards. */
private fun DrawScope.drawSpotRings(
    center: Offset,
    ringRadius: Float,
    color: Color,
) {
    val rings = listOf(0.66f to 1f, 0.83f to 0.72f, 1f to 0.55f)
    rings.forEach { (scale, alpha) ->
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = ringRadius * scale,
            center = center,
            style = Stroke(width = ringRadius * 0.032f),
        )
    }
}

/** One Spot body, scaled so it sits just inside the innermost ring. */
private fun DrawScope.drawSpotBody(
    center: Offset,
    ringRadius: Float,
    image: ImageBitmap,
) {
    val bodyRadius = ringRadius * 0.45f

    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset =
            IntOffset(
                x = (center.x - bodyRadius).roundToInt(),
                y = (center.y - bodyRadius).roundToInt(),
            ),
        dstSize = IntSize((bodyRadius * 2f).roundToInt(), (bodyRadius * 2f).roundToInt()),
        filterQuality = FilterQuality.High,
    )
}

/** Page 2: the two phones joining hands, with the Bluetooth rune above them. */
@Composable
internal fun BluetoothIllustration(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.onboarding_connect),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}

/** How much of the illustration's width each emoji takes, leaving room for the gap between them. */
private const val EMOJI_SHARE = 0.42f

/**
 * Page 3: the clap and puzzle emoji, the same two the friend updates use.
 *
 * They are drawn by the system emoji font rather than shipped as artwork, so they match what the
 * user sees on the Social screen and stay sharp at every size.
 */
@Composable
internal fun CheerIllustration(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        // Emoji are text, so they are sized from the width in dp. toSp keeps them the same
        // physical size whatever the user's font scale is, as the artwork on the other pages does.
        val emojiSize = with(LocalDensity.current) { (maxWidth * EMOJI_SHARE).toSp() }
        // The emoji are far larger than body text, so the line height has to grow with them or the
        // row would measure at the theme's 24sp line and the glyphs would spill outside it.
        val emojiStyle = LocalTextStyle.current.copy(fontSize = emojiSize, lineHeight = emojiSize * 1.2f)

        Row(
            modifier = Modifier.clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(maxWidth * 0.04f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "👏", style = emojiStyle)
            Text(text = "🧩", style = emojiStyle)
        }
    }
}

/** Page 4: the trophy from the mock-up. */
@Composable
internal fun TrophyIllustration(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.onboarding_trophy),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}
