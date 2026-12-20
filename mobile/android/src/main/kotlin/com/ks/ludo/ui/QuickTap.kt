package com.ks.ludo.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** How far a finger may slide on the glass and still mean the place it came down on. */
private val SLIDE = 24.dp

/**
 * Taps for a game on a table. A pen counts the moment it touches. A finger counts when it lifts, so that a resting
 * palm or a swipe from the edge, which the system cancels, plays nothing; it may slide a little ([SLIDE]). With [press]
 * a finger counts at once as well: for the die, where there is nothing to choose.
 * Every finger is followed on its own: a hand on the board does not block another player's tap.
 *
 * [onTap] gets the place where the pen or finger came down and returns whether it used it. Looks at events before
 * the children and a scrolling parent do, so use it only where there is nothing to scroll.
 */
@Composable
internal fun Modifier.quickTap(press: Boolean = false, onTap: (Offset) -> Boolean): Modifier {
    val tap by rememberUpdatedState(onTap)
    return pointerInput(press) {
        val slide = SLIDE.toPx()
        val down = mutableMapOf<PointerId, Offset>()
        awaitPointerEventScope {
            while (true) {
                for (change in awaitPointerEvent(PointerEventPass.Initial).changes) {
                    val now = press || change.type == PointerType.Stylus || change.type == PointerType.Eraser
                    if (change.changedToDown()) {
                        if (!now) down[change.id] = change.position else if (tap(change.position)) change.consume()
                        continue
                    }
                    // A cancelled finger arrives as lifted and already consumed, which changedToUp leaves out.
                    val from = down[change.id] ?: continue
                    if (change.changedToUp() && (change.position - from).getDistance() <= slide && tap(from)) change.consume()
                    if (!change.pressed) down -= change.id
                }
            }
        }
    }
}
