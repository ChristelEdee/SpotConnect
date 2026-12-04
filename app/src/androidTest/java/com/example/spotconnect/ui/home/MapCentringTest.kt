package com.example.spotconnect.ui.home

import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.spotconnect.location.MapTiles
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

/**
 * The map must end up centred on the fix once the card has a size.
 *
 * The update block of an `AndroidView` runs before the card is measured, and osmdroid turns a centre
 * into a scroll offset using the view's width and height. Centring at that point subtracts zero and
 * leaves the target in the top-left corner, which is how the user's dot ended up away from them.
 */
@RunWith(AndroidJUnit4::class)
class MapCentringTest {
    @Test
    fun theCameraLandsOnTheFixAfterTheCardIsLaidOut() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        MapTiles.configure(context)
        val target = GeoPoint(45.5019, -73.5674)

        instrumentation.runOnMainSync {
            val map = MapView(context)
            try {
                // No size yet, exactly as when AndroidView first builds it.
                map.centreWhenReady(target, zoom = 16.0)

                map.measure(
                    View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY),
                )
                map.layout(0, 0, 720, 480)

                val centre = map.mapCenter
                assertEquals(target.latitude, centre.latitude, 0.001)
                assertEquals(target.longitude, centre.longitude, 0.001)
            } finally {
                map.onDetach()
            }
        }
    }
}
