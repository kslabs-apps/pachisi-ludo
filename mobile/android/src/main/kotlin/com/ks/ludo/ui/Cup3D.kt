package com.ks.ludo.ui

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The winner's cup as a solid body: profile curves turned around the upright axis, two handles and a star on the
 * front and the back. It is about two units high with its middle at 0; y points up, z to the player.
 * Only numbers and no Android types, so that it is tested without a phone.
 */
object CupMesh {
    const val GOLD = 0
    const val BAND = 1
    const val STAR = 2

    private const val TURN = 2 * PI.toFloat()

    /** Outside of the bowl, from the stem up to the rim, as radius and height. */
    private val Bowl = floatArrayOf(
        0.07f, -0.20f, 0.17f, -0.165f, 0.31f, -0.08f, 0.42f, 0.05f, 0.49f, 0.22f, 0.53f, 0.42f, 0.555f, 0.62f, 0.575f, 0.78f, 0.60f, 0.90f,
    )
    private val Handle = floatArrayOf(
        0.56f, 0.70f, 0.70f, 0.80f, 0.87f, 0.72f, 0.90f, 0.50f, 0.78f, 0.28f, 0.62f, 0.17f, 0.475f, 0.16f,
    )

    /** Places and normals, three numbers for each corner. */
    val places: FloatArray
    val normals: FloatArray
    val materials: IntArray

    /** Four corners for each face, anticlockwise from outside; a triangle names its last one twice. */
    val faces: IntArray

    /** Lifts a face over the one it sits on when the faces are put in order. */
    val lifts: FloatArray

    /** The face on the other side of each of the four edges, or -1. */
    val neighbours: IntArray

    val corners: Int get() = materials.size
    val faceCount: Int get() = lifts.size

    init {
        val build = Builder()
        with(build) {
            turned(2, 30, GOLD, floatArrayOf(0.47f, -1f, 0.485f, -0.965f, 0.431f, -0.94f))
            turned(1, 30, BAND, floatArrayOf(0.43f, -0.94f, 0.40f, -0.77f))
            turned(2, 30, GOLD, floatArrayOf(0.40f, -0.77f, 0.435f, -0.745f, 0.40f, -0.72f))
            turned(5, 30, GOLD, floatArrayOf(0.40f, -0.72f, 0.27f, -0.68f, 0.14f, -0.58f, 0.08f, -0.46f, 0.065f, -0.36f))
            turned(5, 20, GOLD, floatArrayOf(0.065f, -0.36f, 0.125f, -0.33f, 0.15f, -0.28f, 0.125f, -0.23f, 0.07f, -0.20f))
            turned(11, 48, GOLD, Bowl)
            turned(3, 48, GOLD, floatArrayOf(0.60f, 0.90f, 0.635f, 0.925f, 0.64f, 0.955f, 0.60f, 0.965f))
            turned(3, 48, GOLD, floatArrayOf(0.60f, 0.965f, 0.545f, 0.75f, 0.50f, 0.40f, 0.34f, 0.10f, 0.01f, -0.02f))
            handle(1f)
            handle(-1f)
            star(1f)
            star(-1f)
        }
        places = build.places.toFloatArray()
        normals = build.normals.toFloatArray()
        materials = build.materials.toIntArray()
        faces = build.faces.toIntArray()
        lifts = build.lifts.toFloatArray()
        neighbours = neighboursOf(places, faces)
    }

