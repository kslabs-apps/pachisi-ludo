package com.ks.ludo.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sqrt

class Cup3DTest {
    private val red = 0xFFC4392F.toInt()

    private fun Cup3D.at(yaw: Float) = update(yaw, PartyMotion.PITCH, 100f, 0f, 0f, 1.2f)

    @Test
    fun `the cup stays small enough for a cheap phone`() {
        val triangles = (0 until CupMesh.faceCount).sumOf { q -> if (CupMesh.faces[4 * q + 2] == CupMesh.faces[4 * q + 3]) 1L else 2L }
        assertTrue("$triangles triangles", triangles in 2_000..3_000)
        assertTrue(CupMesh.corners + 2 * Cup3D.MAX_SOFT < Short.MAX_VALUE)
    }

    @Test
    fun `every normal has length one and the bowl looks outwards`() {
        val n = CupMesh.normals
        val p = CupMesh.places
        for (i in 0 until CupMesh.corners) {
            assertEquals(1f, sqrt(n[3 * i] * n[3 * i] + n[3 * i + 1] * n[3 * i + 1] + n[3 * i + 2] * n[3 * i + 2]), 0.01f)
            if (CupMesh.materials[i] == CupMesh.BAND) assertTrue(n[3 * i] * p[3 * i] + n[3 * i + 2] * p[3 * i + 2] > 0f)
        }
    }

    @Test
    fun `neighbours know each other`() {
        CupMesh.neighbours.forEachIndexed { e, other ->
            if (other >= 0) assertTrue((0..3).any { CupMesh.neighbours[4 * other + it] == e / 4 })
        }
        // Open are only the seams between rings of different size, the foot, the middle of the bowl and the stars.
        assertTrue(CupMesh.neighbours.count { it < 0 } < 500)
    }

    @Test
    fun `from every side about half of the cup is drawn and nothing overflows`() {
        val cup = Cup3D(red)
        for (degrees in 0 until 360 step 3) {
            cup.at(degrees * PI.toFloat() / 180)
            assertEquals(0, cup.indexCount % 3)
            assertTrue(cup.indexCount / 3 in 1_000..3_000)
            assertTrue("soft edges ran out at $degrees", cup.pointCount < cup.colors.size)
            for (i in 0 until cup.indexCount) assertTrue(cup.indices[i] in 0 until cup.pointCount)
            for (i in 0 until cup.pointCount * 2) assertTrue(cup.points[i].isFinite() && cup.points[i] in -130f..130f)
        }
    }

    @Test
    fun `triangles face the player and the far wall comes before the star in front`() {
        val cup = Cup3D(red)
        cup.at(0f)
        var starAt = -1
        var wallAt = -1
        for (t in 0 until cup.indexCount step 3) {
            val (a, b, c) = List(3) { cup.indices[t + it].toInt() }
            if (maxOf(a, b, c) >= CupMesh.corners) continue
            val area = (cup.points[2 * b] - cup.points[2 * a]) * (cup.points[2 * c + 1] - cup.points[2 * a + 1]) -
                (cup.points[2 * b + 1] - cup.points[2 * a + 1]) * (cup.points[2 * c] - cup.points[2 * a])
            assertTrue("a back face is drawn", area < 0.5f)
            if (CupMesh.materials[a] == CupMesh.STAR && starAt < 0) starAt = t
            if (CupMesh.places[3 * a + 2] < -0.5f && CupMesh.places[3 * a + 1] > 0.6f) wallAt = t
        }
        assertTrue(wallAt in 0 until starAt)
    }

    @Test
    fun `one picture after the other uses the same arrays`() {
        val cup = Cup3D(red)
        cup.at(0f)
        val points = cup.points
        val before = points.copyOf()
        val count = cup.indexCount
        cup.at(1f)
        assertSame(points, cup.points)
        assertTrue(!before.contentEquals(points))
        cup.at(0f)
        assertEquals(count, cup.indexCount)
    }

    @Test
    fun `gold is golden and the band has the winner's colour`() {
        val cup = Cup3D(0xFF2364AD.toInt())
        cup.at(0f)
        var gold = 0
        var blue = 0
        for (i in 0 until CupMesh.corners) {
            val c = cup.colors[i]
            assertEquals(0xFF, c ushr 24)
            val redder = (c shr 16 and 0xFF) >= (c and 0xFF)
            if (CupMesh.materials[i] == CupMesh.GOLD) { if (redder) gold++ else error("gold with too much blue") } else if (!redder) blue++
        }
        assertTrue(gold > 1_000 && blue > 60)
        for (i in CupMesh.corners until cup.pointCount) assertEquals("the outline fades out", 0, cup.colors[i] ushr 24)
    }

    @Test
    fun `light comes from the upper left and stays between dark and bright`() {
        assertTrue(Cup3D.light(-0.5f, 0.6f, 0.62f) > Cup3D.light(0.5f, -0.6f, 0.62f))
        for (x in -10..10) for (y in -10..10) for (z in 0..10) assertTrue(Cup3D.light(x / 10f, y / 10f, z / 10f) in 0f..1f)
    }
}
