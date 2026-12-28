package com.ks.ludo.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.ks.ludo.engine.LudoColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws one lifelike token standing on [center], with its contact shadow and the player's own
 * colour-independent symbol. A field is two [radius] wide; upright tokens rise above it.
 *
 * Every figure is built once per board and colour, in units of the radius, and only placed here:
 * a frame builds no gradients or outlines, and no bitmap is kept.
 */
fun DrawScope.drawLifelikeToken(
    color: LudoColor,
    center: Offset,
    radius: Float,
    theme: BoardTheme,
    lift: Float = 0f,
    alpha: Float = 1f,
) {
    val figure = figureOf(theme, color)
    val r = radius * (1f + lift * 0.26f)

    // Light falls from the upper left; a lifted token leaves its shadow behind on the board.
    withTransform({
        translate(center.x + r * (0.16f + lift * 0.28f), center.y + r * (figure.footY + 0.06f + lift * 0.55f))
        scale(r * figure.footWidth * 1.28f, r * figure.footWidth * 0.62f, Offset.Zero)
    }) {
        drawCircle(ShadowBrush, 1f, Offset.Zero, alpha = (1f - lift * 0.45f).coerceIn(0.3f, 1f) * alpha)
    }

    withTransform({
        translate(center.x, center.y - r * lift * 0.72f)
        scale(r, r, Offset.Zero)
    }) {
        for (layer in figure.body) drawPath(layer.path, layer.brush, layer.alpha * alpha, layer.style)
        drawSymbol(color, figure.symbolAt, figure.symbolRadius, theme.colors[color].on.copy(alpha = alpha))
        for (layer in figure.gloss) drawPath(layer.path, layer.brush, layer.alpha * alpha, layer.style)
    }
}

private val ShadowBrush = Brush.radialGradient(
    0f to Color.Black.copy(alpha = 0.55f), 0.55f to Color.Black.copy(alpha = 0.36f), 1f to Color.Transparent,
    center = Offset.Zero, radius = 1f,
)

private class Layer(val path: Path, val brush: Brush, val alpha: Float, val style: DrawStyle)

/** A finished token, in units of its radius around the middle of its field. */
private class Figure(
    val style: TokenStyle,
    val body: List<Layer>,
    val gloss: List<Layer>,
    val symbolAt: Offset,
    val symbolRadius: Float,
    val footY: Float,
    val footWidth: Float,
)

/** Touched only while drawing, on the main thread. A [Dye] belongs to one board and one colour. */
private val figures = HashMap<Dye, Figure>()

private fun figureOf(theme: BoardTheme, color: LudoColor): Figure {
    val dye = theme.colors[color]
    val known = figures[dye]
    if (known != null && known.style == theme.tokenStyle) return known
    return FigureMaker(dye.fill, theme).make().also { figures[dye] = it }
}

private val Brass = Color(0xFFE9B94E)
private val Bark = Color(0xFF7A4A26)
private val Iron = Color(0xFF3A3340)

private class FigureMaker(private val fill: Color, private val theme: BoardTheme) {
    private val body = mutableListOf<Layer>()
    private val gloss = mutableListOf<Layer>()
    private val thread = theme.colors.thread

    fun make(): Figure = when (theme.tokenStyle) {
        TokenStyle.MAP_PIN -> mapPin()
        TokenStyle.DISC -> counter()
        TokenStyle.UPRIGHT_PIN -> pin()
        TokenStyle.BUTTON -> button()
        TokenStyle.DIYA -> diya()
        TokenStyle.BAUBLE -> bauble()
        TokenStyle.ACORN -> acorn()
        TokenStyle.CARVED_STONE -> carvedStone()
        TokenStyle.WATCHTOWER -> watchtower()
        TokenStyle.SHELL -> shell()
        TokenStyle.STAR_PIN -> starPin()
        TokenStyle.BALLOON -> balloon()
        TokenStyle.LADDU -> laddu()
        TokenStyle.ROCKET -> rocket()
        TokenStyle.INLAID_STONE -> inlaidStone()
        TokenStyle.MARBLE -> marble()
        TokenStyle.FLAG_PIN -> flagPin()
        TokenStyle.BOAT -> boat()
        TokenStyle.DHOLAK -> dholak()
        TokenStyle.LANTERN -> lantern()
    }

    private fun figure(symbolY: Float, symbolRadius: Float, footY: Float, footWidth: Float, symbolX: Float = 0f) =
        Figure(theme.tokenStyle, body, gloss, Offset(symbolX, symbolY), symbolRadius, footY, footWidth)

    // ---- Figures ----