    /** A smooth curve through the points of [p] (x and y in turn); [axis] 0 gives x, 1 gives y; [t] runs 0 to 1. */
    private fun curve(p: FloatArray, t: Float, axis: Int): Float {
        val n = p.size / 2
        val way = t.coerceIn(0f, 1f) * (n - 1)
        val i = min(floor(way).toInt(), n - 2)
        val u = way - i
        val a = p[2 * max(i - 1, 0) + axis]
        val b = p[2 * i + axis]
        val c = p[2 * (i + 1) + axis]
        val d = p[2 * min(i + 2, n - 1) + axis]
        return 0.5f * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u * u * u)
    }

    /** Which faces share an edge. Corners at the same place count as one, so the parts of the cup join up. */
    private fun neighboursOf(places: FloatArray, faces: IntArray): IntArray {
        val known = HashMap<Long, Int>()
        val at = IntArray(places.size / 3) { v ->
            var key = 0L
            for (k in 0..2) key = key shl 16 or ((places[3 * v + k] + 2f) * 2000f).roundToInt().toLong()
            known.getOrPut(key) { known.size }
        }
        val near = IntArray(faces.size) { -1 }
        val open = HashMap<Int, Int>()
        for (e in faces.indices) {
            val a = at[faces[e]]
            val b = at[faces[e / 4 * 4 + (e + 1) % 4]]
            if (a == b) continue
            val other = open[b * 65536 + a]
            if (other == null) {
                open[a * 65536 + b] = e
            } else {
                near[e] = other / 4
                near[other] = e / 4
            }
        }
        return near
    }

    private class Builder {
        val places = ArrayList<Float>()
        val normals = ArrayList<Float>()
        val materials = ArrayList<Int>()
        val faces = ArrayList<Int>()
        val lifts = ArrayList<Float>()

        private fun corner(x: Float, y: Float, z: Float, material: Int) {
            places += x; places += y; places += z
            materials += material
        }

        /** The normal of the plane that the directions from [a0] to [a1] and from [b0] to [b1] span. */
        private fun normal(a0: Int, a1: Int, b0: Int, b1: Int) {
            fun way(from: Int, to: Int, k: Int) = places[3 * to + k] - places[3 * from + k]
            val x = way(b0, b1, 1) * way(a0, a1, 2) - way(b0, b1, 2) * way(a0, a1, 1)
            val y = way(b0, b1, 2) * way(a0, a1, 0) - way(b0, b1, 0) * way(a0, a1, 2)
            val z = way(b0, b1, 0) * way(a0, a1, 1) - way(b0, b1, 1) * way(a0, a1, 0)
            val length = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-9f)
            normals += x / length; normals += y / length; normals += z / length
        }

        /** A closed ring of [columns] corners, [rows] times one over the other, with smooth normals. */
        private fun grid(rows: Int, columns: Int, material: Int, lift: Float, place: (Int, Int) -> Unit) {
            val start = materials.size
            for (r in 0..rows) for (c in 0 until columns) place(r, c)
            check(materials.size == start + (rows + 1) * columns && materials.last() == material)
            fun id(r: Int, c: Int) = start + r.coerceIn(0, rows) * columns + (c + columns) % columns
            for (r in 0..rows) for (c in 0 until columns) normal(id(r - 1, c), id(r + 1, c), id(r, c - 1), id(r, c + 1))
            for (r in 0 until rows) for (c in 0 until columns) {
                faces += id(r, c); faces += id(r, c + 1); faces += id(r + 1, c + 1); faces += id(r + 1, c)
                lifts += lift
            }
        }

        fun turned(rows: Int, columns: Int, material: Int, profile: FloatArray) = grid(rows, columns, material, 0f) { r, c ->
            val radius = curve(profile, r.toFloat() / rows, 0)
            val angle = c * TURN / columns
            corner(radius * sin(angle), curve(profile, r.toFloat() / rows, 1), radius * cos(angle), material)
        }

        /** A bent tube with rounded ends; [side] -1 is the same one, half a turn around the cup. */
        fun handle(side: Float) {
            val rows = 18
            val columns = 6
            grid(rows, columns, GOLD, 0.12f) { r, c ->
                val t = r.toFloat() / rows
                val dx = curve(Handle, t + 0.02f, 0) - curve(Handle, t - 0.02f, 0)
                val dy = curve(Handle, t + 0.02f, 1) - curve(Handle, t - 0.02f, 1)
                val length = sqrt(dx * dx + dy * dy)
                val end = min(t, 1 - t) * rows
                val thick = (0.036f + 0.02f * sin(TURN / 2 * t)) * sqrt(min(1f, end + 0.02f))
                val angle = c * TURN / columns
                val out = cos(angle) * thick
                corner(side * (curve(Handle, t, 0) + dy / length * out), curve(Handle, t, 1) - dx / length * out, side * sin(angle) * thick, GOLD)
            }
        }

        private fun wall(y: Float): Float {
            for (i in 0..40) if (curve(Bowl, i / 40f, 1) >= y) return curve(Bowl, i / 40f, 0)
            return Bowl[Bowl.size - 2]
        }

        /** A cut star of ten flat triangles, bent around the bowl. */
        fun star(side: Float) {
            for (i in 0 until 10) {
                val start = materials.size
                for (k in intArrayOf(-1, i, i + 1)) {
                    val angle = k * TURN / 10
                    val reach = if (k < 0) 0f else if (k % 2 == 0) 0.215f else 0.095f
                    val x = reach * sin(angle)
                    val y = 0.53f + reach * cos(angle)
                    val radius = wall(y) + if (k < 0) 0.05f else -0.012f
                    corner(side * x, y, side * sqrt(radius * radius - x * x), STAR)
                }
                repeat(3) { normal(start, start + 1, start, start + 2) }
                faces += start; faces += start + 2; faces += start + 1; faces += start + 1
                lifts += 0.14f
            }
        }
    }
}

