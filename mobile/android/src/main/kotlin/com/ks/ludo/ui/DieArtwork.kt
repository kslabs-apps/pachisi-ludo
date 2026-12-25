package com.ks.ludo.ui

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The die as a real cube: turned in space, seen in perspective, lit from the top left. Plain arithmetic and six
 * squares, no 3D engine. The number is known before the die is thrown: the throw only turns towards it.
 */
internal object DieMotion {
    /** Rotation as 9 numbers, row by row: [x', y', z'] = m * [x, y, z]; y points down, z towards the viewer. */
    fun rotation(axisX: Double, axisY: Double, axisZ: Double, angle: Double): DoubleArray {
        val n = sqrt(axisX * axisX + axisY * axisY + axisZ * axisZ)
        val (x, y, z) = Triple(axisX / n, axisY / n, axisZ / n)
        val c = cos(angle)
        val s = sin(angle)
        val t = 1 - c
        return doubleArrayOf(
            t * x * x + c, t * x * y - s * z, t * x * z + s * y,
            t * x * y + s * z, t * y * y + c, t * y * z - s * x,
            t * x * z - s * y, t * y * z + s * x, t * z * z + c,
        )
    }

    fun times(a: DoubleArray, b: DoubleArray): DoubleArray = DoubleArray(9) { i ->
        val row = i / 3 * 3
        val col = i % 3
        a[row] * b[col] + a[row + 1] * b[col + 3] + a[row + 2] * b[col + 6]
    }

    /** Where the middle of each face is on the unturned cube; opposite faces add up to seven. */
    val normals: List<DoubleArray> = listOf(
        doubleArrayOf(0.0, 0.0, 1.0), doubleArrayOf(0.0, -1.0, 0.0), doubleArrayOf(1.0, 0.0, 0.0),
        doubleArrayOf(-1.0, 0.0, 0.0), doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(0.0, 0.0, -1.0),
    )

    /** Turns the cube so that [pips] looks at the viewer. */
    private val toFront: List<DoubleArray> = listOf(
        rotation(1.0, 0.0, 0.0, 0.0), rotation(1.0, 0.0, 0.0, -PI / 2), rotation(0.0, 1.0, 0.0, -PI / 2),
        rotation(0.0, 1.0, 0.0, PI / 2), rotation(1.0, 0.0, 0.0, PI / 2), rotation(0.0, 1.0, 0.0, PI),
    )

    /** Lying still it is seen a little from above and from the left, so that it looks like a cube. */
    private val view = times(rotation(1.0, 0.0, 0.0, -0.30), rotation(0.0, 1.0, 0.0, 0.26))

    /** The cube at [progress] of the throw (1 = lying still): two turns, quick at first, on [pips] at the end. */
    fun pose(pips: Int, progress: Float): DoubleArray {
        val still = times(view, toFront[pips.coerceIn(1, 6) - 1])
        if (progress >= 1f) return still
        val left = (1.0 - progress.coerceIn(0f, 1f)).let { it * it }
        return times(rotation(1.0, 0.75, 0.35, left * 4 * PI), still)
    }

    /** How high the die is above the table: one throw and a small bounce. */
    fun height(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (p < 0.72f) sin(PI * p / 0.72f).toFloat() else 0.22f * sin(PI * (p - 0.72f) / 0.28f).toFloat()
    }

    /** The number that looks most at the viewer. */
    fun faceUp(pose: DoubleArray): Int = normals.indices.maxBy { depth(pose, it) } + 1

    fun depth(pose: DoubleArray, face: Int): Double = normals[face].let { pose[6] * it[0] + pose[7] * it[1] + pose[8] * it[2] }
}

/** Where the pips are on a face, from -1 to 1. */
private val PIPS: List<List<Offset>> = (1..6).map { pips ->
    val d = 0.5f
    buildList {
        if (pips % 2 == 1) add(Offset.Zero)
        if (pips >= 2) { add(Offset(-d, -d)); add(Offset(d, d)) }
        if (pips >= 4) { add(Offset(d, -d)); add(Offset(-d, d)) }
        if (pips == 6) { add(Offset(-d, 0f)); add(Offset(d, 0f)) }
    }
}

/** Two directions along each face, so that its corners are the middle plus and minus these. */
private val ALONG: List<Pair<DoubleArray, DoubleArray>> = DieMotion.normals.map { n ->
    val u = if (abs(n[0]) > 0.5) doubleArrayOf(0.0, 0.0, -n[0]) else doubleArrayOf(1.0, 0.0, 0.0)
    // u, v and the normal make a right-handed set, so no face is mirrored.
    u to doubleArrayOf(n[1] * u[2] - n[2] * u[1], n[2] * u[0] - n[0] * u[2], n[0] * u[1] - n[1] * u[0])
}

