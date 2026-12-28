package com.ks.ludo.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.ks.ludo.engine.LudoColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

// The effects for a token home and for the winner: plain shapes on a Canvas, driven by one number from 0 to 1
// that only the drawing reads, so nothing is composed again while they play. The cup itself is made in Cup3D.kt.

val Gold = Color(0xFFE8B931)
private val Spark = Color(0xFFFFF6D8)

/** The middle of a colour's home triangle, in cells. */
fun homeTriangleCenter(color: LudoColor): Offset {
    val corners = listOf(Offset(6f, 9f), Offset(6f, 6f), Offset(9f, 6f), Offset(9f, 9f))
    val a = corners[color.ordinal]
    val b = corners[(color.ordinal + 1) % 4]
    return (a + b + Offset(7.5f, 7.5f)) / 3f
}

/** Without a jump at the start and slower towards the end. */
private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)

/** A number from 0 to 1 that looks random and is the same every time: no lists to keep for a short effect. */
private fun scatter(i: Int, seed: Float): Float = (i * 0.618034f + seed * (i + 1) * 0.3719f).let { it - floor(it) }

/** A star with five points and a radius of 1. Touched only while drawing. */
private val StarShape = Path().apply {
    for (i in 0 until 10) {
        val reach = if (i % 2 == 0) 1f else 0.46f
        val x = reach * sin(i * PI / 5).toFloat()
        val y = -reach * cos(i * PI / 5).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/**
 * A token is home: a flash and two rings at [center], a fountain of stars that rises and falls, and glitter in the
 * player's colour. [unit] is one cell in pixels; [t] runs 0 to 1.
 */
fun DrawScope.drawHomeBurst(center: Offset, unit: Float, t: Float, dye: Color) {
    if (t <= 0f || t >= 1f) return
    val flash = 1f - t / 0.3f
    if (flash > 0f) drawCircle(Spark.copy(alpha = 0.75f * flash), unit * (0.5f + 1.1f * (1f - flash)), center)
    for (i in 0..1) {
        val ring = (t - 0.1f * i) / 0.6f
        if (ring <= 0f || ring >= 1f) continue
        val color = if (i == 0) Gold else dye
        drawCircle(color.copy(alpha = 1f - ring), unit * (0.4f + 2.3f * easeOut(ring)), center, style = Stroke(unit * 0.26f * (1f - ring) + 1f))
    }
    for (i in 0 until 26) {
        val angle = i * 2 * PI.toFloat() / 26 + scatter(i, 1f)
        val reach = unit * (0.9f + 2f * scatter(i, 2f)) * easeOut(t)
        val at = center + Offset(cos(angle) * reach, sin(angle) * reach + unit * 0.7f * t * t)
        val alpha = PartyMotion.twinkle(t * 3f + scatter(i, 3f)) * (1f - t * t)
        drawCircle(if (i % 3 == 0) Spark else if (i % 3 == 1) Gold else dye, unit * 0.085f, at, alpha)
    }
    for (i in 0 until 14) {
        val life = (t - 0.12f * scatter(i, 4f)) / 0.88f
        if (life <= 0f) continue
        val x = (i - 6.5f) / 6.5f * (2f + 1.2f * scatter(i, 5f)) * life
        val y = -(5.5f + 3.5f * scatter(i, 6f)) * life + 6.5f * life * life
        val radius = unit * (0.26f + 0.16f * scatter(i, 7f)) * (if (life < 0.7f) 1f else (1f - life) / 0.3f)
        withTransform({
            translate(center.x + x * unit, center.y + y * unit)
            rotate(life * 300f * (if (i % 2 == 0) 1f else -1f), Offset.Zero)
            scale(radius, radius, Offset.Zero)
        }) {
            // The rim keeps a star in the player's colour apart from the triangle of the same colour.
            drawPath(StarShape, if (i % 3 == 1) Spark else Gold)
            if (i % 3 == 2) scale(0.68f, 0.68f, Offset.Zero) { drawPath(StarShape, dye) }
        }
    }
}

/** One firework: sparks with tails that fly apart, sink and go out. [t] runs 0 to 1. */
private fun DrawScope.drawFirework(center: Offset, radius: Float, t: Float, dye: Color) {
    if (t <= 0f || t >= 1f) return
    val tail = (t - 0.14f).coerceAtLeast(0f)
    val sink = radius * 0.3f
    for (i in 0 until 24) {
        val angle = i * 2 * PI.toFloat() / 24
        val reach = radius * (if (i % 2 == 0) 1f else 0.62f)
        val from = center + Offset(cos(angle) * reach * easeOut(tail), sin(angle) * reach * easeOut(tail) + sink * tail * tail)
        val to = center + Offset(cos(angle) * reach * easeOut(t), sin(angle) * reach * easeOut(t) + sink * t * t)
        drawLine(if (i % 2 == 0) dye else Gold, from, to, radius * 0.035f, StrokeCap.Round, alpha = 1f - t * t)
        if (i % 2 == 0) drawCircle(Spark, radius * 0.03f, to, alpha = 1f - t)
    }
}

/**
 * Confetti over the whole screen in the winners' colours and gold, falling once while [t] runs 0 to 1. Each piece
 * tumbles: it gets narrow and turns its darker back to the light. The [near] layer goes over the result and brings
 * the fireworks, the other one behind it. Neither takes touches.
 */
@Composable
fun Confetti(colors: List<Color>, t: () -> Float, near: Boolean, modifier: Modifier = Modifier) {
    val palette = remember(colors) { colors + Gold + colors + Spark }
    val pieces = remember(near) { papers(near) }
    Canvas(modifier) {
        val now = t()
        if (now >= 1f) return@Canvas
        val ms = now * PartyMotion.MILLIS
        val dp = 1.dp.toPx()
        if (near) {
            Fireworks.forEachIndexed { i, f ->
                val radius = (size.minDimension * 0.26f).coerceAtMost(170 * dp)
                drawFirework(Offset(size.width * f.x, size.height * f.y), radius, (ms - f.at) / FIREWORK_MILLIS, colors[i % colors.size])
            }
        }
        for (p in pieces) {
            val life = (ms - p.start) / p.fall
            if (life <= 0f || life >= 1f) continue
            val x = p.x + p.sway * sin(life * p.swayRate * 2 * PI).toFloat()
            val width = PartyMotion.paperWidth(life * p.tumble + p.x)
            val dye = palette[p.color % palette.size]
            val shade = if (width < 0f) lerp(dye, Color.Black, 0.28f) else lerp(dye, Color.White, 0.35f * width * width)
            withTransform({
                translate(x * size.width, (-0.05f + life * 1.1f) * size.height)
                rotate(life * p.spin, Offset.Zero)
                scale(max(abs(width), 0.06f), 1f, Offset.Zero)
            }) {
                drawRect(shade, Offset(-p.w, -p.h) * (dp / 2), Size(p.w * dp, p.h * dp), alpha = ((1f - life) / 0.15f).coerceAtMost(1f))
            }
        }
    }
}

/** Twelve beams from the middle to a radius of 1. */
private val Beams = Path().apply {
    for (i in 0 until 12) {
        moveTo(0f, 0f)
        for (side in intArrayOf(-1, 1)) {
            val angle = i * PI / 6 + side * 0.12
            lineTo(cos(angle).toFloat(), sin(angle).toFloat())
        }
        close()
    }
}
private val BeamLight = Brush.radialGradient(
    0f to Gold.copy(alpha = 0.6f), 0.55f to Gold.copy(alpha = 0.26f), 1f to Gold.copy(alpha = 0f), center = Offset.Zero, radius = 1f,
)
private val CupShadow = Brush.radialGradient(
    0f to Color.Black.copy(alpha = 0.42f), 0.6f to Color.Black.copy(alpha = 0.22f), 1f to Color.Transparent, center = Offset.Zero, radius = 1f,
)

/**
 * The winner's gold cup ([Cup3D]) with a band and a star in the winner's colour, light beams behind it. While [t]
 * runs 0 to 1 it drops in, turns and comes to rest; it is as high as the canvas, the beams use the width as well.
 */
@Composable
fun Trophy(dye: Color, t: () -> Float, modifier: Modifier = Modifier) {
    val cup = remember(dye) { Cup3D(dye.toArgb()) }
    val painter = remember { CupPainter() }
    val glow = remember(dye) { Brush.radialGradient(listOf(dye.copy(alpha = 0.34f), dye.copy(alpha = 0f)), Offset.Zero, 1f) }
    Canvas(modifier) {
        val ms = t().coerceIn(0f, 1f) * PartyMotion.MILLIS
        val side = size.height
        val lift = PartyMotion.cupLift(ms)
        val middle = Offset(size.width / 2, side * 0.46f)
        val unit = side / 2.3f
        val beams = PartyMotion.rayAlpha(ms)
        withTransform({
            translate(middle.x, middle.y - unit * 0.3f)
            rotate(PartyMotion.rayTurn(ms), Offset.Zero)
            scale(side * 0.95f, side * 0.95f, Offset.Zero)
        }) {
            drawCircle(glow, 1f, Offset.Zero, alpha = beams)
            drawPath(Beams, BeamLight, alpha = beams)
        }
        withTransform({
            translate(middle.x, middle.y + unit * 1.1f)
            scale(unit * 0.72f, unit * 0.17f, Offset.Zero)
        }) { drawCircle(CupShadow, 1f, Offset.Zero, alpha = (1f - lift).coerceIn(0.1f, 1f)) }

        val scale = unit * PartyMotion.cupScale(ms)
        cup.update(PartyMotion.cupYaw(ms), PartyMotion.PITCH, scale, middle.x, middle.y - lift * side, 1.2f)
        drawIntoCanvas { painter.draw(cup, it.nativeCanvas, size) }
    }
}

/** Draws the triangles of a [Cup3D] with their colours running into each other. */
private class CupPainter {
    // White, because Android multiplies the colours of the corners with the colour of the paint.
    private val paint = Paint().apply { color = android.graphics.Color.WHITE }
    private var picture: Bitmap? = null

    fun draw(cup: Cup3D, canvas: AndroidCanvas, size: Size) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || !canvas.isHardwareAccelerated) return triangles(cup, canvas)
        // The graphics chip draws such triangles only since Android 10; before, the processor paints a picture,
        // half as high again so that the cup is whole while it drops in.
        val width = size.width.toInt()
        val above = size.height / 2
        val height = (size.height + above).toInt()
        if (width <= 0 || height <= 0) return
        val into = picture?.takeIf { it.width == width && it.height == height } ?: createBitmap(width, height).also { picture = it }
        into.eraseColor(android.graphics.Color.TRANSPARENT)
        triangles(cup, AndroidCanvas(into).apply { translate(0f, above) })
        canvas.drawBitmap(into, 0f, -above, null)
    }

    private fun triangles(cup: Cup3D, canvas: AndroidCanvas) = canvas.drawVertices(
        AndroidCanvas.VertexMode.TRIANGLES, cup.pointCount * 2, cup.points, 0, null, 0, cup.colors, 0, cup.indices, 0, cup.indexCount, paint,
    )
}