/**
 * [CupMesh] turned, lit and put in order for one picture. [update] fills the same arrays every time and makes
 * nothing new, so a turning cup leaves no work for the garbage collector. [dye] is the winner's colour (RGB).
 */
class Cup3D(dye: Int) {
    private val mesh = CupMesh
    private val ramps = arrayOf(ramp(GoldRamp), ramp(dyeRamp(dye, 1f)), ramp(dyeRamp(dye, 0.45f)))
    private val depth = FloatArray(mesh.corners)
    private val front = BooleanArray(mesh.faceCount)
    private val first = IntArray(SLICES)
    private val next = IntArray(mesh.faceCount)

    /** Corners on the picture, x and y in turn, and their colours (ARGB). */
    val points = FloatArray((mesh.corners + 2 * MAX_SOFT) * 2)
    val colors = IntArray(mesh.corners + 2 * MAX_SOFT)

    /** Three corners for each triangle, the farthest triangle first. */
    val indices = ShortArray((mesh.faceCount * 2 + MAX_SOFT * 2) * 3)
    var indexCount = 0
        private set
    var pointCount = 0
        private set

    /**
     * The cup turned by [yaw] and tilted to the player by [pitch] (radians), [scale] pixels for one unit, its middle
     * at [cx], [cy]. The outline fades out over [soft] pixels: triangles with colours have no smooth edges of their own.
     */
    fun update(yaw: Float, pitch: Float, scale: Float, cx: Float, cy: Float, soft: Float) {
        turnAndLight(yaw, pitch, scale, cx, cy)
        sortFrontFaces()
        collect(soft)
    }

    private fun turnAndLight(yaw: Float, pitch: Float, scale: Float, cx: Float, cy: Float) {
        val sy = sin(yaw)
        val ky = cos(yaw)
        val sp = sin(pitch)
        val kp = cos(pitch)
        val p = mesh.places
        val n = mesh.normals
        for (i in 0 until mesh.corners) {
            val x = p[3 * i] * ky + p[3 * i + 2] * sy
            val back = p[3 * i + 2] * ky - p[3 * i] * sy
            val y = p[3 * i + 1] * kp - back * sp
            val z = p[3 * i + 1] * sp + back * kp
            val near = scale * EYE / (EYE - z)
            points[2 * i] = cx + x * near
            points[2 * i + 1] = cy - y * near
            depth[i] = z

            val nx = n[3 * i] * ky + n[3 * i + 2] * sy
            val nBack = n[3 * i + 2] * ky - n[3 * i] * sy
            val ny = n[3 * i + 1] * kp - nBack * sp
            val nz = n[3 * i + 1] * sp + nBack * kp
            colors[i] = ramps[mesh.materials[i]][(light(nx, ny, nz) * 255).toInt().coerceIn(0, 255)]
        }
    }

    /** Puts the faces that look at the player into slices by depth: near enough to sorted, and always as quick. */
    private fun sortFrontFaces() {
        first.fill(-1)
        val f = mesh.faces
        for (q in 0 until mesh.faceCount) {
            val a = f[4 * q]
            val b = f[4 * q + 1]
            val c = f[4 * q + 2]
            val d = f[4 * q + 3]
            val area = (points[2 * c] - points[2 * a]) * (points[2 * d + 1] - points[2 * b + 1]) -
                (points[2 * c + 1] - points[2 * a + 1]) * (points[2 * d] - points[2 * b])
            front[q] = area < 0f
            if (area >= 0f) continue
            val z = (depth[a] + depth[b] + depth[c] + depth[d]) / 4 + mesh.lifts[q]
            val slice = ((z + REACH) / (2 * REACH) * SLICES).toInt().coerceIn(0, SLICES - 1)
            next[q] = first[slice]
            first[slice] = q
        }
    }

    private fun collect(soft: Float) {
        indexCount = 0
        pointCount = mesh.corners
        val f = mesh.faces
        for (slice in 0 until SLICES) {
            var q = first[slice]
            while (q >= 0) {
                triangle(f[4 * q], f[4 * q + 1], f[4 * q + 2])
                if (f[4 * q + 2] != f[4 * q + 3]) triangle(f[4 * q], f[4 * q + 2], f[4 * q + 3])
                for (e in 0..3) {
                    val other = mesh.neighbours[4 * q + e]
                    if (other < 0 || !front[other]) softEdge(f[4 * q + e], f[4 * q + (e + 1) % 4], soft)
                }
                q = next[q]
            }
        }
    }

