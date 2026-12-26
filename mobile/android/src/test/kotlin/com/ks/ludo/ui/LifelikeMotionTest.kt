package com.ks.ludo.ui

import com.ks.ludo.engine.Captured
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Mode
import com.ks.ludo.engine.PlayerKind
import com.ks.ludo.engine.Position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LifelikeMotionTest {
    @Test fun `capture return path runs backwards to yard for short and long distances`() {
        val shortCap = Captured(LudoColor.RED, 0, 0)
        assertEquals(listOf(0, Position.YARD), LifelikeMotion.captureReturnPath(shortCap))

        val midCap = Captured(LudoColor.GREEN, 2, 5)
        assertEquals(listOf(5, 4, 3, 2, 1, 0, Position.YARD), LifelikeMotion.captureReturnPath(midCap))

        val longCap = Captured(LudoColor.YELLOW, 1, 50)
        val path = LifelikeMotion.captureReturnPath(longCap)
        assertEquals(50, path.first())
        assertEquals(Position.YARD, path.last())
        assertEquals(52, path.size)
    }

    @Test fun `capture duration stays at or under 900 ms for any distance and 200 ms with reduce motion`() {
        val short = listOf(Captured(LudoColor.RED, 0, 3))
        val long = listOf(Captured(LudoColor.BLUE, 1, 50))
        val doubleCap = listOf(Captured(LudoColor.RED, 0, 12), Captured(LudoColor.GREEN, 3, 49))

        assertTrue(LifelikeMotion.captureReturnDurationMs(short, reduceMotion = false) <= 900L)
        assertTrue(LifelikeMotion.captureReturnDurationMs(long, reduceMotion = false) <= 900L)
        assertEquals(900L, LifelikeMotion.captureReturnDurationMs(doubleCap, reduceMotion = false))
        assertEquals(200L, LifelikeMotion.captureReturnDurationMs(long, reduceMotion = true))
        assertEquals(0L, LifelikeMotion.captureReturnDurationMs(emptyList(), reduceMotion = false))
    }

    @Test fun `turn light breathes calmly then rests after 6 seconds`() {
        val brightest = LifelikeMotion.turnLightIntensity(LifelikeMotion.TURN_BREATH_MILLIS / 4, reduceMotion = false)
        val dimmest = LifelikeMotion.turnLightIntensity(LifelikeMotion.TURN_BREATH_MILLIS * 3 / 4, reduceMotion = false)
        assertTrue("the breath can be seen", brightest - dimmest > 0.4f)
        assertFalse(LifelikeMotion.isTurnLightResting(1_000L, reduceMotion = false))
        assertFalse(LifelikeMotion.isTurnLightResting(5_999L, reduceMotion = false))

        assertTrue(LifelikeMotion.isTurnLightResting(6_000L, reduceMotion = false))
        assertTrue(LifelikeMotion.isTurnLightResting(12_000L, reduceMotion = false))
        assertEquals(
            LifelikeMotion.turnLightIntensity(6_000L, reduceMotion = false),
            LifelikeMotion.turnLightIntensity(18_500L, reduceMotion = false),
            0.0001f,
        )

        // Reduce motion is immediately steady from 0 ms.
        assertTrue(LifelikeMotion.isTurnLightResting(0L, reduceMotion = true))
        assertEquals(
            LifelikeMotion.turnLightIntensity(0L, reduceMotion = true),
            LifelikeMotion.turnLightIntensity(750L, reduceMotion = true),
            0.0001f,
        )
    }

    @Test fun `responsive metrics scale smoothly across phone, 12-inch tablet, split screen and TV`() {
        val smallPhone = computeResponsiveMetrics(360f, 780f)
        val pixel11 = computeResponsiveMetrics(411f, 800f)
        val tablet8 = computeResponsiveMetrics(800f, 1176f)
        val lenovoPortrait = computeResponsiveMetrics(920f, 1366f)
        val lenovoWide = computeResponsiveMetrics(1470f, 920f)
        val splitScreen = computeResponsiveMetrics(411f, 460f)
        val googleTv = computeResponsiveMetrics(960f, 540f)

        // Upright board claims full width minus at most 8 dp on each side.
        assertEquals(344f, smallPhone.boardSideDp, 0.5f)
        assertEquals(395f, pixel11.boardSideDp, 0.5f)
        assertEquals(784f, tablet8.boardSideDp, 0.5f)
        assertEquals(904f, lenovoPortrait.boardSideDp, 0.5f)

        // Board, dice, and badges grow smoothly across device classes.
        assertTrue(pixel11.boardSideDp > smallPhone.boardSideDp)
        assertTrue(lenovoPortrait.boardSideDp > tablet8.boardSideDp)
        assertTrue(lenovoPortrait.dieSizeDp > pixel11.dieSizeDp)
        assertTrue(lenovoWide.isWide)
        assertTrue(googleTv.isWide)
        assertTrue(lenovoWide.boardSideDp >= 880f)
        assertTrue(splitScreen.boardSideDp >= 200f)
        assertTrue(googleTv.boardSideDp >= 500f)
        assertTrue(googleTv.dieSizeDp >= 64f)
    }

    /** Board, pads and prompt are in sight together; the sizes are what is left under the bars (`GameScreen`). */
    @Test fun `everything fits without scrolling on every upright window`() {
        val rooms = listOf(360f to 512f, 360f to 696f, 411f to 800f, 673f to 737f, 600f to 856f, 800f to 1176f, 735f to 816f, 920f to 1366f)
        for ((w, h) in rooms) {
            val m = computeResponsiveMetrics(w, h)
            assertTrue("$w x $h needs ${m.boardSideDp + m.chromeDp}", m.boardSideDp + m.chromeDp <= h)
            assertTrue("$w x $h has a board of ${m.boardSideDp}", m.boardSideDp >= (w - 16f) * 0.62f)
        }
    }

    @Test fun `the turn light never jumps`() {
        val seen = (0L..6_100L step 16).map { LifelikeMotion.turnLightIntensity(it, reduceMotion = false) }
        for (i in 1 until seen.size) assertTrue("${seen[i - 1]} to ${seen[i]}", kotlin.math.abs(seen[i] - seen[i - 1]) < 0.04f)
        assertEquals(LifelikeMotion.turnLightIntensity(0, false), LifelikeMotion.turnLightIntensity(6_000, false), 0.001f)
    }

    @Test fun `roll variants do not repeat back to back and hop pitch rises gently`() {
        val seq = (0..11).map { LifelikeMotion.rollSoundVariant(it, 4) }
        for (i in 1 until seq.size) {
            assertTrue("adjacent roll variants differ at $i: $seq", seq[i] != seq[i - 1])
        }
        assertTrue(LifelikeMotion.hopPlaybackRate(5) > LifelikeMotion.hopPlaybackRate(0))
        assertTrue(LifelikeMotion.hopPlaybackRate(20) <= 1.26f)
    }

    @Test fun `top names rotate only for multi-human portrait touch play`() {
        assertTrue(LifelikeMotion.shouldTurnTopCard(Mode.FOUR, PlayerKind.HUMAN, humanCount = 2, isWide = false, isTv = false))
        assertFalse(LifelikeMotion.shouldTurnTopCard(Mode.FOUR, PlayerKind.HUMAN, humanCount = 1, isWide = false, isTv = false))
        assertFalse(LifelikeMotion.shouldTurnTopCard(Mode.FOUR, PlayerKind.HUMAN, humanCount = 4, isWide = true, isTv = false))
        assertFalse(LifelikeMotion.shouldTurnTopCard(Mode.FOUR, PlayerKind.HUMAN, humanCount = 4, isWide = false, isTv = true))
        assertFalse(LifelikeMotion.shouldTurnTopCard(Mode.FOUR, PlayerKind.COMPUTER, humanCount = 3, isWide = false, isTv = false))
        assertFalse(LifelikeMotion.shouldTurnTopCard(Mode.TWO, PlayerKind.HUMAN, humanCount = 2, isWide = false, isTv = false))
    }
}