    /** The pin of the classic game: white, round at the top, its point on the square, the player's colour in it. */
    private fun mapPin(): Figure {
        val pin = path {
            moveTo(0f, 0.42f)
            cubicTo(-0.24f, -0.2f, -0.86f, -0.5f, -0.86f, -1.12f)
            cubicTo(-0.86f, -1.62f, -0.48f, -1.98f, 0f, -1.98f)
            cubicTo(0.48f, -1.98f, 0.86f, -1.62f, 0.86f, -1.12f)
            cubicTo(0.86f, -0.5f, 0.24f, -0.2f, 0f, 0.42f)
            close()
        }
        rim(pin)
        add(pin, down(-1.98f, 0.42f, Color.White, Color(0xFFD9D6CE)))
        add(oval(0f, -1.12f, 0.62f, 0.62f), ball(0f, -1.12f, 0.62f))
        shine(-0.24f, -1.46f, 0.2f, 0.11f)
        return figure(-1.1f, 0.36f, 0.4f, 0.5f)
    }

    /** A flat round counter with a light ring. */
    private fun counter(): Figure {
        val side = oval(0f, 0.16f, 0.9f, 0.86f)
        val top = oval(0f, -0.06f, 0.9f, 0.86f)
        edge(side + top)
        add(side, solid(darken(fill, 0.45f)))
        add(top, ball(0f, -0.06f, 0.9f))
        add(oval(0f, -0.06f, 0.64f, 0.61f), solid(thread), style = line(0.12f))
        gloss(arc(0f, -0.06f, 0.78f, 200f, 60f), Color.White, 0.7f, line(0.08f))
        return figure(-0.06f, 0.36f, 0.3f, 0.95f)
    }

    /** A turned playing piece: ball head, collar, flared body, broad foot. */
    private fun pin(): Figure {
        val foot = oval(0f, 0.22f, 0.8f, 0.33f)
        val skirt = path {
            moveTo(-0.72f, 0.16f)
            cubicTo(-0.5f, -0.1f, -0.36f, -0.4f, -0.34f, -0.8f)
            lineTo(0.34f, -0.8f)
            cubicTo(0.36f, -0.4f, 0.5f, -0.1f, 0.72f, 0.16f)
            close()
        }
        val collar = oval(0f, -0.74f, 0.5f, 0.15f)
        val head = oval(0f, -1.36f, 0.74f, 0.74f)
        edge(foot + skirt + collar + head)
        add(foot, across(0.8f, dark = 0.16f))
        add(oval(0f, 0.12f, 0.7f, 0.25f), across(0.7f))
        add(skirt, across(0.6f))
        add(collar, across(0.5f, light = 0.2f))
        add(head, ball(0f, -1.36f, 0.74f))
        shine(-0.28f, -1.78f, 0.24f, 0.13f)
        gloss(path { moveTo(-0.3f, -0.5f); quadraticTo(-0.34f, -0.15f, -0.5f, 0.06f) }, Color.White, 0.5f, line(0.09f))
        return figure(-1.32f, 0.44f, 0.24f, 0.8f)
    }

    /** A sewing button: thick domed edge, sunk face, four holes and two threads. */
    private fun button(): Figure {
        val side = oval(0f, 0.12f, 0.92f, 0.9f)
        val top = oval(0f, -0.08f, 0.92f, 0.9f)
        edge(side + top)
        add(side, solid(darken(fill, 0.42f)))
        add(top, ball(0f, -0.08f, 0.92f))
        add(oval(0f, -0.08f, 0.68f, 0.66f), down(-0.74f, 0.58f, darken(fill, 0.3f), lighten(fill, 0.1f)))
        add(path { for (x in listOf(-0.36f, 0.36f)) for (y in listOf(-0.44f, 0.28f)) addOval(Rect(Offset(x, y), 0.17f)) }, solid(darken(fill, 0.72f)))
        // Drawn tight from hole to hole.
        add(path { for (y in listOf(-0.49f, 0.33f)) { moveTo(-0.34f, y); lineTo(0.34f, y) } }, solid(thread), style = line(0.12f))
        gloss(arc(0f, -0.08f, 0.8f, 200f, 65f), Color.White, 0.7f, line(0.1f))
        return figure(-0.08f, 0.3f, 0.3f, 0.95f)
    }

