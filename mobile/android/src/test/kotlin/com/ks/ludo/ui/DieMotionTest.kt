package com.ks.ludo.ui

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DieMotionTest {
    /** The die may never show another number than the one that was rolled. */
    @Test
    fun aThrowEndsOnTheRolledNumber() {
        for (pips in 1..6) {
            val still = DieMotion.pose(pips, 1f)
            assertEquals(pips, DieMotion.faceUp(still))
            assertTrue("$pips looks straight at the viewer", DieMotion.depth(still, pips - 1) > 0.9)
            assertArrayEquals("no jump at the end", still, DieMotion.pose(pips, 0.9999f), 0.001)
        }
    }

    @Test
    fun oppositeFacesAddUpToSeven() {
        for (face in 0 until 6) assertArrayEquals(DieMotion.normals[face], DieMotion.normals[5 - face].map { -it }.toDoubleArray(), 0.0)
    }

    @Test
    fun theDieRollsOverSeveralFacesAndLandsOnTheTable() {
        for (pips in 1..6) assertTrue((0..100).map { DieMotion.faceUp(DieMotion.pose(pips, it / 100f)) }.toSet().size >= 3)
        assertEquals(0f, DieMotion.height(0f), 0.001f)
        assertEquals(0f, DieMotion.height(1f), 0.001f)
        assertTrue((0..100).all { DieMotion.height(it / 100f) in -0.001f..1.001f })
    }
}