/** The system's animations are switched off: the celebration shows its last picture at once. */
fun animationsOff(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

/**
 * The cup and the words of the result. Upright the cup gets the height that the words leave of [room], so the whole
 * result is in sight at every text size; [beside] each other on a low, wide screen.
 */
@Composable
fun CupWithWords(room: Dp, beside: Boolean, cup: @Composable () -> Unit, words: @Composable () -> Unit) {
    Layout(contents = listOf(cup, words)) { (cups, texts), limits ->
        val gap = (if (beside) 16.dp else 4.dp).roundToPx()
        val width = limits.maxWidth
        val high = room.roundToPx()
        fun side(free: Int, wide: Float) = PartyMotion.cupSide(free.toDp().value, wide.toDp().value).dp.roundToPx()
        if (beside) {
            val side = side(high, width * 0.34f)
            val text = texts.first().measure(Constraints.fixedWidth((width - side - gap).coerceAtLeast(0)))
            val picture = cups.first().measure(Constraints.fixed(side, side))
            val height = maxOf(side, text.height)
            layout(width, height) {
                picture.placeRelative(0, (height - side) / 2)
                text.placeRelative(side + gap, (height - text.height) / 2)
            }
        } else {
            val text = texts.first().measure(Constraints.fixedWidth(width))
            val side = side(high - text.height - gap, width * 0.62f)
            val picture = cups.first().measure(Constraints.fixed(width, side))
            layout(width, side + gap + text.height) {
                picture.placeRelative(0, 0)
                text.placeRelative(0, side + gap)
            }
        }
    }
}

/** Sound on or off: a speaker with waves, or crossed out. */
@Composable
fun SoundToggle(on: Boolean, label: String, onChange: (Boolean) -> Unit) {
    IconToggleButton(checked = on, onCheckedChange = onChange, modifier = Modifier.semantics { contentDescription = label }) {
        val ink = LocalContentColor.current
        Canvas(Modifier.size(24.dp)) {
            val u = size.width / 24f
            val body = Path().apply {
                moveTo(3 * u, 9 * u); lineTo(7 * u, 9 * u); lineTo(12 * u, 4.5f * u); lineTo(12 * u, 19.5f * u)
                lineTo(7 * u, 15 * u); lineTo(3 * u, 15 * u); close()
            }
            drawPath(body, ink)
            val stroke = Stroke(2 * u, cap = StrokeCap.Round)
            if (on) {
                drawArc(ink, -50f, 100f, false, Offset(9 * u, 8 * u), Size(6 * u, 8 * u), style = stroke)
                drawArc(ink, -55f, 110f, false, Offset(8 * u, 4.5f * u), Size(12 * u, 15 * u), style = stroke)
            } else {
                drawLine(ink, Offset(15 * u, 9 * u), Offset(21 * u, 15 * u), 2 * u, StrokeCap.Round)
                drawLine(ink, Offset(21 * u, 9 * u), Offset(15 * u, 15 * u), 2 * u, StrokeCap.Round)
            }
        }
    }
}
