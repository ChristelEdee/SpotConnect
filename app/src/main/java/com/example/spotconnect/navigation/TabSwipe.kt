package com.example.spotconnect.navigation

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** How far a drag has to go to count as a swipe, if it isn't quick enough to count as a flick. */
private val SWIPE_DISTANCE = 72.dp

/** How fast a shorter drag has to be to count as a flick. */
private val FLICK_SPEED_PER_SECOND = 900.dp

/**
 * Reports a sideways swipe across this element, for moving between the tabs (issue #73).
 *
 * Only a drag that starts out sideways is claimed. A vertical drag never gets past the touch slop
 * here, so it still reaches the scrolling list or column underneath, and a list never turns into a
 * swipe half-way through. A swipe is reported once, when the finger lifts, so the screen changes
 * through the same tab selection as the bar and the back stack is the same either way.
 *
 * @param enabled false where there is nothing to swipe to, such as the profile or the sign-in screens.
 * @param onSwipe what to do with a finished swipe. It should be a stable function, like a navigator
 * method reference, because a new one restarts the gesture detection.
 */
fun Modifier.swipeBetweenTabs(
    enabled: Boolean,
    onSwipe: (SwipeDirection) -> Unit,
): Modifier {
    if (!enabled) return this
    return pointerInput(onSwipe) {
        val distance = SWIPE_DISTANCE.toPx()
        val flickSpeed = FLICK_SPEED_PER_SECOND.toPx()
        val velocity = VelocityTracker()
        var dragged = 0f

        detectHorizontalDragGestures(
            onDragStart = {
                dragged = 0f
                velocity.resetTracking()
            },
            onDragCancel = { dragged = 0f },
            onDragEnd = {
                val speed = velocity.calculateVelocity().x
                val swiped = abs(dragged) >= distance || (abs(speed) >= flickSpeed && dragged * speed > 0)
                if (swiped) {
                    // Dragging the finger left brings in the next tab, as it would on a page.
                    onSwipe(if (dragged < 0) SwipeDirection.TOWARDS_NEXT else SwipeDirection.TOWARDS_PREVIOUS)
                }
            },
        ) { change, amount ->
            change.consume()
            dragged += amount
            velocity.addPosition(change.uptimeMillis, change.position)
        }
    }
}