    /** A clay lamp with oil and one small flame. */
    private fun diya(): Figure {
        val bowl = path {
            moveTo(-1f, -0.42f)
            cubicTo(-0.9f, 0.2f, -0.5f, 0.55f, -0.36f, 0.6f)
            lineTo(0.36f, 0.6f)
            cubicTo(0.5f, 0.55f, 0.9f, 0.2f, 1f, -0.42f)
            close()
        }
        val rim = oval(0f, -0.42f, 1f, 0.3f)
        val flame = path {
            moveTo(0f, -1.95f)
            cubicTo(0.1f, -1.5f, 0.42f, -1.25f, 0.36f, -0.85f)
            cubicTo(0.3f, -0.42f, -0.3f, -0.42f, -0.36f, -0.85f)
            cubicTo(-0.4f, -1.2f, -0.06f, -1.4f, 0f, -1.95f)
            close()
        }
        edge(bowl + rim + flame)
        add(bowl, across(1f))
        add(rim, solid(lighten(fill, 0.35f)))
        add(oval(0f, -0.4f, 0.82f, 0.2f), solid(darken(fill, 0.62f)))
        add(flame, down(-1.95f, -0.5f, Color(0xFFFF8A1E), Color(0xFFFFC93A)))
        add(path {
            moveTo(0f, -1.4f)
            cubicTo(0.2f, -1.05f, 0.24f, -0.62f, 0f, -0.6f)
            cubicTo(-0.24f, -0.62f, -0.2f, -1.05f, 0f, -1.4f)
            close()
        }, solid(Color(0xFFFFF6CF)))
        gloss(path { moveTo(-0.8f, -0.1f); quadraticTo(-0.68f, 0.2f, -0.5f, 0.36f) }, Color.White, 0.55f, line(0.1f))
        return figure(0.18f, 0.34f, 0.46f, 0.75f)
    }

    /** A glass ball for the tree: cap, loop and two bands. */
    private fun bauble(): Figure {
        val glass = oval(0f, -0.14f, 0.88f, 0.88f)
        val cap = box(-0.27f, -1.24f, 0.27f, -0.92f)
        val loop = oval(0f, -1.4f, 0.17f, 0.17f)
        add(loop, solid(theme.colors.ink), style = line(0.22f))
        add(loop, solid(Brass), style = line(0.11f))
        edge(glass + cap)
        add(cap, acrossOf(Brass, 0.27f))
        add(glass, ball(0f, -0.14f, 0.88f))
        val bands = path {
            moveTo(-0.72f, -0.62f); quadraticTo(0f, -0.4f, 0.72f, -0.62f)
            moveTo(-0.72f, 0.34f); quadraticTo(0f, 0.62f, 0.72f, 0.34f)
        }
        add(bands, solid(thread), 0.95f, Stroke(0.12f))
        shine(-0.42f, -0.4f, 0.13f, 0.22f)
        return figure(-0.05f, 0.4f, 0.5f, 0.72f)
    }

    /** An acorn: dyed nut, woody cup, stalk. */
    private fun acorn(): Figure {
        val nut = path {
            moveTo(-0.76f, -0.72f)
            cubicTo(-0.86f, 0f, -0.44f, 0.42f, 0f, 0.68f)
            cubicTo(0.44f, 0.42f, 0.86f, 0f, 0.76f, -0.72f)
            close()
        }
        val cup = path {
            moveTo(-0.92f, -0.62f)
            cubicTo(-0.94f, -1.2f, -0.45f, -1.42f, 0f, -1.42f)
            cubicTo(0.45f, -1.42f, 0.94f, -1.2f, 0.92f, -0.62f)
            quadraticTo(0f, -0.4f, -0.92f, -0.62f)
            close()
        }
        val stalk = poly(-0.1f, -1.36f, 0.02f, -1.78f, 0.24f, -1.72f, 0.12f, -1.36f)
        edge(nut + cup + stalk)
        add(stalk, solid(darken(Bark, 0.25f)))
        add(nut, ball(0f, -0.2f, 0.84f))
        add(cup, acrossOf(Bark, 0.92f))
        add(path {
            for (x in listOf(-0.62f, -0.2f, 0.22f)) { moveTo(x, -1.2f); lineTo(x + 0.42f, -0.66f); moveTo(-x, -1.2f); lineTo(-x - 0.42f, -0.66f) }
        }, solid(darken(Bark, 0.45f)), 0.7f, line(0.06f))
        shine(-0.5f, -0.24f, 0.1f, 0.22f)
        return figure(-0.08f, 0.38f, 0.5f, 0.6f)
    }

    /** A carved pillar: broad head and foot, bevelled shaft. */
    private fun carvedStone(): Figure {
        val shaft = box(-0.62f, -1.36f, 0.62f, 0.2f)
        val head = path {
            moveTo(-0.92f, -1.86f); lineTo(0.92f, -1.86f); lineTo(0.92f, -1.56f)
            quadraticTo(0.86f, -1.26f, 0.56f, -1.2f); lineTo(-0.56f, -1.2f)
            quadraticTo(-0.86f, -1.26f, -0.92f, -1.56f)
            close()
        }
        val foot = poly(-0.62f, 0.02f, 0.62f, 0.02f, 0.94f, 0.3f, 0.94f, 0.56f, -0.94f, 0.56f, -0.94f, 0.3f)
        edge(shaft + head + foot)
        add(shaft, solid(fill))
        // Bevels: lit on the left, in shade on the right.
        add(box(-0.62f, -1.24f, -0.44f, 0.04f), solid(lighten(fill, 0.4f)))
        add(box(0.44f, -1.24f, 0.62f, 0.04f), solid(darken(fill, 0.4f)))
        add(head, across(0.92f))
        add(foot, across(0.94f, dark = 0.12f))
        add(path { moveTo(-0.92f, -1.58f); lineTo(0.92f, -1.58f); moveTo(-0.92f, 0.31f); lineTo(0.92f, 0.31f) }, solid(thread), 0.8f, Stroke(0.09f))
        return figure(-0.58f, 0.42f, 0.36f, 0.94f)
    }

