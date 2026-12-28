package com.ks.ludo.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withRotation
import androidx.core.graphics.withTranslation
import com.ks.ludo.engine.Board
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Position
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * How a board is built. The squares lie in the same places on every board, because the rules need them there;
 * the homes, the look of the path, the middle and the outline are each board's own.
 *
 * [home] is the round part of a home that lights up on a turn, in squares; null when the home is a square.
 * [inwards] moves the four resting places towards the middle, for homes with a corner missing.
 */
enum class BoardLayout(val home: Float? = null, val inwards: Float = 0f) {
    /** Four square homes in a frame, with each theme's own material and ornaments ([bakeBoardBitmap]). */
    FRAME,
    CLASSIC, PACHISI(home = 2.45f), GARDEN(home = 2.6f), METRO(home = 2f), CHAKRA(home = 1.9f, inwards = 0.62f),
    FORTS, NIGHT(home = 2.05f), NOTEBOOK, HOLI(home = 2.35f),
}

/** One square of the path or of a home column. */
private class Square(val x: Float, val y: Float, val color: LudoColor?, val start: Boolean, val star: Boolean) {
    val cx get() = x + 0.5f
    val cy get() = y + 0.5f
}

private val SQUARES: List<Square> = Board.trackCells.mapIndexed { index, cell ->
    val start = LudoColor.entries.find { it.startSquare == index }
    Square(cell.column.toFloat(), cell.row.toFloat(), start, start != null, start == null && index in Board.safeSquares)
} + LudoColor.entries.flatMap { color ->
    (Position.COLUMN until Position.HOME).map { at -> Board.cell(color, at).let { Square(it.column.toFloat(), it.row.toFloat(), color, start = false, star = false) } }
}

/** Draws a board that is not a [BoardLayout.FRAME]. What is outside its outline stays clear, so the table shows. */
internal fun bakeShapedBoard(theme: BoardTheme, sizePx: Int): Bitmap {
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    val pad = sizePx * FRAME_INSET_FRACTION
    val unit = (sizePx - pad * 2f) / Board.SIZE
    canvas.translate(pad, pad)
    canvas.scale(unit, unit)
    with(Cutter(canvas, theme)) {
        when (theme.layout) {
            BoardLayout.FRAME -> error("drawn by bakeBoardBitmap")
            BoardLayout.CLASSIC -> classic()
            BoardLayout.PACHISI -> pachisi()
            BoardLayout.GARDEN -> garden()
            BoardLayout.METRO -> metro()
            BoardLayout.CHAKRA -> chakra()
            BoardLayout.FORTS -> forts()
            BoardLayout.NIGHT -> night()
            BoardLayout.NOTEBOOK -> notebook()
            BoardLayout.HOLI -> holi()
        }
    }
    return bitmap
}

