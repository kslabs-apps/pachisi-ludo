package com.ks.ludo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ks.ludo.engine.LudoColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// The effects for a token home and for the winner: plain shapes on a Canvas, driven by one number from 0 to 1
// that only the drawing reads, so nothing is composed again while they play.

val Gold = Color(0xFFE8B931)
private val Spark = Color(0xFFFFF6D8)

/** The middle of a colour's home triangle, in cells. */
fun homeTriangleCenter(color: LudoColor): Offset {
    val corners = listOf(Offset(6f, 9f), Offset(6f, 6f), Offset(9f, 6f), Offset(9f, 9f))
    val a = corners[color.ordinal]
    val b = corners[(color.ordinal + 1) % 4]
    return (a + b + Offset(7.5f, 7.5f)) / 3f
}

/** A short, crisp burst of sparks at [center]: rays that shoot out and fade, and a ring. [t] runs 0 to 1. */
fun DrawScope.drawSparkBurst(center: Offset, unit: Float, t: Float, dye: Color) {
    if (t <= 0f || t >= 1f) return
    val out = 1f - (1f - t) * (1f - t) * (1f - t)
    val fade = 1f - t
    drawCircle(dye.copy(alpha = 0.5f * fade), unit * (0.4f + 1.6f * out), center, style = Stroke(unit * 0.12f * fade + 1f))
    val rays = 14
    for (i in 0 until rays) {
        val angle = i * 2 * PI / rays + 0.2
        val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
        val reach = if (i % 2 == 0) 2.2f else 1.6f
        val from = center + direction * (unit * (0.3f + reach * 0.55f * out))
        val to = center + direction * (unit * (0.3f + reach * out))
        val color = when (i % 3) { 0 -> Gold; 1 -> Spark; else -> dye }
        drawLine(color.copy(alpha = fade), from, to, strokeWidth = unit * 0.11f, cap = StrokeCap.Round)
    }
}

private class Piece(
    val x: Float, val delay: Float, val fall: Float, val sway: Float, val swayRate: Float,
    val spin: Float, val w: Float, val h: Float, val color: Int,
)

/**
 * Confetti over the whole screen in the winners' colours and gold, falling once; [t] runs 0 to 1. A burst of
 * sparks from [from] (a fraction of the size) opens it.
 */
@Composable
fun Confetti(colors: List<Color>, t: () -> Float, from: Offset, modifier: Modifier = Modifier) {
    val palette = remember(colors) { colors + Gold + Spark }
    val pieces = remember {
        val random = Random(11)
        List(72) {
            Piece(
                x = random.nextFloat(), delay = random.nextFloat() * 0.3f, fall = 0.45f + random.nextFloat() * 0.3f,
                sway = 0.01f + random.nextFloat() * 0.03f, swayRate = 2f + random.nextFloat() * 4f,
                spin = 1f + random.nextFloat() * 4f, w = 6f + random.nextFloat() * 5f, h = 3f + random.nextFloat() * 4f,
                color = random.nextInt(1000),
            )
        }
    }
    Canvas(modifier) {
        val now = t()
        if (now >= 1f) return@Canvas
        val scale = 1.dp.toPx()
        drawSparkBurst(Offset(size.width * from.x, size.height * from.y), 26.dp.toPx(), (now * 3.5f).coerceAtMost(1f), palette.first())
        for (p in pieces) {
            val life = (now - p.delay) / p.fall
            if (life <= 0f || life >= 1f) continue
            val y = -0.05f + life * 1.1f
            val x = p.x + p.sway * sin(life * p.swayRate * 2 * PI).toFloat()
            val at = Offset(x * size.width, y * size.height)
            val alpha = if (life > 0.8f) (1f - life) / 0.2f else 1f
            rotate(life * p.spin * 360f, at) {
                drawRect(palette[p.color % palette.size].copy(alpha = alpha), at - Offset(p.w, p.h) * (scale / 2), Size(p.w * scale, p.h * scale))
            }
        }
    }
}

/** A gold cup with a glow in the winner's colour that swells once while [t] runs 0 to 1. */
@Composable
fun Trophy(glow: Color, t: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val c = Offset(w / 2, h * 0.42f)
        val now = t()
        val pulse = sin(PI * now.coerceIn(0f, 1f)).toFloat()
        drawCircle(glow.copy(alpha = 0.18f + 0.22f * pulse), w * (0.42f + 0.08f * pulse), c)
        val cup = Path().apply {
            moveTo(w * 0.28f, h * 0.16f)
            lineTo(w * 0.72f, h * 0.16f)
            cubicTo(w * 0.72f, h * 0.48f, w * 0.6f, h * 0.6f, w * 0.5f, h * 0.6f)
            cubicTo(w * 0.4f, h * 0.6f, w * 0.28f, h * 0.48f, w * 0.28f, h * 0.16f)
            close()
        }
        val line = w * 0.05f
        drawArc(Gold, 90f, 180f, false, Offset(w * 0.16f, h * 0.2f), Size(w * 0.2f, h * 0.22f), style = Stroke(line))
        drawArc(Gold, -90f, 180f, false, Offset(w * 0.64f, h * 0.2f), Size(w * 0.2f, h * 0.22f), style = Stroke(line))
        drawPath(cup, Gold)
        drawRect(Gold, Offset(w * 0.46f, h * 0.58f), Size(w * 0.08f, h * 0.14f))
        drawRect(Gold, Offset(w * 0.34f, h * 0.72f), Size(w * 0.32f, h * 0.08f))
        drawLine(Spark.copy(alpha = 0.8f), Offset(w * 0.38f, h * 0.22f), Offset(w * 0.4f, h * 0.4f), w * 0.035f, StrokeCap.Round)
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