    /** A round watchtower with battlements and a gate. */
    private fun watchtower(): Figure {
        val shaft = path {
            moveTo(-0.6f, -1.1f); lineTo(0.6f, -1.1f); lineTo(0.78f, 0.36f)
            quadraticTo(0f, 0.74f, -0.78f, 0.36f)
            close()
        }
        val crown = path {
            moveTo(-0.86f, -1.86f); lineTo(-0.46f, -1.86f); lineTo(-0.46f, -1.6f); lineTo(-0.2f, -1.6f); lineTo(-0.2f, -1.86f)
            lineTo(0.2f, -1.86f); lineTo(0.2f, -1.6f); lineTo(0.46f, -1.6f); lineTo(0.46f, -1.86f); lineTo(0.86f, -1.86f)
            lineTo(0.86f, -1.24f); lineTo(0.6f, -0.96f); quadraticTo(0f, -0.82f, -0.6f, -0.96f); lineTo(-0.86f, -1.24f)
            close()
        }
        edge(shaft + crown)
        add(shaft, across(0.76f))
        add(path {
            moveTo(-0.26f, 0.56f); lineTo(-0.26f, 0.3f); cubicTo(-0.26f, 0f, 0.26f, 0f, 0.26f, 0.3f); lineTo(0.26f, 0.56f); close()
        }, solid(darken(fill, 0.7f)))
        add(crown, across(0.86f, light = 0.5f))
        add(path { moveTo(-0.84f, -1.26f); quadraticTo(0f, -1.1f, 0.84f, -1.26f) }, solid(thread), 0.9f, Stroke(0.1f))
        gloss(path { moveTo(-0.44f, -0.72f); lineTo(-0.54f, 0.2f) }, Color.White, 0.4f, line(0.1f))
        return figure(-0.46f, 0.38f, 0.36f, 0.84f)
    }

    /** A fan shell with ribs. */
    private fun shell(): Figure {
        val hinge = Offset(0f, 0.5f)
        val fan = path {
            moveTo(-0.24f, 0.52f)
            val start = shellRim(0f, 1f)
            lineTo(start.x, start.y)
            for (i in 0 until 7) {
                val mid = shellRim(i + 0.5f, 1.2f)
                val end = shellRim(i + 1f, 1f)
                quadraticTo(mid.x, mid.y, end.x, end.y)
            }
            lineTo(0.24f, 0.52f)
            close()
        }
        val ears = poly(-0.46f, 0.3f, 0.46f, 0.3f, 0.36f, 0.64f, -0.36f, 0.64f)
        edge(fan + ears)
        add(ears, solid(darken(fill, 0.3f)))
        add(fan, Brush.radialGradient(
            0f to darken(fill, 0.3f), 0.5f to fill, 0.82f to lighten(fill, 0.2f), 1f to lighten(fill, 0.6f),
            center = hinge, radius = 1.72f,
        ))
        add(path {
            for (i in 1 until 7) { val end = shellRim(i.toFloat(), 0.98f); moveTo(end.x * 0.2f, 0.36f); lineTo(end.x, end.y) }
        }, solid(darken(fill, 0.45f)), 0.75f, line(0.07f))
        // A quiet patch, so the symbol is not lost among the ribs.
        add(oval(0f, -0.38f, 0.5f, 0.5f), ball(0f, -0.38f, 0.5f))
        shine(-0.6f, -0.72f, 0.1f, 0.16f)
        return figure(-0.38f, 0.37f, 0.42f, 0.8f)
    }

    private fun shellRim(step: Float, reach: Float): Offset {
        val turn = PI * (1.06 + 0.88 * step / 7)
        return Offset((cos(turn) * 0.96 * reach).toFloat(), (-0.12 + sin(turn) * reach).toFloat())
    }