/** Plain shapes in squares of the board: (0, 0) is its top left corner, (15, 15) the bottom right one. */
private class Cutter(private val c: Canvas, theme: BoardTheme) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val dyes = LudoColor.entries.map { theme.colors[it].fill.toArgb() }
    private val cell = theme.colors.cell.toArgb()
    private val ink = theme.colors.ink.toArgb()
    private val mark = theme.colors.mark.toArgb()
    private val thread = theme.colors.thread.toArgb()
    private val rim = theme.boardRim.toArgb()
    private val gold = theme.cornerOrnament.toArgb()

    private fun dye(color: LudoColor) = dyes[color.ordinal]

    // ---- Shapes ----

    private fun box(x: Float, y: Float, w: Float, h: Float, round: Float, color: Int) {
        fill.color = color
        c.drawRoundRect(x, y, x + w, y + h, round, round, fill)
    }

    private fun frame(x: Float, y: Float, w: Float, h: Float, round: Float, color: Int, line: Float) =
        c.drawRoundRect(x, y, x + w, y + h, round, round, ready(color, line))

    private fun ready(color: Int, line: Float): Paint = pen.apply {
        this.color = color
        strokeWidth = line
    }

    private fun disc(x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        c.drawCircle(x, y, r, fill)
    }

    private fun ring(x: Float, y: Float, r: Float, color: Int, line: Float) = c.drawCircle(x, y, r, ready(color, line))

    private fun line(x: Float, y: Float, x2: Float, y2: Float, color: Int, line: Float) = c.drawLine(x, y, x2, y2, ready(color, line))

    private fun paint(shape: Path, color: Int) {
        fill.color = color
        c.drawPath(shape, fill)
    }

    private fun trace(shape: Path, color: Int, line: Float) = c.drawPath(shape, ready(color, line))

    private fun shape(vararg xy: Float): Path = path.apply {
        rewind()
        moveTo(xy[0], xy[1])
        for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
        close()
    }

    private fun drawn(svg: String): Path = PathParser().parsePathString(svg).toPath().asAndroidPath()

    private fun star(x: Float, y: Float, r: Float, points: Int, inner: Float): Path {
        val xy = FloatArray(points * 4)
        for (i in 0 until points * 2) {
            val far = if (i % 2 == 0) r else r * inner
            val at = -PI / 2 + i * PI / points
            xy[i * 2] = x + far * cos(at).toFloat()
            xy[i * 2 + 1] = y + far * sin(at).toFloat()
        }
        return shape(*xy)
    }

    /** [count] petals around a point; [wide] is half a petal's width, as a part of [r]. */
    private fun petals(x: Float, y: Float, r: Float, count: Int, color: Int, wide: Float = 0.36f, turn: Float = 0f, line: Float = 0f) {
        val brush = if (line > 0f) ready(color, line) else fill.apply { this.color = color }
        for (i in 0 until count) c.withRotation(i * 360f / count + turn, x, y) { drawOval(x + r * 0.1f, y - r * wide, x + r, y + r * wide, brush) }
    }

    /** Draws the same thing for each colour, turned to its side of the middle; it is drawn pointing right. */
    private inline fun aroundTheMiddle(draw: (LudoColor) -> Unit) {
        for (color in LudoColor.entries) c.withRotation(180f + 90f * color.ordinal, 7.5f, 7.5f) { draw(color) }
    }

    private inline fun eachHome(draw: (LudoColor, Float, Float) -> Unit) {
        for (color in LudoColor.entries) yards.getValue(color).let { draw(color, it.x, it.y) }
    }

    private inline fun eachPlace(color: LudoColor, inwards: Float = 0f, draw: (Float, Float) -> Unit) {
        for (token in 0 until Board.TOKENS) yardSpot(color, token, inwards).let { draw(it.x, it.y) }
    }

    private fun triangles(line: Int, width: Float) = aroundTheMiddle { color ->
        val side = shape(7.5f, 7.5f, 9f, 6f, 9f, 9f)
        paint(side, dye(color))
        trace(side, line, width)
    }

    private fun arrows() = aroundTheMiddle { color ->
        paint(shape(14.78f, 7.4f, 14.48f, 7.4f, 14.48f, 7.23f, 14.18f, 7.5f, 14.48f, 7.77f, 14.48f, 7.6f, 14.78f, 7.6f), dye(color))
    }

    // ---- Boards ----

    /** The Ludo board everybody knows. */
    fun classic() {
        box(-0.2f, -0.2f, 15.4f, 15.4f, 0.24f, ink)
        box(0f, 0f, 15f, 15f, 0f, cell)
        eachHome { color, x, y ->
            box(x, y, 6f, 6f, 0f, dye(color))
            frame(x, y, 6f, 6f, 0f, ink, 0.05f)
            box(x + 1f, y + 1f, 4f, 4f, 0.5f, cell)
            frame(x + 1f, y + 1f, 4f, 4f, 0.5f, ink, 0.05f)
            eachPlace(color) { px, py ->
                disc(px, py, 0.6f, dye(color))
                ring(px, py, 0.6f, ink, 0.05f)
            }
        }
        for (s in SQUARES) {
            box(s.x, s.y, 1f, 1f, 0f, s.color?.let(::dye) ?: cell)
            frame(s.x, s.y, 1f, 1f, 0f, ink, 0.05f)
            if (s.star) trace(star(s.cx, s.cy + 0.03f, 0.36f, 5, 0.45f), mark, 0.06f)
            if (s.start) paint(star(s.cx, s.cy + 0.03f, 0.36f, 5, 0.45f), cell)
        }
        triangles(ink, 0.05f)
        arrows()
    }

    /** A cloth cross on the floor and a cushion for each player. */
    fun pachisi() {
        fun cross(out: Float) = shape(
            6 - out, -out, 9 + out, -out, 9 + out, 6 - out, 15 + out, 6 - out, 15 + out, 9 + out, 9 + out, 9 + out,
            9 + out, 15 + out, 6 - out, 15 + out, 6 - out, 9 + out, -out, 9 + out, -out, 6 - out, 6 - out, 6 - out,
        )
        paint(cross(0.23f), rim)
        pen.pathEffect = DashPathEffect(floatArrayOf(0.2f, 0.17f), 0f)
        trace(cross(0.12f), gold, 0.06f)
        pen.pathEffect = null
        for (s in SQUARES) {
            box(s.x + 0.04f, s.y + 0.04f, 0.92f, 0.92f, 0.06f, s.color?.let(::dye) ?: cell)
            if (s.star || s.start) {
                val thread = if (s.start) thread else rim
                line(s.x + 0.2f, s.y + 0.2f, s.x + 0.8f, s.y + 0.8f, thread, 0.11f)
                line(s.x + 0.8f, s.y + 0.2f, s.x + 0.2f, s.y + 0.8f, thread, 0.11f)
            } else if (s.color != null) disc(s.cx, s.cy, 0.1f, thread)
        }
        box(6f, 6f, 3f, 3f, 0f, rim)
        petals(7.5f, 7.5f, 1.42f, 16, gold, 0.12f)
        aroundTheMiddle { petals(7.5f, 7.5f, 1.2f, 1, dye(it), 0.42f) }
        disc(7.5f, 7.5f, 0.3f, thread)
        eachHome { color, x0, y0 ->
            val (x, y) = x0 + 3f to y0 + 3f
            disc(x + 0.04f, y + 0.14f, 2.52f, BLACK.fade(0.35f))
            disc(x, y, 2.45f, dye(color))
            petals(x, y, 2.3f, 12, thread, 0.24f, line = 0.05f)
            disc(x, y, 1.75f, dye(color))
            ring(x, y, 2.45f, gold, 0.12f)
            eachPlace(color) { px, py -> disc(px, py, 0.6f, thread.fade(0.85f)) }
        }
    }

    /** Stepping stones over a lawn; every home is a pond. */
    fun garden() {
        box(-0.22f, -0.22f, 15.44f, 15.44f, 1.5f, rim)
        box(-0.1f, -0.1f, 15.2f, 15.2f, 1.4f, rgb(0x6FAE4E))
        val grass = Random(4)
        repeat(90) {
            val (x, y) = grass.nextFloat() * 14.4f + 0.3f to grass.nextFloat() * 14.4f + 0.3f
            line(x, y, x + 0.08f, y - 0.22f, rgb(0x5B9A3E), 0.05f)
            line(x + 0.12f, y, x + 0.22f, y - 0.18f, rgb(0x5B9A3E), 0.05f)
        }
        eachHome { color, x0, y0 ->
            val (x, y) = x0 + 3f to y0 + 3f
            c.withTranslation(x, y) {
                val pond = drawn("M-2.6 -.3C-2.7 -2.5 -.6 -2.8 .8 -2.55S2.75 -.9 2.5 .9 .3 2.75 -1 2.5 -2.6 1.2 -2.6 -.3Z")
                trace(pond, dye(color), 0.42f)
                paint(pond, rgb(0x8FD3E8))
                trace(drawn("M-1.2 .1q.6 -.3 1.2 0t1.2 0M-.4 -2q.4 -.2 .8 0M-.7 2.05q.4 -.2 .8 0"), WHITE.fade(0.6f), 0.07f)
            }
            eachPlace(color) { px, py ->
                c.withTranslation(px, py) {
                    val leaf = drawn("M0 0L.66 -.22A.7 .7 0 1 1 .48 -.5Z")
                    paint(leaf, rgb(0x3F8F45))
                    trace(leaf, rgb(0x2C6B34), 0.05f)
                }
            }
            petals(x + if (x < 7) -1.75f else 1.75f, y + if (y < 7) -1.6f else 1.6f, 0.46f, 7, dye(color), 0.2f)
        }
        for (s in SQUARES) {
            disc(s.cx, s.cy + 0.05f, 0.46f, rgb(0x2D5A34).fade(0.5f))
            disc(s.cx, s.cy, 0.45f, s.color?.let(::dye) ?: cell)
            ring(s.cx, s.cy, 0.43f, if (s.color != null) WHITE.fade(0.5f) else mark.fade(0.5f), 0.05f)
            if (s.star || s.start) {
                petals(s.cx, s.cy, 0.37f, 6, if (s.start) WHITE else rgb(0xD9639A), 0.24f)
                disc(s.cx, s.cy, 0.09f, gold)
            }
        }
        disc(7.5f, 7.5f, 1.48f, rgb(0x8FD3E8))
        aroundTheMiddle { petals(7.5f, 7.5f, 1.42f, 1, WHITE, 0.42f, 45f) }
        aroundTheMiddle { petals(7.5f, 7.5f, 1.44f, 1, dye(it), 0.42f) }
        disc(7.5f, 7.5f, 0.3f, gold)
    }

    /** One line with stops, like the map in a station. */
    fun metro() {
        box(-0.22f, -0.22f, 15.44f, 15.44f, 0.9f, cell)
        val loop = SQUARES.take(Board.SQUARES).flatMap { listOf(it.cx, it.cy) }.toFloatArray()
        trace(shape(*loop), ink, 0.34f)
        aroundTheMiddle { color ->
            line(14.5f, 7.5f, 7.5f, 7.5f, dye(color), 0.34f)
            // The way out of the depot to the first stop.
            line(13.5f, 8.5f, 13.5f, 10.1f, dye(color), 0.34f)
        }
        eachHome { color, x, y ->
            box(x + 1f, y + 1f, 4f, 4f, 2f, cell)
            frame(x + 1f, y + 1f, 4f, 4f, 2f, dye(color), 0.34f)
            pen.strokeCap = Paint.Cap.BUTT
            pen.pathEffect = DashPathEffect(floatArrayOf(0.22f, 0.157f), 0f)
            eachPlace(color) { px, py -> ring(px, py, 0.6f, dye(color), 0.12f) }
            pen.pathEffect = null
            pen.strokeCap = Paint.Cap.ROUND
        }
        for (s in SQUARES) when {
            s.star -> {
                box(s.x + 0.08f, s.y + 0.08f, 0.84f, 0.84f, 0.24f, cell)
                frame(s.x + 0.08f, s.y + 0.08f, 0.84f, 0.84f, 0.24f, ink, 0.13f)
                disc(s.cx, s.cy, 0.17f, ink)
            }
            s.start -> {
                disc(s.cx, s.cy, 0.48f, cell)
                disc(s.cx, s.cy, 0.42f, dye(s.color!!))
                disc(s.cx, s.cy, 0.16f, cell)
            }
            else -> {
                disc(s.cx, s.cy, 0.29f, cell)
                ring(s.cx, s.cy, 0.29f, s.color?.let(::dye) ?: ink, 0.11f)
            }
        }
        disc(7.5f, 7.5f, 1.42f, ink)
        disc(7.5f, 7.5f, 1.22f, cell)
        quarters(1.12f)
        disc(7.5f, 7.5f, 0.4f, cell)
    }

    /** The middle as a round cake in four colours. */
    private fun quarters(r: Float) = aroundTheMiddle { color ->
        fill.color = dye(color)
        c.drawArc(7.5f - r, 7.5f - r, 7.5f + r, 7.5f + r, -45f, 90f, true, fill)
    }

    /** A round board like a great wheel. */
    fun chakra() {
        disc(7.5f, 7.5f, 7.74f, gold)
        disc(7.5f, 7.5f, 7.64f, rim)
        val r = 7.5f
        val near = 7.5f - 1.7f
        val reach = 7.5f - sqrt(r * r - 1.7f * 1.7f)
        for (color in LudoColor.entries) c.withRotation(90f * color.ordinal, 7.5f, 7.5f) {
            paint(drawn("M$reach ${near}A$r $r 0 0 1 $near ${reach}V${near - 1.3f}A2.6 2.6 0 0 1 ${near - 1.3f} ${near}Z"), dye(color))
            trace(drawn("M${reach + 0.36f} ${near - 0.3f}A${r - 0.36f} ${r - 0.36f} 0 0 1 ${near - 0.3f} ${reach + 0.36f}"), WHITE.fade(0.6f), 0.08f)
        }
        for (color in LudoColor.entries) eachPlace(color, BoardLayout.CHAKRA.inwards) { px, py -> disc(px, py, 0.64f, WHITE.fade(0.85f)) }
        for (s in SQUARES) {
            box(s.x + 0.05f, s.y + 0.05f, 0.9f, 0.9f, 0.3f, s.color?.let(::dye) ?: cell)
            if (s.star) {
                ring(s.cx, s.cy, 0.32f, mark, 0.08f)
                paint(star(s.cx, s.cy, 0.3f, 8, 0.4f), mark)
            }
            if (s.start) paint(star(s.cx, s.cy, 0.36f, 8, 0.4f), WHITE)
        }
        disc(7.5f, 7.5f, 1.46f, cell)
        aroundTheMiddle { paint(drawn("M7.5 7.5Q8.1 6.2 8.45 6.45A1.42 1.42 0 0 1 8.55 8.45Q8.2 8.1 7.5 7.5Z"), dye(it)) }
        disc(7.5f, 7.5f, 0.38f, WHITE)
        paint(star(7.5f, 7.5f, 0.34f, 12, 0.35f), rim)
    }

    /** Four forts with towers, and paved roads between them. */
    fun forts() {
        box(-0.22f, -0.22f, 15.44f, 15.44f, 0.2f, rim)
        box(-0.12f, -0.12f, 15.24f, 15.24f, 0.12f, rgb(0xE7CD9B))
        for (s in SQUARES) {
            val (x, y) = s.x to s.y
            box(x + 0.03f, y + 0.03f, 0.94f, 0.94f, 0.03f, s.color?.let(::dye) ?: cell)
            val joint = if (s.color != null) BLACK.fade(0.14f) else rgb(0xC9A86C)
            for (at in floatArrayOf(0.35f, 0.67f)) line(x + 0.05f, y + at, x + 0.95f, y + at, joint, 0.03f)
            line(x + 0.5f, y + 0.05f, x + 0.5f, y + 0.35f, joint, 0.03f)
            line(x + 0.26f, y + 0.35f, x + 0.26f, y + 0.67f, joint, 0.03f)
            line(x + 0.74f, y + 0.35f, x + 0.74f, y + 0.67f, joint, 0.03f)
            line(x + 0.5f, y + 0.67f, x + 0.5f, y + 0.95f, joint, 0.03f)
            frame(x + 0.03f, y + 0.03f, 0.94f, 0.94f, 0.03f, mark.fade(0.75f), 0.05f)
            if (s.star || s.start) c.withTranslation(x, y) {
                paint(drawn("M.22 .16H.78V.5Q.78 .78 .5 .9Q.22 .78 .22 .5Z"), if (s.start) WHITE else ink)
                paint(star(0.5f, 0.47f, 0.19f, 5, 0.45f), if (s.start) dye(s.color!!) else cell)
            }
        }
        eachHome { color, x, y ->
            val wall = dye(color)
            box(x + 0.45f, y + 0.45f, 5.1f, 5.1f, 0f, wall)
            for (i in 0 until 7) {
                val at = 0.95f + i * 0.63f
                box(x + at, y + 0.25f, 0.36f, 0.36f, 0f, wall)
                box(x + at, y + 5.37f, 0.36f, 0.36f, 0f, wall)
                box(x + 0.25f, y + at, 0.36f, 0.36f, 0f, wall)
                box(x + 5.37f, y + at, 0.36f, 0.36f, 0f, wall)
            }
            frame(x + 0.78f, y + 0.78f, 4.44f, 4.44f, 0f, WHITE.fade(0.3f), 0.06f)
            box(x + 1.15f, y + 1.15f, 3.7f, 3.7f, 0f, rgb(0xF3DFB4))
            frame(x + 1.15f, y + 1.15f, 3.7f, 3.7f, 0f, BLACK.fade(0.2f), 0.12f)
            for (tx in floatArrayOf(0.72f, 5.28f)) for (ty in floatArrayOf(0.72f, 5.28f)) {
                disc(x + tx + 0.05f, y + ty + 0.08f, 0.66f, BLACK.fade(0.3f))
                disc(x + tx, y + ty, 0.62f, wall)
                ring(x + tx, y + ty, 0.62f, ink, 0.07f)
                paint(star(x + tx, y + ty, 0.46f, 8, 0.7f), WHITE.fade(0.4f))
                disc(x + tx, y + ty, 0.15f, WHITE)
            }
            eachPlace(color) { px, py -> c.withTranslation(px, py) { paint(drawn("M-.6 .6V-.05Q-.55 -.55 0 -.78Q.55 -.55 .6 -.05V.6Z"), wall.fade(0.55f)) } }
        }
        triangles(ink, 0.07f)
        val court = star(7.5f, 7.5f, 1.12f, 8, 0.76f)
        paint(court, cell)
        trace(court, ink, 0.07f)
        disc(7.5f, 7.5f, 0.7f, gold)
        ring(7.5f, 7.5f, 0.7f, ink, 0.07f)
        disc(7.3f, 7.28f, 0.22f, WHITE.fade(0.55f))
    }

    /** From planet to planet, over six-sided pads. */
    fun night() {
        box(-0.22f, -0.22f, 15.44f, 15.44f, 0.7f, rgb(0x2B3A7A))
        box(-0.14f, -0.14f, 15.28f, 15.28f, 0.64f, rim)
        val sky = Random(7)
        repeat(120) { disc(sky.nextFloat() * 15f, sky.nextFloat() * 15f, 0.02f + sky.nextFloat() * 0.05f, WHITE.fade(0.3f + sky.nextFloat() * 0.6f)) }
        eachHome { color, x0, y0 ->
            val (x, y) = x0 + 3f to y0 + 3f
            // The ring goes behind the planet and comes round in front of it.
            c.withRotation(-24f, x, y) { drawOval(x - 2.8f, y - 0.85f, x + 2.8f, y + 0.85f, ready(dye(color).fade(0.75f), 0.13f)) }
            disc(x, y, 2.05f, dye(color))
            c.withTranslation(x, y) { trace(drawn("M-1.9 -.5Q0 -.1 1.9 -.6M-1.75 .75Q0 1.15 1.8 .6"), WHITE.fade(0.28f), 0.16f) }
            ring(x, y, 2.02f, WHITE.fade(0.45f), 0.06f)
            c.withRotation(-24f, x, y) { drawArc(x - 2.8f, y - 0.85f, x + 2.8f, y + 0.85f, 0f, 180f, false, ready(WHITE.fade(0.7f), 0.08f)) }
            eachPlace(color) { px, py ->
                disc(px, py, 0.6f, rim.fade(0.72f))
                ring(px, py, 0.6f, WHITE, 0.05f)
            }
        }
        for (s in SQUARES) {
            val xy = FloatArray(12)
            for (i in 0 until 6) {
                xy[i * 2] = s.cx + 0.5f * cos(i * PI / 3).toFloat()
                xy[i * 2 + 1] = s.cy + 0.5f * sin(i * PI / 3).toFloat()
            }
            val pad = shape(*xy)
            paint(pad, s.color?.let { if (s.start) dye(it) else dye(it).fade(0.8f) } ?: cell)
            trace(pad, s.color?.let(::dye) ?: mark, 0.06f)
            if (s.star || s.start) paint(star(s.cx, s.cy, 0.36f, 4, 0.36f), if (s.start) WHITE else gold)
        }
        paint(star(7.5f, 7.5f, 1.5f, 16, 0.76f), rgb(0xFF9F1C))
        disc(7.5f, 7.5f, 1.08f, gold)
        quarters(0.9f)
    }

    /** Drawn with a pen in a school notebook. */
    fun notebook() {
        val hand = Random(5)
        fun off(by: Float) = (hand.nextFloat() - 0.5f) * 2f * by
        fun stroke(x: Float, y: Float, x2: Float, y2: Float, color: Int, width: Float) {
            path.rewind()
            path.moveTo(x + off(0.05f), y + off(0.05f))
            path.quadTo((x + x2) / 2 + off(0.07f), (y + y2) / 2 + off(0.07f), x2 + off(0.05f), y2 + off(0.05f))
            trace(path, color, width)
        }
        fun outline(x: Float, y: Float, side: Float, color: Int, width: Float) {
            stroke(x, y, x + side, y, color, width)
            stroke(x + side, y, x + side, y + side, color, width)
            stroke(x + side, y + side, x, y + side, color, width)
            stroke(x, y + side, x, y, color, width)
        }
        fun shade(x: Float, y: Float, side: Float, gap: Float, color: Int, width: Float) {
            var at = gap
            while (at < side * 2) {
                val (from, to) = maxOf(0f, at - side) to minOf(side, at)
                stroke(x + from, y + to, x + to, y + from, color, width)
                at += gap
            }
        }
        box(-0.22f, -0.22f, 15.44f, 15.44f, 0.15f, cell)
        for (i in 0..30) {
            line(i * 0.5f, -0.22f, i * 0.5f, 15.22f, rgb(0xA9C9E6).fade(0.5f), 0.025f)
            line(-0.22f, i * 0.5f, 15.22f, i * 0.5f, rgb(0xA9C9E6).fade(0.5f), 0.025f)
        }
        eachHome { color, x, y ->
            val tint = dye(color)
            shade(x + 0.22f, y + 0.22f, 5.56f, 0.56f, tint, 0.05f)
            box(x + 1f, y + 1f, 4f, 4f, 0.2f, cell)
            outline(x + 0.22f, y + 0.22f, 5.56f, tint, 0.12f)
            outline(x + 1f, y + 1f, 4f, tint, 0.09f)
            eachPlace(color) { px, py ->
                ring(px, py, 0.6f, tint, 0.08f)
                ring(px + 0.04f, py - 0.03f, 0.58f, tint, 0.04f)
            }
        }
        for (s in SQUARES) {
            val tint = s.color?.let(::dye) ?: ink
            if (s.color != null) shade(s.x + 0.04f, s.y + 0.04f, 0.92f, 0.3f, tint, 0.055f)
            outline(s.x, s.y, 1f, ink, 0.05f)
            if (s.star || s.start) {
                val sign = star(s.cx, s.cy + 0.02f, 0.38f, 5, 0.42f)
                paint(sign, cell)
                trace(sign, tint, 0.07f)
            }
        }
        stroke(6f, 6f, 9f, 9f, ink, 0.08f)
        stroke(9f, 6f, 6f, 9f, ink, 0.08f)
        outline(6f, 6f, 3f, ink, 0.08f)
        aroundTheMiddle { paint(star(8.5f, 7.5f, 0.32f, 5, 0.42f), dye(it)) }
    }

    /** Coloured powder thrown on a white courtyard: a splash for each home, drops for the path. */
    fun holi() {
        box(-0.22f, -0.22f, 15.44f, 15.44f, 1.1f, rim)
        box(-0.1f, -0.1f, 15.2f, 15.2f, 1f, cell)
        val dust = Random(11)
        repeat(130) {
            val color = dyes[dust.nextInt(4)]
            disc(dust.nextFloat() * 14.6f + 0.2f, dust.nextFloat() * 14.6f + 0.2f, 0.05f + dust.nextFloat() * 0.16f, color.fade(0.14f + dust.nextFloat() * 0.2f))
        }
        fun splash(x: Float, y: Float, r: Float, arms: Int, color: Int) {
            path.rewind()
            for (i in 0 until arms) {
                val (a, b) = i * 2 * PI / arms to (i + 1) * 2 * PI / arms
                val out = r * (1.08f + dust.nextFloat() * 0.14f)
                fun px(at: Double, far: Float) = x + far * cos(at).toFloat()
                fun py(at: Double, far: Float) = y + far * sin(at).toFloat()
                val low = r * 0.93f
                val step = b - a
                if (i == 0) path.moveTo(px(a, low), py(a, low))
                path.cubicTo(px(a + step * 0.3, low), py(a + step * 0.3, low), px(a + step * 0.22, out), py(a + step * 0.22, out), px(a + step * 0.5, out), py(a + step * 0.5, out))
                path.cubicTo(px(a + step * 0.78, out), py(a + step * 0.78, out), px(a + step * 0.7, low), py(a + step * 0.7, low), px(b, low), py(b, low))
            }
            path.close()
            paint(path, color)
        }
        eachHome { color, x0, y0 ->
            val (x, y) = x0 + 3f to y0 + 3f
            splash(x + 0.08f, y + 0.1f, 2.42f, 13, dye(color).fade(0.3f))
            splash(x, y, 2.35f, 13, dye(color))
            for (i in 0 until 9) {
                val at = i * 2 * PI / 9 + 0.3
                disc(x + 2.72f * cos(at).toFloat(), y + 2.72f * sin(at).toFloat(), 0.07f + dust.nextFloat() * 0.1f, dye(color))
            }
            ring(x, y, 1.98f, WHITE.fade(0.45f), 0.07f)
            eachPlace(color) { px, py -> disc(px, py, 0.62f, WHITE.fade(0.88f)) }
        }
        for (s in SQUARES) {
            // A drop of colour each: every one a little different, all in their squares.
            val lean = dust.nextFloat() * 360f
            c.withRotation(lean, s.cx, s.cy) {
                fill.color = s.color?.let(::dye) ?: rgb(0xE9E1F2)
                drawOval(s.cx - 0.47f, s.cy - 0.43f, s.cx + 0.47f, s.cy + 0.43f, fill)
            }
            if (s.color == null) ring(s.cx, s.cy, 0.41f, mark.fade(0.55f), 0.05f)
            disc(s.cx - 0.17f, s.cy - 0.2f, 0.07f, WHITE.fade(0.8f))
            if (s.star || s.start) splash(s.cx, s.cy, 0.24f, 7, if (s.start) WHITE else mark)
        }
        aroundTheMiddle { color ->
            fill.color = dye(color)
            c.drawOval(7.55f, 6.72f, 9f, 8.28f, fill)
        }
        splash(7.5f, 7.5f, 0.42f, 9, WHITE)
    }
}