private val UNIT_SQUARE = floatArrayOf(-1f, -1f, 1f, -1f, 1f, 1f, -1f, 1f)

// Used only while drawing, which happens on one thread; kept so that a throw makes no garbage of them.
private val diePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }
private val diePath = Path()
private val dieMatrix = Matrix()
private val dieCorners = FloatArray(8)

/** Draws the die showing [pips]; during a throw [tumble] goes from 0 to 1. */
fun DrawScope.drawLifelikeDie(pips: Int, theme: BoardTheme, ready: Boolean, accent: Color, onAccent: Color, tumble: Float = 1f) {
    val side = size.minDimension
    val height = if (tumble < 1f) DieMotion.height(tumble) else 0f
    val pose = DieMotion.pose(pips, tumble)
    val face = if (ready) accent else theme.diceFace
    val ink = if (ready) onAccent else theme.diceInk
    val rim = lerp(if (ready) darken(accent, 0.22f) else theme.diceRim, face, 0.35f)

    // The shadow stays on the table, wider and paler the higher the die is.
    val spread = side * (0.80f + 0.16f * height)
    drawOval(
        Color.Black.copy(alpha = 0.30f - 0.16f * height),
        Offset(center.x - spread / 2 + side * 0.05f, side * 0.62f),
        Size(spread, side * 0.36f),
    )

    val half = side * 0.325f * (1f + 0.08f * height)
    val middle = Offset(center.x, center.y - side * (0.01f + 0.07f * height))
    val canvas = drawContext.canvas.nativeCanvas

    for (index in 0 until 6) {
        val n = DieMotion.normals[index]
        val (u, v) = ALONG[index]
        for (corner in 0 until 4) {
            val a = UNIT_SQUARE[corner * 2]
            val b = UNIT_SQUARE[corner * 2 + 1]
            val x = n[0] + a * u[0] + b * v[0]
            val y = n[1] + a * u[1] + b * v[1]
            val z = n[2] + a * u[2] + b * v[2]
            val near = (EYE / (EYE - (pose[6] * x + pose[7] * y + pose[8] * z))).toFloat()
            dieCorners[corner * 2] = middle.x + half * near * (pose[0] * x + pose[1] * y + pose[2] * z).toFloat()
            dieCorners[corner * 2 + 1] = middle.y + half * near * (pose[3] * x + pose[4] * y + pose[5] * z).toFloat()
        }
        // Seen from behind the corners run the other way round.
        val turn = (dieCorners[2] - dieCorners[0]) * (dieCorners[5] - dieCorners[1]) - (dieCorners[3] - dieCorners[1]) * (dieCorners[4] - dieCorners[0])
        if (turn <= 0f) continue

        val light = (-0.28 * (pose[0] * n[0] + pose[1] * n[1] + pose[2] * n[2]) - 0.42 * (pose[3] * n[0] + pose[4] * n[1] + pose[5] * n[2]) + 0.86 * DieMotion.depth(pose, index)).toFloat()
        fun lit(color: Color) = if (light > 0.70f) lighten(color, (light - 0.70f) * 0.6f) else darken(color, (0.70f - light) * 0.34f)

        // The body with its round edges, then the face on it.
        diePath.rewind()
        diePath.moveTo(dieCorners[0], dieCorners[1])
        for (corner in 1 until 4) diePath.lineTo(dieCorners[corner * 2], dieCorners[corner * 2 + 1])
        diePath.close()
        diePaint.color = lit(rim).toArgb()
        diePaint.style = Paint.Style.FILL_AND_STROKE
        diePaint.strokeWidth = side * 0.075f
        canvas.drawPath(diePath, diePaint)
        diePaint.style = Paint.Style.FILL

        dieMatrix.setPolyToPoly(UNIT_SQUARE, 0, dieCorners, 0, 4)
        val saved = canvas.save()
        canvas.concat(dieMatrix)
        diePaint.color = lit(face).toArgb()
        canvas.drawRoundRect(-1f, -1f, 1f, 1f, 0.34f, 0.34f, diePaint)
        diePaint.color = ink.toArgb()
        for (pip in PIPS[index]) canvas.drawCircle(pip.x, pip.y, if (index == 0) 0.25f else 0.19f, diePaint)
        canvas.restoreToCount(saved)
    }
}

/** How far the viewer is from the die, in half sides: nearer looks more like a wide lens. */
private const val EYE = 7.0