    /** A plump star on a short stem. */
    private fun starPin(): Figure {
        val middle = Offset(0f, -0.98f)
        val foot = oval(0f, 0.3f, 0.62f, 0.26f)
        val stem = box(-0.14f, -0.4f, 0.14f, 0.3f)
        val points = List(10) { i ->
            val reach = if (i % 2 == 0) 1.08f else 0.62f
            val turn = PI * i / 5
            middle + Offset((sin(turn) * reach).toFloat(), (-cos(turn) * reach).toFloat())
        }
        // Rounded points: a little way along each side, a curve over the tip.
        val star = path {
            for (i in points.indices) {
                val here = points[i]
                val before = here + (points[(i + 9) % 10] - here) * 0.24f
                val after = here + (points[(i + 1) % 10] - here) * 0.24f
                if (i == 0) moveTo(before.x, before.y) else lineTo(before.x, before.y)
                quadraticTo(here.x, here.y, after.x, after.y)
            }
            close()
        }
        edge(foot + stem + star)
        add(foot, across(0.62f, dark = 0.2f))
        add(stem, acrossOf(Brass, 0.14f))
        add(star, ball(0f, -0.98f, 1f))
        // The shaded side of every arm.
        add(path {
            for (i in 0 until 10 step 2) {
                val inner = points[i + 1]
                val tip = points[i] + (middle - points[i]) * 0.1f
                moveTo(middle.x, middle.y); lineTo(tip.x, tip.y); lineTo(inner.x, inner.y); close()
            }
        }, solid(darken(fill, 0.5f)), 0.32f)
        shine(-0.16f, -1.66f, 0.07f, 0.16f)
        return figure(-0.94f, 0.4f, 0.32f, 0.66f)
    }

    /** A fairground balloon, tied to a small weight on its field. */
    private fun balloon(): Figure {
        val skin = path {
            moveTo(0f, -2.06f)
            cubicTo(0.62f, -2.06f, 0.88f, -1.62f, 0.86f, -1.16f)
            cubicTo(0.84f, -0.7f, 0.4f, -0.3f, 0f, -0.2f)
            cubicTo(-0.4f, -0.3f, -0.84f, -0.7f, -0.86f, -1.16f)
            cubicTo(-0.88f, -1.62f, -0.62f, -2.06f, 0f, -2.06f)
            close()
        }
        val knot = poly(0f, -0.28f, 0.2f, -0.02f, -0.2f, -0.02f)
        val weight = oval(0f, 0.4f, 0.4f, 0.2f)
        add(path { moveTo(0f, -0.04f); quadraticTo(0.16f, 0.12f, 0f, 0.36f) }, solid(theme.colors.ink), style = line(0.12f))
        edge(skin + knot)
        edge(weight)
        add(weight, across(0.4f, dark = 0.1f))
        add(knot, solid(darken(fill, 0.3f)))
        add(skin, ball(0f, -1.2f, 0.94f))
        shine(-0.42f, -1.58f, 0.13f, 0.24f)
        gloss(path { moveTo(0.62f, -0.92f); quadraticTo(0.5f, -0.66f, 0.28f, -0.52f) }, Color.White, 0.4f, line(0.08f))
        return figure(-1.14f, 0.44f, 0.42f, 0.55f)
    }

    /** A laddu of small pearls in a low paper cup. */
    private fun laddu(): Figure {
        val sweet = oval(0f, -0.4f, 0.9f, 0.88f)
        val cup = path {
            moveTo(-0.86f, 0.14f)
            for (i in 0 until 6) {
                val x = -0.86f + i * 1.72f / 6
                quadraticTo(x + 0.143f, 0.34f, x + 0.287f, 0.14f)
            }
            lineTo(0.6f, 0.58f); quadraticTo(0f, 0.7f, -0.6f, 0.58f)
            close()
        }
        edge(sweet + cup)
        add(sweet, ball(0f, -0.4f, 0.9f))
        val pearls = listOf(-0.56f to -0.72f, -0.3f to -1f, 0.06f to -1.08f, 0.38f to -0.94f, 0.62f to -0.66f, -0.68f to -0.38f, 0.7f to -0.32f, -0.54f to -0.04f, 0.56f to 0f)
        add(path { for ((x, y) in pearls) addOval(Rect(Offset(x + 0.03f, y + 0.04f), 0.13f)) }, solid(darken(fill, 0.4f)), 0.8f)
        add(path { for ((x, y) in pearls) addOval(Rect(Offset(x, y), 0.11f)) }, solid(lighten(fill, 0.4f)))
        add(cup, acrossOf(Color(0xFFF3E2C0), 0.86f))
        add(path { for (i in -2..2) { moveTo(i * 0.287f, 0.26f); lineTo(i * 0.21f, 0.58f) } }, solid(Color(0xFF9A7440)), 0.7f, line(0.06f))
        return figure(-0.42f, 0.42f, 0.48f, 0.74f)
    }

