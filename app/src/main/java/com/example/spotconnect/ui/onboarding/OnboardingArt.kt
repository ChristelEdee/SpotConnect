package com.example.spotconnect.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.spotconnect.R
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * The four welcome illustrations, built from the supplied artwork.
 *
 * Page 1 places the two Spots inside the orbit rings the mock-up draws around them: each set of
 * rings reaches the middle of the art, so the outermost rings meet there. Pages 2, 3 and 4 show the
 * Bluetooth, cheering and trophy artwork as it is.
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

/** Page 3: the clapping hands and puzzle piece, for cheering a friend on. */
@Composable
internal fun CheerIllustration(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.onboarding_cheer),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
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