    private fun softEdge(a: Int, b: Int, soft: Float) {
        if (pointCount + 2 > colors.size) return
        val dx = points[2 * b] - points[2 * a]
        val dy = points[2 * b + 1] - points[2 * a + 1]
        val length = sqrt(dx * dx + dy * dy)
        if (length < 0.01f) return
        val g = pointCount
        pointCount += 2
        outside(a, g, -dy / length * soft, dx / length * soft)
        outside(b, g + 1, -dy / length * soft, dx / length * soft)
        triangle(a, b, g + 1)
        triangle(a, g + 1, g)
    }

    private fun outside(from: Int, to: Int, dx: Float, dy: Float) {
        points[2 * to] = points[2 * from] + dx
        points[2 * to + 1] = points[2 * from + 1] + dy
        colors[to] = colors[from] and 0xFFFFFF
    }

    private fun triangle(a: Int, b: Int, c: Int) {
        indices[indexCount++] = a.toShort()
        indices[indexCount++] = b.toShort()
        indices[indexCount++] = c.toShort()
    }

    companion object {
        /** From the player's eye to the middle of the cup, in units. */
        private const val EYE = 5.5f

        /** No corner is farther from the middle than this. */
        private const val REACH = 1.3f
        private const val SLICES = 512

        /** Soft edges at most; the cup has about 470 from its busiest side. */
        internal const val MAX_SOFT = 700

        /** The lamp, up on the left in front, and half way from it to the eye for the shine. */
        private const val LX = -0.48f
        private const val LY = 0.62f
        private const val LZ = 0.62f
        private val half = sqrt(LX * LX + LY * LY + (LZ + 1) * (LZ + 1))
        private val HX = LX / half
        private val HY = LY / half
        private val HZ = (LZ + 1) / half

        /**
         * Brightness from 0 to 1 of a place with this normal: lamp, shine and rim, and what polished metal would
         * mirror of a room, a bright window on the left, a narrow one on the right and a dark floor.
         */
        internal fun light(x: Float, y: Float, z: Float): Float {
            val lamp = max(0f, x * LX + y * LY + z * LZ)
            var shine = max(0f, x * HX + y * HY + z * HZ)
            repeat(5) { shine *= shine }
            val edge = 1 - max(0f, z)
            val rim = edge * edge * edge * if (y > 0) 1f else 0.4f
            val left = 2 * z * x + 0.66f
            val right = 2 * z * x - 0.80f
            val sky = (0.6f + 1.4f * z * y).coerceIn(0f, 1f)
            return (0.15f + 0.38f * lamp + 0.45f * shine + 0.12f * rim + 0.20f * sky + 0.42f / (1 + 26 * left * left) + 0.24f / (1 + 70 * right * right))
                .coerceIn(0f, 1f)
        }

        /** Colours of a metal from dark to bright: brightness from 0 to 1, then red, green and blue. */
        private val GoldRamp = arrayOf(
            floatArrayOf(0f, 58f, 28f, 4f), floatArrayOf(0.22f, 138f, 80f, 10f), floatArrayOf(0.45f, 214f, 150f, 28f),
            floatArrayOf(0.68f, 247f, 202f, 72f), floatArrayOf(0.86f, 255f, 238f, 160f), floatArrayOf(1f, 255f, 255f, 246f),
        )

        private fun dyeRamp(dye: Int, shine: Float): Array<FloatArray> {
            fun stop(at: Float, dark: Float, white: Float) = FloatArray(4) { i ->
                if (i == 0) at else (dye shr (24 - 8 * i) and 0xFF) * dark * (1 - white) + 255 * white
            }
            return arrayOf(stop(0f, 0.3f, 0f), stop(0.42f, 1f, 0f), stop(0.75f, 1f, 0.22f), stop(1f, 1f, shine))
        }

        private fun ramp(stops: Array<FloatArray>) = IntArray(256) { i ->
            val v = i / 255f
            var k = 0
            while (k < stops.size - 2 && v > stops[k + 1][0]) k++
            val t = ((v - stops[k][0]) / (stops[k + 1][0] - stops[k][0])).coerceIn(0f, 1f)
            var argb = 0xFF
            for (c in 1..3) argb = argb shl 8 or (stops[k][c] + (stops[k + 1][c] - stops[k][c]) * t).roundToInt().coerceIn(0, 255)
            argb
        }
    }
}