    /** A small rocket ship, standing on its fins. */
    private fun rocket(): Figure {
        val hull = path {
            moveTo(0f, -2.14f)
            cubicTo(0.5f, -1.72f, 0.66f, -1.1f, 0.6f, -0.6f)
            quadraticTo(0.56f, -0.1f, 0.38f, 0.24f)
            lineTo(-0.38f, 0.24f)
            quadraticTo(-0.56f, -0.1f, -0.6f, -0.6f)
            cubicTo(-0.66f, -1.1f, -0.5f, -1.72f, 0f, -2.14f)
            close()
        }
        val fins = path {
            moveTo(-0.54f, -0.5f); quadraticTo(-1f, -0.16f, -0.96f, 0.5f); lineTo(-0.38f, 0.16f); close()
            moveTo(0.54f, -0.5f); quadraticTo(1f, -0.16f, 0.96f, 0.5f); lineTo(0.38f, 0.16f); close()
        }
        val nozzle = poly(-0.3f, 0.2f, 0.3f, 0.2f, 0.4f, 0.5f, -0.4f, 0.5f)
        edge(hull + fins + nozzle)
        add(fins, acrossOf(darken(fill, 0.22f), 0.96f))
        add(nozzle, acrossOf(Color(0xFF8C99A8), 0.4f))
        add(hull, across(0.62f))
        add(path {
            moveTo(0f, -2.14f)
            cubicTo(0.26f, -1.92f, 0.42f, -1.7f, 0.5f, -1.5f)
            quadraticTo(0f, -1.34f, -0.5f, -1.5f)
            cubicTo(-0.42f, -1.7f, -0.26f, -1.92f, 0f, -2.14f)
            close()
        }, acrossOf(thread, 0.5f))
        add(path { moveTo(-0.55f, -0.14f); quadraticTo(0f, 0.06f, 0.55f, -0.14f) }, solid(thread), 0.9f, Stroke(0.09f))
        gloss(path { moveTo(-0.44f, -1.2f); quadraticTo(-0.5f, -0.8f, -0.42f, -0.4f) }, Color.White, 0.6f, line(0.1f))
        return figure(-0.76f, 0.4f, 0.42f, 0.8f)
    }

    /** A thick round of white marble, its dyed face inlaid with petals. */
    private fun inlaidStone(): Figure {
        val white = Color(0xFFF4F1EA)
        val side = oval(0f, 0.18f, 0.94f, 0.86f)
        val top = oval(0f, -0.12f, 0.94f, 0.86f)
        rim(side + top)
        add(side, acrossOf(Color(0xFFC9C6BE), 0.94f))
        add(top, solid(white))
        add(oval(0f, -0.12f, 0.82f, 0.75f), ball(0f, -0.12f, 0.86f))
        add(path {
            for (i in 0 until 8) {
                val turn = PI * (i + 0.5) / 4
                fun at(reach: Double, bend: Double) = Offset((sin(turn + bend) * reach).toFloat(), (-0.12 - cos(turn + bend) * reach * 0.915).toFloat())
                val near = at(0.46, 0.0)
                val left = at(0.6, -0.26)
                val far = at(0.76, 0.0)
                val right = at(0.6, 0.26)
                moveTo(near.x, near.y); quadraticTo(left.x, left.y, far.x, far.y); quadraticTo(right.x, right.y, near.x, near.y); close()
            }
        }, solid(white))
        gloss(arc(0f, -0.12f, 0.88f, 200f, 60f), Color.White, 0.9f, line(0.07f))
        return figure(-0.12f, 0.36f, 0.36f, 0.95f)
    }

    /** A glass marble: a ribbon twisted inside, light gathered at the bottom. */
    private fun marble(): Figure {
        val glass = oval(0f, -0.12f, 0.92f, 0.92f)
        rim(glass)
        add(glass, ball(0f, -0.12f, 0.92f))
        add(path {
            moveTo(-0.84f, 0.1f)
            cubicTo(-0.5f, -0.62f, 0.1f, -0.92f, 0.62f, -0.74f)
            cubicTo(0.2f, -0.72f, -0.36f, -0.36f, -0.6f, 0.44f)
            close()
            moveTo(0.86f, -0.3f)
            cubicTo(0.66f, 0.3f, 0.1f, 0.72f, -0.44f, 0.62f)
            cubicTo(0f, 0.52f, 0.46f, 0.2f, 0.66f, -0.6f)
            close()
        }, solid(lighten(fill, 0.72f)), 0.85f)
        add(oval(0f, -0.12f, 0.5f, 0.5f), ball(0f, -0.12f, 0.6f), 0.92f)
        gloss(arc(0f, -0.12f, 0.78f, 25f, 65f), Color.White, 0.6f, line(0.1f))
        shine(-0.4f, -0.58f, 0.24f, 0.15f, 0.95f)
        return figure(-0.12f, 0.38f, 0.5f, 0.74f)
    }

