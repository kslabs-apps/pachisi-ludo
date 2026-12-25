package com.ks.ludo.ui

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.withRotation
import androidx.core.graphics.withSave
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun rgb(hex: Int): Int = hex or (0xFF shl 24)

/** The same colour, [alpha] from 0 to 1. */
internal fun Int.fade(alpha: Float): Int = (this and 0xFFFFFF) or ((alpha * 255f).toInt().coerceIn(0, 255) shl 24)

internal fun Int.lighter(by: Float): Int = lighten(Color(this), by).toArgb()

internal fun Int.darker(by: Float): Int = darken(Color(this), by).toArgb()

internal const val WHITE = -1
internal val BLACK = rgb(0)

/** A few strokes shared by all board ornaments, with two paints and one path. Used while baking, never per frame. */
internal class Brushwork(val c: Canvas) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    fun dot(x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        c.drawCircle(x, y, r, fill)
    }

    fun oval(x: Float, y: Float, rx: Float, ry: Float, color: Int) {
        fill.color = color
        c.drawOval(x - rx, y - ry, x + rx, y + ry, fill)
    }

    fun box(l: Float, t: Float, r: Float, b: Float, color: Int, round: Float = 0f) {
        fill.color = color
        c.drawRoundRect(l, t, r, b, round, round, fill)
    }

    private fun pen(w: Float, color: Int): Paint = pen.apply {
        this.color = color
        strokeWidth = w
    }

    fun ring(x: Float, y: Float, r: Float, w: Float, color: Int) = c.drawCircle(x, y, r, pen(w, color))

    fun frame(l: Float, t: Float, r: Float, b: Float, w: Float, color: Int, round: Float) = c.drawRoundRect(l, t, r, b, round, round, pen(w, color))

    fun arc(x: Float, y: Float, rx: Float, ry: Float, from: Float, sweep: Float, w: Float, color: Int) =
        c.drawArc(x - rx, y - ry, x + rx, y + ry, from, sweep, false, pen(w, color))

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, color: Int) = c.drawLine(x1, y1, x2, y2, pen(w, color))

    /** Running stitches along one line. */
    fun stitches(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, color: Int, on: Float, off: Float) {
        pen.pathEffect = DashPathEffect(floatArrayOf(on, off), 0f)
        line(x1, y1, x2, y2, w, color)
        pen.pathEffect = null
    }

    fun shape(color: Int, build: Path.() -> Unit) {
        path.rewind()
        path.build()
        path.close()
        fill.color = color
        c.drawPath(path, fill)
    }

    fun trace(color: Int, w: Float, dash: FloatArray? = null, build: Path.() -> Unit) {
        path.rewind()
        path.build()
        pen.pathEffect = dash?.let { DashPathEffect(it, 0f) }
        c.drawPath(path, pen(w, color))
        pen.pathEffect = null
    }

    /** A round body lit from the top left, with its small shadow. */
    fun ball(x: Float, y: Float, r: Float, color: Int, shine: Float = 0.75f) {
        dot(x + r * 0.14f, y + r * 0.2f, r, BLACK.fade(0.28f))
        fill.shader = RadialGradient(
            x - r * 0.35f, y - r * 0.4f, r * 1.5f,
            intArrayOf(color.lighter(0.45f), color, color.darker(0.45f)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
        )
        dot(x, y, r, WHITE)
        fill.shader = null
        if (shine > 0f) oval(x - r * 0.34f, y - r * 0.42f, r * 0.24f, r * 0.15f, WHITE.fade(shine))
    }

    fun glow(x: Float, y: Float, r: Float, color: Int, strength: Float = 0.6f) {
        fill.shader = RadialGradient(x, y, r, color.fade(strength), color.fade(0f), Shader.TileMode.CLAMP)
        dot(x, y, r, WHITE)
        fill.shader = null
    }

    inline fun at(x: Float, y: Float, scale: Float = 1f, turn: Float = 0f, draw: () -> Unit) = c.withSave {
        translate(x, y)
        rotate(turn)
        scale(scale, scale)
        draw()
    }

    /** Draws the top side of a square of width [side] four times, once for each side. */
    inline fun eachSide(side: Float, draw: (Int) -> Unit) {
        for (i in 0..3) c.withRotation(90f * i, side / 2f, side / 2f) { draw(i) }
    }

    inline fun around(count: Int, draw: (Int) -> Unit) {
        for (i in 0 until count) c.withRotation(360f * i / count, 0f, 0f) { draw(i) }
    }

    fun star(points: Int, outer: Float, inner: Float, color: Int) = shape(color) {
        for (i in 0 until points * 2) {
            val r = if (i % 2 == 0) outer else inner
            val a = PI * i / points - PI / 2
            val x = (cos(a) * r).toFloat()
            val y = (sin(a) * r).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
}
