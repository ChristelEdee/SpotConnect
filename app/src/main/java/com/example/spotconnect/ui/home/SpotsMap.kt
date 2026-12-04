package com.example.spotconnect.ui.home

import android.content.Context
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import com.example.spotconnect.R
import com.example.spotconnect.data.local.MetSpot
import com.example.spotconnect.location.MapTiles
import com.example.spotconnect.location.SpotLocation
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.text.DateFormat
import java.util.Date

/**
 * The Home map, drawn from OpenStreetMap tiles with osmdroid.
 *
 * Every pin comes from [spots], which is this phone's own table of where the user met somebody; no
 * pin is fetched from anywhere. The user's own fix from [userLocation] is drawn last, as a dot at
 * the centre, so it sits on top of the pins rather than under one. The map opens centred on that
 * fix, so a fresh install sees the user's street rather than a world view; with no fix it falls back
 * to the newest spot, and to a world view only when there is neither.
 *
 * The map is not a control: it cannot be dragged, pinched or zoomed, so it always stays on the user,
 * and a drag over the card is left to the page so Home still scrolls. Its fix is polled elsewhere
 * (`rememberPolledLocation` in `HomeRoute`), only while Home is on screen.
 *
 * When [locationBlocked] is true — a refused location grant, or location switched off in Settings —
 * the card says so instead of drawing a map that can never show the user: an empty map looks like a
 * broken map, and the message names the one thing that fixes it.
 *
 * The tile policy work lives in [MapTiles]: it sets the app's User-Agent and the on-disk cache once
 * per process, and declares the tile source whose policy actually sends that User-Agent. This
 * composable only builds the map, so it holds no global osmdroid state. The licence attribution is
 * drawn by HomeScreen under the map rather than over it, where the map's edge could clip it.
 *
 * [downloadTiles] exists so a UI test can render Home without calling the tile server; the app always
 * uses the default.
 */
@Composable
fun SpotsMap(
    spots: List<MetSpot>,
    // The user's own fix, when one is available: it is where the map starts instead of a world view.
    userLocation: SpotLocation? = null,
    // True when location is off, so the card explains that instead of drawing a map with no user.
    locationBlocked: Boolean = false,
    modifier: Modifier = Modifier,
    downloadTiles: Boolean = true,
) {
    val context = LocalContext.current
    val pinTitle = stringResource(R.string.home_map_pin_title)
    val youTitle = stringResource(R.string.home_map_you)
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

    val mapView =
        remember(context, downloadTiles) {
            FixedMapView(context).apply {
                setTileSource(MapTiles.openStreetMap)
                setUseDataConnection(downloadTiles)
                // Nothing may move the map: no drag, no pinch, and no zoom buttons to cover the
                // pins on a 240dp card. It only ever shows the view Home gives it.
                setMultiTouchControls(false)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            }
        }

    // Pins and centre are rebuilt only when the spots or the fix change: drawing them again on every
    // recomposition would redraw the map every time the step count ticks.
    var centredOn by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier.clip(RoundedCornerShape(16.dp))) {
        if (locationBlocked) {
            LocationOffPlaceholder(modifier = Modifier.fillMaxSize())
        } else {
            AndroidView(
                factory = { mapView },
                modifier = Modifier.fillMaxSize(),
            ) { view ->
                // The fix is part of the key, so the map re-centres once it arrives after the pins are drawn.
                val key = spots.joinToString(separator = ",") { "${it.encounterId}:${it.latitude}:${it.longitude}" } + "|" + userLocation
                if (centredOn != key) {
                    centredOn = key
                    val pin = ContextCompat.getDrawable(view.context, R.drawable.ic_spot_pin)
                    view.overlays.clear()
                    spots.forEach { spot ->
                        view.overlays +=
                            Marker(view).apply {
                                position = GeoPoint(spot.latitude, spot.longitude)
                                title = pinTitle
                                snippet = dateFormat.format(Date(spot.time))
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                if (pin != null) icon = pin
                            }
                    }

                    // The user's own position, added after the pins so it is never hidden under one.
                    // With no fix there is no dot: Home says nothing about where the user is rather
                    // than guessing.
                    userLocation?.let { fix ->
                        view.overlays +=
                            Marker(view).apply {
                                position = GeoPoint(fix.latitude, fix.longitude)
                                title = youTitle
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                ContextCompat.getDrawable(view.context, R.drawable.ic_user_location)?.let { icon = it }
                            }
                    }

                    val centre = mapCentre(spots, userLocation)
                    view.centreWhenReady(
                        target =
                            centre?.let { fix -> GeoPoint(fix.latitude, fix.longitude) }
                                ?: GeoPoint(NO_SPOTS_LATITUDE, NO_SPOTS_LONGITUDE),
                        zoom = if (centre != null) SPOT_ZOOM else NO_SPOTS_ZOOM,
                    )
                    // Only a change to the pins or the centre is worth a redraw.
                    view.invalidate()
                }
            }
        }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }
}

/** Shown in place of the map when location is off, so the card never looks merely empty. */
@Composable
private fun LocationOffPlaceholder(modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surfaceVariant) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().padding(24.dp),
        ) {
            Text(
                text = stringResource(R.string.home_map_location_off),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * A map that ignores touch, so the user cannot pan or zoom it.
 *
 * `dispatchTouchEvent` is the call that matters: osmdroid's own `onTouchEvent` already returns false,
 * and the panning and pinch handling happens on the way to it. Returning false here also leaves a
 * drag over the card to the scrolling page underneath, so Home still scrolls.
 */
private class FixedMapView(
    context: Context,
) : MapView(context) {
    override fun dispatchTouchEvent(event: MotionEvent): Boolean = false
}

/**
 * Points the camera at [target] once the card has a size.
 *
 * osmdroid centres by working out a scroll offset from the view's width and height. The AndroidView
 * update runs during composition, before the card is measured, so a `setCenter` made there
 * subtracts a size of zero and leaves the target in the map's top-left corner - exactly where the
 * user's own dot appeared while the rest of the map showed somewhere else. `doOnLayout` waits for
 * that first measure and runs immediately afterwards, so a later fix is applied without delay.
 */
internal fun MapView.centreWhenReady(
    target: GeoPoint,
    zoom: Double,
) {
    doOnLayout {
        controller.setZoom(zoom)
        controller.setCenter(target)
    }
}

/**
 * Where the map opens: the user's own fix when there is one, so it starts on them instead of a world
 * view, and the newest spot when there is no fix (a refused grant, or no provider holding one).
 */
private fun mapCentre(
    spots: List<MetSpot>,
    userLocation: SpotLocation?,
): SpotLocation? {
    val newest = spots.maxByOrNull { it.time }
    return userLocation ?: newest?.let { SpotLocation(it.latitude, it.longitude) }
}

/** Close enough to tell one block from the next, so a pin's position is easy to judge. */
private const val SPOT_ZOOM = 16.0

/** A world view when nothing has been recorded yet, so the map still shows land. */
private const val NO_SPOTS_ZOOM = 3.0
private const val NO_SPOTS_LATITUDE = 20.0
private const val NO_SPOTS_LONGITUDE = 0.0