    /** A tall prayer flag on a pole, set in a round stone. */
    private fun flagPin(): Figure {
        val stone = path { moveTo(-0.7f, 0.42f); cubicTo(-0.62f, -0.12f, 0.62f, -0.12f, 0.7f, 0.42f); quadraticTo(0f, 0.7f, -0.7f, 0.42f); close() }
        val pole = box(-0.09f, -2.1f, 0.09f, 0.2f) + oval(0f, -2.08f, 0.17f, 0.17f)
        val flag = path {
            moveTo(-0.8f, -1.82f)
            quadraticTo(-0.4f, -1.94f, 0f, -1.82f)
            quadraticTo(0.4f, -1.7f, 0.8f, -1.82f)
            quadraticTo(0.7f, -1.1f, 0.82f, -0.3f)
            lineTo(0.42f, -0.46f); lineTo(0f, -0.2f); lineTo(-0.42f, -0.46f); lineTo(-0.8f, -0.24f)
            quadraticTo(-0.7f, -1.1f, -0.8f, -1.82f)
            close()
        }
        edge(stone + pole + flag)
        add(stone, acrossOf(Color(0xFF9AA6B1), 0.7f))
        add(pole, acrossOf(Bark, 0.12f))
        // Folds of the cloth.
        add(flag, Brush.horizontalGradient(
            0f to lighten(fill, 0.14f), 0.22f to lighten(fill, 0.36f), 0.42f to fill, 0.62f to darken(fill, 0.06f), 0.8f to lighten(fill, 0.16f), 1f to darken(fill, 0.34f),
            startX = -0.82f, endX = 0.82f,
        ))
        add(path {
            moveTo(-0.72f, -1.62f); quadraticTo(-0.4f, -1.74f, 0f, -1.62f); quadraticTo(0.4f, -1.5f, 0.73f, -1.62f)
            moveTo(-0.7f, -0.62f); quadraticTo(-0.4f, -0.72f, 0f, -0.6f); quadraticTo(0.4f, -0.5f, 0.72f, -0.62f)
        }, solid(thread), 0.85f, line(0.07f))
        return figure(-1.1f, 0.42f, 0.38f, 0.74f)
    }

    /** A sailing boat: dyed hull and one full dyed sail. */
    private fun boat(): Figure {
        val hull = path {
            moveTo(-1f, -0.14f)
            quadraticTo(0f, 0.12f, 1.02f, -0.2f)
            quadraticTo(0.86f, 0.42f, 0.5f, 0.58f)
            lineTo(-0.52f, 0.58f)
            quadraticTo(-0.88f, 0.4f, -1f, -0.14f)
            close()
        }
        val mast = box(-0.08f, -2.06f, 0.08f, 0.1f)
        val sail = path {
            moveTo(-0.66f, -1.8f)
            quadraticTo(0f, -1.94f, 0.62f, -1.8f)
            cubicTo(1f, -1.3f, 0.96f, -0.72f, 0.74f, -0.24f)
            quadraticTo(0f, -0.4f, -0.8f, -0.2f)
            cubicTo(-0.56f, -0.8f, -0.52f, -1.3f, -0.66f, -1.8f)
            close()
        }
        edge(hull + mast + sail)
        add(mast, solid(Bark))
        add(sail, across(0.9f, light = 0.42f))
        add(path {
            moveTo(-0.58f, -1.56f); quadraticTo(0.06f, -1.7f, 0.76f, -1.56f)
            moveTo(-0.66f, -0.5f); quadraticTo(0.06f, -0.66f, 0.84f, -0.52f)
        }, solid(thread), 0.85f, Stroke(0.08f))
        add(hull, acrossOf(darken(fill, 0.22f), 1f))
        add(path { moveTo(-0.95f, 0.02f); quadraticTo(0f, 0.28f, 0.97f, -0.04f) }, solid(thread), style = Stroke(0.12f))
        return figure(-1.08f, 0.4f, 0.44f, 0.9f)
    }

    /** A dholak lying on its side: dyed barrel, laced cords, one skin to be seen. */
    private fun dholak(): Figure {
        val barrel = path {
            moveTo(-0.72f, -0.78f)
            quadraticTo(0.1f, -1.12f, 0.8f, -0.68f)
            quadraticTo(1.1f, -0.12f, 0.8f, 0.44f)
            quadraticTo(0.1f, 0.88f, -0.72f, 0.54f)
            close()
        }
        val skin = oval(-0.72f, -0.12f, 0.3f, 0.66f)
        edge(barrel + skin)
        add(barrel, Brush.verticalGradient(
            0f to lighten(fill, 0.1f), 0.24f to lighten(fill, 0.42f), 0.5f to fill, 1f to darken(fill, 0.46f),
            startY = -0.98f, endY = 0.7f,
        ))
        // The lacing runs zigzag above and below the symbol.
        add(path {
            moveTo(-0.48f, -0.74f); lineTo(-0.2f, -0.5f); lineTo(0.12f, -0.92f); lineTo(0.42f, -0.5f); lineTo(0.76f, -0.66f)
            moveTo(-0.48f, 0.5f); lineTo(-0.2f, 0.28f); lineTo(0.12f, 0.68f); lineTo(0.42f, 0.28f); lineTo(0.76f, 0.42f)
        }, solid(thread), style = line(0.09f))
        add(path { moveTo(0.78f, -0.68f); quadraticTo(1.02f, -0.12f, 0.78f, 0.44f) }, solid(Brass), style = line(0.15f))
        add(skin, solid(Brass))
        add(oval(-0.73f, -0.12f, 0.21f, 0.53f), solid(Color(0xFFF8E9CC)))
        add(oval(-0.74f, -0.12f, 0.1f, 0.25f), solid(Iron))
        return figure(-0.12f, 0.36f, 0.46f, 0.9f, symbolX = 0.14f)
    }

