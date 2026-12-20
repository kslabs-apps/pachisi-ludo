package com.ks.ludo

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ks.ludo.ui.quickTap
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Pen and finger on the die and the board: built as the pads are, a clickable in a column that has nothing to scroll. */
// issue: LD-003
@RunWith(AndroidJUnit4::class)
class QuickTapTest {
    @get:Rule
    val compose = createComposeRule()

    private val taps = mutableListOf<Offset>()
    private var clicks = 0
    private var press by mutableStateOf(false)
    private lateinit var view: View

    @Before
    fun table() = compose.setContent {
        view = LocalView.current
        Box(Modifier.verticalScroll(rememberScrollState())) {
            Box(Modifier.size(200.dp).quickTap(press) { taps += it; true }.clickable { clicks++ }.testTag("table"))
        }
    }

    @Test
    fun theDieCountsAtAFingersFirstTouch() {
        press = true
        touch { down(center) }
        assertEquals(1, taps.size)
        touch { up() }
        assertEquals(1 to 0, taps.size to clicks)
    }

    private fun touch(block: androidx.compose.ui.test.TouchInjectionScope.() -> Unit) {
        compose.onNodeWithTag("table").performTouchInput(block)
        compose.waitForIdle()
    }

    private fun pen(action: Int) = compose.runOnUiThread {
        val now = SystemClock.uptimeMillis()
        val tool = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_STYLUS })
        val at = arrayOf(MotionEvent.PointerCoords().apply { x = 60f; y = 60f; pressure = 1f; size = 1f })
        val event = MotionEvent.obtain(now, now, action, 1, tool, at, 0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_STYLUS, 0)
        view.dispatchTouchEvent(event)
        event.recycle()
    }

    @Test
    fun aPenCountsWhenItTouchesAndOnlyOnce() {
        pen(MotionEvent.ACTION_DOWN)
        compose.runOnIdle { assertEquals(1, taps.size) }
        pen(MotionEvent.ACTION_UP)
        compose.runOnIdle { assertEquals(1 to 0, taps.size to clicks) }
    }

    @Test
    fun aFingerCountsWhenItLiftsAndOnlyOnce() {
        touch { down(center) }
        assertEquals(0, taps.size)
        touch { up() }
        assertEquals(1 to 0, taps.size to clicks)
    }

    @Test
    fun aFingerMaySlideALittleAndMeansWhereItCameDown() {
        touch { down(center); moveBy(Offset(0f, 12.dp.toPx())); moveBy(Offset(0f, 8.dp.toPx())); up() }
        assertEquals(1, taps.size)
        touch { down(center); moveBy(Offset(0f, 47.dp.toPx())); up() }
        assertEquals("a swipe is no tap", 1, taps.size)
    }

    @Test
    fun aCancelledTouchPlaysNothing() {
        touch { down(center); cancel() }
        assertEquals(0, taps.size)
    }

    @Test
    fun aRestingHandDoesNotBlockAnotherTap() {
        touch { down(0, topLeft + Offset(5f, 5f)); down(1, center); up(1) }
        assertEquals(1, taps.size)
        touch { up(0) }
    }
}
