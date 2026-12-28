package com.ks.ludo.ui

import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.withMatrix
import androidx.core.graphics.withSave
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
private val dieText = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
private val textBounds = Rect()
private val diePath = Path()
private val dieMatrix = Matrix()
private val dieCorners = FloatArray(8)

/** Light over a face from its top left corner, for a painted and for a glass one; in the face's own measure. */
private val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    shader = LinearGradient(-1f, -1f, 1f, 1f, intArrayOf(WHITE.fade(0.34f), WHITE.fade(0f), BLACK.fade(0.16f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
}
private val glassSheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    shader = LinearGradient(-1f, -1f, 1f, 1f, intArrayOf(WHITE.fade(0.62f), WHITE.fade(0.05f), WHITE.fade(0.02f), WHITE.fade(0.34f)), floatArrayOf(0f, 0.42f, 0.7f, 1f), Shader.TileMode.CLAMP)
}

private val DieGold = Color(0xFFE8B931)
private val DiePaper = Color(0xFFFFF6DF)
private const val HINDI_DIGITS = "०१२३४५६"

/**
 * Draws the die showing [pips]; during a throw [tumble] goes from 0 to 1. A gold light behind it says [ready]:
 * it can be thrown now.
 */
fun DrawScope.drawGameDie(look: DiceLook, color: Color, pips: Int, ready: Boolean = false, tumble: Float = 1f) {
    if (ready) {
        drawCircle(
            Brush.radialGradient(0.55f to DieGold.copy(alpha = 0.75f), 1f to Color.Transparent, center = center, radius = size.minDimension * 0.62f),
            size.minDimension * 0.62f,
        )
    }
    if (look.flat) drawFlatDie(look, color, pips, tumble) else drawSolidDie(look, color, pips, tumble)
}

private fun DrawScope.drawFlatDie(look: DiceLook, color: Color, pips: Int, tumble: Float) {
    val t = tumble.coerceIn(0f, 1f)
    val height = if (t < 1f) sin(PI * t).toFloat() else 0f
    val shown = flatFace(pips, t)
    val canvas = drawContext.canvas.nativeCanvas
    val side = size.minDimension * 0.40f * (1f + 0.1f * height)
    val dye = if (look == DiceLook.FLOWER || look == DiceLook.OUTLINE) onPaper(color) else color
    val face = when (look) {
        DiceLook.CLASSIC -> Color.White
        DiceLook.FLOWER, DiceLook.OUTLINE -> DiePaper
        else -> color
    }
    val ink = if (look == DiceLook.CLASSIC) DieInk else dieInk(face)
    val p = diePaint
    fun square(half: Float, round: Float, tint: Color, line: Float = 0f) {
        p.color = tint.toArgb()
        p.style = if (line > 0f) Paint.Style.STROKE else Paint.Style.FILL
        p.strokeWidth = line
        canvas.drawRoundRect(-half, -half, half, half, round, round, p)
    }
    canvas.withSave {
        translate(center.x, center.y - size.minDimension * 0.05f * height)
        // From here on the die reaches from -1 to 1.
        scale(side, side)
        val turn = (1f - t) * (1f - t) * 540f
        // The shadow stays below, whichever way the die turns.
        translate(0f, 0.07f)
        rotate(turn)
        square(1f, 0.4f, Color.Black.copy(alpha = 0.28f))
        rotate(-turn)
        translate(0f, -0.07f)
        rotate(turn)
        square(1f, 0.4f, face)
        when (look) {
            DiceLook.CLASSIC -> square(0.97f, 0.38f, DieInk, 0.06f)
            DiceLook.OUTLINE -> square(0.91f, 0.34f, dye, 0.18f)
            DiceLook.FLOWER -> {
                square(0.91f, 0.34f, dye, 0.18f)
                p.pathEffect = STITCH
                square(0.91f, 0.34f, Color.White, 0.045f)
                p.pathEffect = null
            }
            else -> square(0.95f, 0.36f, darken(color, 0.26f), 0.1f)
        }
        p.style = Paint.Style.FILL
        if (look == DiceLook.NUMBER || look == DiceLook.HINDI) {
            if (look == DiceLook.NUMBER) {
                p.color = WHITE
                drawCircle(0f, 0f, 0.72f, p)
            }
            val digit = if (look == DiceLook.NUMBER) shown.toString() else HINDI_DIGITS.substring(shown, shown + 1)
            dieText.color = (if (look == DiceLook.NUMBER) onPaper(color) else ink).toArgb()
            // Measured large and drawn small: letters of size 1 would be rounded to nothing.
            dieText.textSize = 100f
            dieText.getTextBounds(digit, 0, 1, textBounds)
            val fit = (if (look == DiceLook.NUMBER) 0.84f else 1.2f) / textBounds.height()
            scale(fit, fit)
            drawText(digit, dieText.measureText(digit) / 2 - textBounds.exactCenterX(), -textBounds.exactCenterY(), dieText)
            return@withSave
        }
        for (pip in PIPS[shown - 1]) {
            val r = if (shown == 1) 0.27f else 0.19f
            when (look) {
                DiceLook.FLOWER -> flower(pip.x, pip.y, r * 1.12f, dye, DieGold)
                DiceLook.OUTLINE -> {
                    p.color = dye.toArgb()
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = 0.09f
                    drawCircle(pip.x, pip.y, r * 0.85f, p)
                    p.style = Paint.Style.FILL
                }
                else -> {
                    p.color = ink.toArgb()
                    drawCircle(pip.x, pip.y, r, p)
                }
            }
        }
    }
}

private val STITCH = DashPathEffect(floatArrayOf(0.1f, 0.075f), 0f)

private fun android.graphics.Canvas.flower(x: Float, y: Float, r: Float, petals: Color, heart: Color) {
    diePaint.color = petals.toArgb()
    for (i in 0 until 6) drawCircle(x + 0.6f * r * cos(i * PI / 3).toFloat(), y + 0.6f * r * sin(i * PI / 3).toFloat(), r * 0.46f, diePaint)
    diePaint.color = heart.toArgb()
    drawCircle(x, y, r * 0.4f, diePaint)
}

/** The cube: painted, of glass one can see through, or dark with glowing edges. */
private fun DrawScope.drawSolidDie(look: DiceLook, color: Color, pips: Int, tumble: Float) {
    val side = size.minDimension
    val height = if (tumble < 1f) DieMotion.height(tumble) else 0f
    val pose = DieMotion.pose(pips, tumble)
    val glass = look == DiceLook.GLASS
    val neon = look == DiceLook.NEON
    val face = if (neon) DieNight else color
    val glow = if (neon) glowing(color) else color
    val ink = if (neon) lighten(glow, 0.45f) else if (glass) dieInk(lighten(color, 0.2f)) else dieInk(color)
    val rim = when {
        neon -> Color(0xFF0B0B11)
        glass -> lighten(color, 0.4f)
        else -> darken(color, 0.12f)
    }

    // The shadow stays on the table, wider and paler the higher the die is; glass lets its colour through.
    val spread = side * (0.80f + 0.16f * height)
    drawOval(
        (if (glass) darken(color, 0.5f) else Color.Black).copy(alpha = 0.30f - 0.16f * height),
        Offset(center.x - spread / 2 + side * 0.05f, side * 0.62f),
        Size(spread, side * 0.36f),
    )

    val half = side * 0.325f * (1f + 0.08f * height)
    val middle = Offset(center.x, center.y - side * (0.01f + 0.07f * height))
    val canvas = drawContext.canvas.nativeCanvas

    // Through glass the far sides are seen first.
    for (far in if (glass) FAR_THEN_NEAR else NEAR) for (index in 0 until 6) {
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
        if ((turn <= 0f) != far) continue

        val light = (-0.28 * (pose[0] * n[0] + pose[1] * n[1] + pose[2] * n[2]) - 0.42 * (pose[3] * n[0] + pose[4] * n[1] + pose[5] * n[2]) + 0.86 * DieMotion.depth(pose, index)).toFloat()
        fun lit(tint: Color) = if (light > 0.70f) lighten(tint, (light - 0.70f) * 0.6f) else darken(tint, (0.70f - light) * 0.34f)
        val body = if (!glass) 1f else if (far) 0.42f else 0.5f

        // The body with its round edges, then the face on it.
        diePath.rewind()
        diePath.moveTo(dieCorners[0], dieCorners[1])
        for (corner in 1 until 4) diePath.lineTo(dieCorners[corner * 2], dieCorners[corner * 2 + 1])
        diePath.close()
        diePaint.color = lit(rim).copy(alpha = body).toArgb()
        diePaint.style = Paint.Style.FILL_AND_STROKE
        diePaint.strokeWidth = side * 0.075f
        canvas.drawPath(diePath, diePaint)
        diePaint.style = Paint.Style.FILL

        dieMatrix.setPolyToPoly(UNIT_SQUARE, 0, dieCorners, 0, 4)
        canvas.withMatrix(dieMatrix) {
            if (!far) {
                diePaint.color = lit(face).copy(alpha = if (glass) 0.62f else 1f).toArgb()
                drawRoundRect(-1f, -1f, 1f, 1f, 0.34f, 0.34f, diePaint)
                drawRoundRect(-1f, -1f, 1f, 1f, 0.34f, 0.34f, if (glass) glassSheen else sheen)
                if (neon) {
                    ring(0.9f, 0.28f, 0.2f, glow.copy(alpha = 0.28f))
                    ring(0.9f, 0.28f, 0.06f, lighten(glow, 0.2f))
                } else {
                    // The round edge catches the light.
                    ring(0.985f, 0.33f, 0.035f, Color.White.copy(alpha = if (glass) 0.65f else 0.32f))
                }
            }
            for (pip in PIPS[index]) {
                val r = if (index == 0) 0.25f else 0.19f
                when {
                    far -> disc(pip.x, pip.y, r, ink.copy(alpha = 0.28f))
                    neon -> {
                        disc(pip.x, pip.y, r * 1.55f, glow.copy(alpha = 0.26f))
                        disc(pip.x, pip.y, r * 1.2f, glow.copy(alpha = 0.45f))
                        disc(pip.x, pip.y, r * 0.86f, ink)
                    }
                    else -> {
                        // Sunk in: dark at the top left, a light lip at the bottom right.
                        disc(pip.x + 0.03f, pip.y + 0.035f, r * 1.04f, Color.White.copy(alpha = 0.42f))
                        disc(pip.x - 0.015f, pip.y - 0.02f, r * 1.04f, Color.Black.copy(alpha = 0.38f))
                        disc(pip.x, pip.y, r * 0.95f, ink)
                    }
                }
            }
        }
    }
}

private val NEAR = booleanArrayOf(false)
private val FAR_THEN_NEAR = booleanArrayOf(true, false)

private fun android.graphics.Canvas.ring(half: Float, round: Float, line: Float, color: Color) {
    diePaint.style = Paint.Style.STROKE
    diePaint.strokeWidth = line
    diePaint.color = color.toArgb()
    drawRoundRect(-half, -half, half, half, round, round, diePaint)
    diePaint.style = Paint.Style.FILL
}

private fun android.graphics.Canvas.disc(x: Float, y: Float, r: Float, color: Color) {
    diePaint.color = color.toArgb()
    drawCircle(x, y, r, diePaint)
}

/** How far the viewer is from the die, in half sides: nearer looks more like a wide lens. */
private const val EYE = 7.0