    /** A lantern set down on its field: iron roof and foot, dyed glass lit from within. */
    private fun lantern(): Figure {
        val glass = path {
            moveTo(-0.52f, -1.3f)
            cubicTo(-0.98f, -0.9f, -0.98f, -0.2f, -0.56f, 0.2f)
            lineTo(0.56f, 0.2f)
            cubicTo(0.98f, -0.2f, 0.98f, -0.9f, 0.52f, -1.3f)
            close()
        }
        val roof = path {
            moveTo(-0.74f, -1.24f); quadraticTo(-0.3f, -1.4f, -0.16f, -1.76f)
            lineTo(0.16f, -1.76f); quadraticTo(0.3f, -1.4f, 0.74f, -1.24f)
            close()
        }
        val foot = poly(-0.62f, 0.16f, 0.62f, 0.16f, 0.78f, 0.52f, -0.78f, 0.52f)
        val ring = oval(0f, -1.92f, 0.17f, 0.17f)
        add(ring, solid(thread), style = line(0.26f))
        add(ring, solid(Iron), style = line(0.12f))
        edge(glass + roof + foot)
        add(glass, Brush.radialGradient(
            0f to lighten(fill, 0.3f), 0.45f to fill, 0.72f to fill, 1f to darken(fill, 0.4f),
            center = Offset(0f, -0.55f), radius = 1f,
        ))
        add(roof, acrossOf(Iron, 0.74f))
        add(foot, acrossOf(Iron, 0.78f))
        add(path { moveTo(-0.7f, -1.22f); lineTo(0.7f, -1.22f); moveTo(-0.6f, 0.2f); lineTo(0.6f, 0.2f) }, solid(Brass), style = line(0.1f))
        shine(-0.6f, -0.76f, 0.07f, 0.2f)
        return figure(-0.54f, 0.42f, 0.38f, 0.78f)
    }

    // ---- Material ----

    private fun add(path: Path, brush: Brush, alpha: Float = 1f, style: DrawStyle = Fill) {
        body += Layer(path, brush, alpha, style)
    }

    private fun gloss(path: Path, color: Color, alpha: Float, style: DrawStyle = Fill) {
        gloss += Layer(path, solid(color), alpha, style)
    }

    private fun shine(x: Float, y: Float, rx: Float, ry: Float, alpha: Float = 0.75f) = gloss(oval(x, y, rx, ry), Color.White, alpha)

    /** A dark line and inside it a light one, so a token stands out on every field, its own colour's too. */
    private fun edge(outline: Path) {
        add(outline, solid(theme.colors.ink), 0.9f, line(0.3f))
        add(outline, solid(thread), style = line(0.17f))
    }

    /** Only the dark line, for tokens with a light edge of their own. */
    private fun rim(outline: Path) = add(outline, solid(theme.colors.ink), 0.9f, line(0.16f))

    private fun across(half: Float, light: Float = 0.36f, dark: Float = 0f) = acrossOf(darken(fill, dark), half, light)

    /** Light across something round and upright. */
    private fun acrossOf(color: Color, half: Float, light: Float = 0.36f) = Brush.horizontalGradient(
        0f to lighten(color, light * 0.3f), 0.26f to lighten(color, light), 0.55f to color, 1f to darken(color, 0.42f),
        startX = -half, endX = half,
    )

    private fun ball(x: Float, y: Float, r: Float) = Brush.radialGradient(
        0f to lighten(fill, 0.5f), 0.42f to lighten(fill, 0.04f), 0.68f to darken(fill, 0.08f), 1f to darken(fill, 0.46f),
        center = Offset(x - r * 0.36f, y - r * 0.42f), radius = r * 1.58f,
    )

    private fun down(top: Float, bottom: Float, from: Color, to: Color) = Brush.verticalGradient(listOf(from, to), top, bottom)
}

private fun solid(color: Color): Brush = SolidColor(color)
private fun line(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
private inline fun path(draw: Path.() -> Unit) = Path().apply(draw)
private fun oval(x: Float, y: Float, rx: Float, ry: Float) = path { addOval(Rect(x - rx, y - ry, x + rx, y + ry)) }
private fun box(left: Float, top: Float, right: Float, bottom: Float) = path { addRect(Rect(left, top, right, bottom)) }
private fun arc(x: Float, y: Float, r: Float, from: Float, sweep: Float) = path { addArc(Rect(Offset(x, y), r), from, sweep) }
private fun poly(vararg xy: Float) = path {
    moveTo(xy[0], xy[1])
    for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
    close()
}
private operator fun Path.plus(other: Path): Path = Path.combine(PathOperation.Union, this, other)
