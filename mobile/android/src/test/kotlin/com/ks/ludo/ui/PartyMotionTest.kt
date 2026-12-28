package com.ks.ludo.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PartyMotionTest {
    private val end = PartyMotion.MILLIS.toFloat()

    @Test
    fun `the cup drops in, bounces and never sinks below its place`() {
        assertTrue(PartyMotion.cupLift(0f) > 0.8f)
        assertEquals(0f, PartyMotion.cupLift(480f), 0.001f)
        assertTrue(PartyMotion.cupLift(620f) > PartyMotion.cupLift(845f))
        for (ms in 0..PartyMotion.MILLIS) assertTrue(PartyMotion.cupLift(ms.toFloat()) >= 0f)
    }

    @Test
    fun `at the end the cup rests with the star in front`() {
        for (ms in listOf(4_700f, end, end * 2)) {
            assertEquals(0f, PartyMotion.cupYaw(ms), 0.0001f)
            assertEquals(0f, PartyMotion.cupLift(ms), 0f)
            assertEquals(1f, PartyMotion.cupScale(ms), 0f)
            assertEquals(1f, PartyMotion.rayAlpha(ms), 0f)
            assertEquals(0f, PartyMotion.rayTurn(ms), 0.0001f)
        }
    }

    @Test
    fun `nothing jumps from one frame to the next`() {
        for (ms in 0 until PartyMotion.MILLIS step 16) {
            val a = ms.toFloat()
            val b = a + 16f
            assertTrue(abs(PartyMotion.cupYaw(b) - PartyMotion.cupYaw(a)) < 0.15f)
            assertTrue(abs(PartyMotion.cupLift(b) - PartyMotion.cupLift(a)) < 0.07f)
            assertTrue(PartyMotion.cupYaw(b) >= PartyMotion.cupYaw(a))
        }
    }

    @Test
    fun `confetti and fireworks are gone before the celebration ends`() {
        for (near in listOf(true, false)) for (p in papers(near)) {
            assertTrue(p.start > 0f && p.start + p.fall < end)
            assertTrue(p.x in 0f..1f)
        }
        assertTrue(Fireworks.size in 2..3)
        for (f in Fireworks) assertTrue(f.at + FIREWORK_MILLIS < end)
        assertTrue("the near paper is larger", papers(true).map { it.w }.average() > papers(false).map { it.w }.average())
    }

    @Test
    fun `the cup takes what the words leave, never lost and never huge`() {
        assertEquals(260f, PartyMotion.cupSide(700f, 317f), 0f)
        assertEquals(162f, PartyMotion.cupSide(240f, 162f), 0f)
        assertEquals(120f, PartyMotion.cupSide(120f, 200f), 0f)
        assertEquals(88f, PartyMotion.cupSide(-30f, 200f), 0f)
    }

    @Test
    fun `paper turns over`() {
        assertEquals(1f, PartyMotion.paperWidth(0f), 0.001f)
        assertEquals(0f, PartyMotion.paperWidth(0.25f), 0.001f)
        assertEquals(-1f, PartyMotion.paperWidth(0.5f), 0.001f)
    }
}
