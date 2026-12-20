package com.ks.ludo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.ks.ludo.engine.LudoColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// All artwork of the game is drawn here and in Board.kt, from plain shapes.

/** Each colour also has its own shape, so nobody has to tell the colours apart. */
fun DrawScope.drawSymbol(color: LudoColor, center: Offset, radius: Float, ink: Color) {
    when (color) {
        LudoColor.RED -> drawCircle(ink, radius * 0.85f, center)
        LudoColor.GREEN -> drawPath(polygon(center, radius * 1.1f, 3, 0.0), ink)
        LudoColor.YELLOW -> drawPath(polygon(center, radius * 1.1f, 4, PI / 4), ink)
        LudoColor.BLUE -> drawPath(polygon(center, radius * 1.15f, 4, 0.0), ink)
    }
}

private fun polygon(center: Offset, radius: Float, corners: Int, turn: Double): Path = Path().apply {
    for (i in 0 until corners) {
        val angle = turn + 2 * PI * i / corners
        val x = center.x + radius * sin(angle).toFloat()
        val y = center.y - radius * cos(angle).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** The eight-pointed star of a safe square: two squares, one turned. */
fun DrawScope.drawStar(center: Offset, radius: Float, ink: Color) {
    drawPath(polygon(center, radius, 4, 0.0), ink)
    drawPath(polygon(center, radius, 4, PI / 4), ink)
}

fun DrawScope.drawDiamond(center: Offset, radius: Float, ink: Color) = drawPath(polygon(center, radius, 4, 0.0), ink)

/** A token: a dark rim, a ring of thread, the dyed face with its shape. */
fun DrawScope.drawToken(color: LudoColor, center: Offset, radius: Float, colors: BoardColors) {
    val dye = colors[color]
    drawCircle(colors.ink, radius, center)
    drawCircle(colors.thread, radius * 0.9f, center)
    drawCircle(dye.fill, radius * 0.75f, center)
    drawSymbol(color, center, radius * 0.4f, dye.on)
}

/** The face of a die with [pips] dots, filling the canvas. */
fun DrawScope.drawDie(pips: Int, face: Color, ink: Color, rim: Color) {
    val side = size.minDimension
    val line = side * 0.05f
    drawRoundRect(rim, size = Size(side, side), cornerRadius = CornerRadius(side * 0.2f))
    drawRoundRect(face, Offset(line, line), Size(side - 2 * line, side - 2 * line), CornerRadius(side * 0.16f))
    val (low, mid, high) = Triple(side * 0.27f, side * 0.5f, side * 0.73f)
    val dots = buildList {
        if (pips % 2 == 1) add(Offset(mid, mid))
        if (pips >= 2) { add(Offset(low, low)); add(Offset(high, high)) }
        if (pips >= 4) { add(Offset(high, low)); add(Offset(low, high)) }
        if (pips == 6) { add(Offset(low, mid)); add(Offset(high, mid)) }
    }
    for (dot in dots) drawCircle(ink, side * 0.085f, dot)
}

/** A token as a label beside a player's name. */
@Composable
fun TokenBadge(color: LudoColor, modifier: Modifier = Modifier) {
    val colors = LocalBoardColors.current
    Canvas(modifier) { drawToken(color, center, size.minDimension / 2, colors) }
}

/** The game's crest: the star of a safe square with the four tokens around it. */
@Composable
fun Crest(modifier: Modifier = Modifier) {
    val colors = LocalBoardColors.current
    Canvas(modifier) {
        val side = size.minDimension
        drawStar(center, side * 0.24f, colors.mark)
        for (color in LudoColor.entries) {
            // Clockwise from the top left, as the yards lie on the board.
            val right = color == LudoColor.GREEN || color == LudoColor.YELLOW
            val low = color == LudoColor.YELLOW || color == LudoColor.BLUE
            drawToken(color, Offset(side * if (right) 0.8f else 0.2f, side * if (low) 0.8f else 0.2f), side * 0.2f, colors)
        }
    }
}

/** A narrow woven edge: stitches of the four dyes, in the order of play. */
@Composable
fun WovenEdge(modifier: Modifier = Modifier) {
    val colors = LocalBoardColors.current
    Canvas(modifier.height(3.dp)) {
        val count = (size.width / 28.dp.toPx()).toInt().coerceAtLeast(1) / LudoColor.entries.size * LudoColor.entries.size
        val step = size.width / count.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        for (i in 0 until count) {
            val dye = colors[LudoColor.entries[i % LudoColor.entries.size]].fill
            drawRoundRect(dye, Offset(i * step + gap / 2, 0f), Size(step - gap, size.height), CornerRadius(size.height / 2))
        }
    }
}
