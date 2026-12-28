package com.ks.ludo.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withRotation
import androidx.core.graphics.withScale
import androidx.core.graphics.withTranslation
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import com.ks.ludo.engine.Board
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Position
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Cap baked bitmap width so phones stay light while a 12.1" tablet (~1850 px) stays razor-sharp. */
internal const val MAX_BOARD_BITMAP_PX = 2048
private const val BG_TILE_PX = 256
private const val FIELD_GRAIN = 0.42f
private const val TRAY_WASH = 0.66f
private const val BG_WASH = 0.85f

/**
 * Repeats the board's own quiet background tile over any shape without stretching (Spec 18 §2c layer a).
 * The tile is baked at the size it is shown, and only one is in memory.
 */
@Composable
fun ThemeBackground(bg: ResolvedBackground, modifier: Modifier = Modifier) {
    val tilePx = (BG_TILE_PX * (LocalDensity.current.density / 2f).coerceIn(0.85f, 1.5f)).toInt()
    var tile by remember { mutableStateOf<ShaderBrush?>(null) }
    var made by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val covered = LocalCovered.current
    LaunchedEffect(bg.id, tilePx, covered) {
        val wanted = bg.id to tilePx
        if (made == wanted || (covered && tile != null)) return@LaunchedEffect
        tile = withContext(Dispatchers.Default) {
            ShaderBrush(ImageShader(bakeBackgroundTile(bg, tilePx).asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
        }
        made = wanted
    }
    Canvas(modifier.fillMaxSize()) { tile?.let { drawRect(it) } ?: drawRect(bg.base) }
}

/** Bakes the seamless background tile off the main thread, from the data in [bg] only. */
fun bakeBackgroundTile(bg: ResolvedBackground, tilePx: Int = BG_TILE_PX): Bitmap {
    val bmp = createBitmap(tilePx, tilePx)
    val c = AndroidCanvas(bmp)
    val s = tilePx.toFloat()
    c.drawColor(bg.base.toArgb())
    val brush = Brushwork(c)
    bg.pattern?.let { c.withScale(s / 4f, s / 4f) { brush.backgroundFigures(it) } }
    // A wash of the ground colour makes the figures quiet, without a second layer.
    c.drawColor(bg.base.copy(alpha = BG_WASH).toArgb())
    Grain(bg.surface, s, 1).lay(0.7f) { c.drawRect(0f, 0f, s, s, it) }
    if (bg.surface == SurfaceKind.MARBLE) c.withScale(s, s) { brush.veins(WHITE) }
    return bmp
}

/**
 * Bakes the full lifelike square board bitmap for [theme] at [rawSizePx] (capped at [MAX_BOARD_BITMAP_PX]).
 * Includes raised bevelled frame, surface grain, yard motifs, recessed crisp track cells, safe stars,
 * home-stretch entrance arrows, central four-triangle home jewel, and corner ornaments.
 */
fun bakeBoardBitmap(theme: BoardTheme, rawSizePx: Int): Bitmap {
    val sizePx = rawSizePx.coerceIn(96, MAX_BOARD_BITMAP_PX)
    if (theme.layout != BoardLayout.FRAME) return bakeShapedBoard(theme, sizePx)
    val bmp = createBitmap(sizePx, sizePx)
    val c = AndroidCanvas(bmp)
    val s = sizePx.toFloat()
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val pad = s * 0.016f
    val inner = s - pad * 2f
    val unit = inner / Board.SIZE

    val brush = Brushwork(c)
    val grain = Grain(theme.surface, inner / 2f, 2)

    // 1. Raised frame of the theme's material, lit from the top left.
    val corner = s * 0.034f
    p.shader = LinearGradient(0f, 0f, s, s, theme.boardRimLight.toArgb(), theme.boardRimShadow.toArgb(), Shader.TileMode.CLAMP)
    c.drawRoundRect(RectF(0f, 0f, s, s), corner, corner, p)
    p.shader = null
    p.color = theme.boardRim.toArgb()
    c.drawRoundRect(RectF(pad * 0.1f, pad * 0.1f, s - pad * 0.06f, s - pad * 0.06f), corner * 0.95f, corner * 0.95f, p)
    c.withScale(pad, pad) { brush.boardEdge(theme, s / pad) }

    // Clip playable board area.
    val boardRect = RectF(pad, pad, s - pad, s - pad)
    val boardClip = AndroidPath().apply { addRoundRect(boardRect, corner * 0.7f, corner * 0.7f, AndroidPath.Direction.CW) }
    c.withClip(boardClip) {
        c.translate(pad, pad)

    // Base board fill + material grain.
    p.color = theme.colors.cell.toArgb()
    c.drawRect(0f, 0f, inner, inner, p)
    grain.lay(FIELD_GRAIN) { c.drawRect(0f, 0f, inner, inner, it) }
    if (theme.surface == SurfaceKind.MARBLE) c.withScale(inner, inner) { brush.veins(theme.colors.ink.toArgb()) }

    // 2. Four corner yards with theme motif and crisp recessed inner token beds.
    val yardCorners = listOf(
        LudoColor.RED to Offset(0f, 0f),
        LudoColor.GREEN to Offset(9f, 0f),
        LudoColor.YELLOW to Offset(9f, 9f),
        LudoColor.BLUE to Offset(0f, 9f),
    )
    for ((color, cornerCell) in yardCorners) {
        val dye = theme.colors[color]
        val ox = cornerCell.x * unit
        val oy = cornerCell.y * unit
        val yardRect = RectF(ox + unit * 0.08f, oy + unit * 0.08f, ox + unit * 5.92f, oy + unit * 5.92f)

        // The dyed home stands a little above the board, in the board's own material.
        val round = unit * 0.42f
        p.color = Color.Black.copy(alpha = 0.22f).toArgb()
        c.drawRoundRect(RectF(yardRect.left + unit * 0.05f, yardRect.top + unit * 0.06f, yardRect.right + unit * 0.05f, yardRect.bottom + unit * 0.06f), round, round, p)
        p.color = WHITE // a shader is thinned by the paint's own alpha
        p.shader = LinearGradient(
            yardRect.left, yardRect.top, yardRect.right, yardRect.bottom,
            lighten(dye.fill, 0.14f).toArgb(),
            darken(dye.fill, 0.05f).toArgb(),
            Shader.TileMode.CLAMP,
        )
        c.drawRoundRect(yardRect, round, round, p)
        p.shader = null
        grain.lay(1f) { c.drawRoundRect(yardRect, round, round, it) }

        val yard = Yard(theme, dye, color)
        val yardClip = AndroidPath().apply { addRoundRect(yardRect, round, round, AndroidPath.Direction.CW) }
        c.withClip(yardClip) {
            translate(ox, oy)
            scale(unit, unit)
            brush.yardBand(theme.motif, yard)
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = (unit * 0.05f).coerceAtLeast(1f)
        p.shader = LinearGradient(
            yardRect.left, yardRect.top, yardRect.right, yardRect.bottom,
            Color.White.copy(alpha = 0.5f).toArgb(), Color.Black.copy(alpha = 0.35f).toArgb(), Shader.TileMode.CLAMP,
        )
        c.drawRoundRect(yardRect, round, round, p)
        p.shader = null
        p.style = Paint.Style.FILL

        // Inner bright tray for the four resting tokens, sunk into the home.
        val trayRect = RectF(ox + unit * 0.96f, oy + unit * 0.96f, ox + unit * 5.04f, oy + unit * 5.04f)
        val trayRound = unit * 0.36f
        p.color = darken(dye.fill, 0.45f).toArgb()
        c.drawRoundRect(RectF(trayRect.left - unit * 0.05f, trayRect.top - unit * 0.05f, trayRect.right + unit * 0.03f, trayRect.bottom + unit * 0.03f), trayRound, trayRound, p)
        p.color = theme.colors.cell.toArgb()
        c.drawRoundRect(trayRect, trayRound, trayRound, p)
        c.withTranslation(ox, oy) {
            scale(unit, unit)
            brush.at(3f, 3f, 0.95f) { brush.emblem(theme.motif, 0) }
            brush.dot(3f, 3f, 0.75f, theme.colors.cell.copy(alpha = TRAY_WASH).toArgb())
        }
        grain.lay(FIELD_GRAIN) { c.drawRoundRect(trayRect, trayRound, trayRound, it) }
        drawTrayBevel(c, trayRect, trayRound, theme.cellRecess, unit)
        c.withTranslation(ox, oy) {
            scale(unit, unit)
            brush.yardCorners(theme.motif, yard)
        }

        // Four token circles.
        val ringStroke = (unit * 0.08f).coerceAtLeast(1.5f)
        for (t in 0 until Board.TOKENS) {
            val sx = ox + (if (t % 2 == 0) 2.1f else 3.9f) * unit
            val sy = oy + (if (t < 2) 2.1f else 3.9f) * unit
            p.style = Paint.Style.FILL
            p.color = theme.cellRecess.toArgb()
            c.drawCircle(sx, sy, unit * 0.68f, p)
            p.color = dye.fill.copy(alpha = 0.14f).toArgb()
            c.drawCircle(sx, sy, unit * 0.62f, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = ringStroke
            p.color = dye.fill.toArgb()
            c.drawCircle(sx, sy, unit * 0.62f, p)
        }
        p.style = Paint.Style.FILL
    }

    // 3. Track cells: slightly sunk in with crisp white contrast, clean stars, and arrows only.
    Board.trackCells.forEachIndexed { index, (col, row) ->
        val start = LudoColor.entries.find { it.startSquare == index }
        val left = col * unit
        val top = row * unit
        val rect = RectF(left, top, left + unit, top + unit)
        if (start != null) {
            p.shader = LinearGradient(
                left, top, left + unit, top + unit,
                lighten(theme.colors[start].fill, 0.12f).toArgb(),
                darken(theme.colors[start].fill, 0.08f).toArgb(),
                Shader.TileMode.CLAMP,
            )
            c.drawRect(rect, p)
            p.shader = null
        }
        drawCellRecess(c, rect, theme.cellRecess, unit)

        if (index in Board.safeSquares) {
            val cx = (col + 0.5f) * unit
            val cy = (row + 0.5f) * unit
            val starColor = if (start != null) theme.colors[start].on.copy(alpha = 0.92f) else theme.colors.mark
            drawAndroidStar(c, cx, cy, unit * 0.34f, starColor, filled = start != null, unit = unit)
        }
    }

    // 4. Home columns with rich saturated colour & subtle recessed edge.
    for (color in LudoColor.entries) {
        val dye = theme.colors[color]
        for (pos in Position.COLUMN until Position.HOME) {
            val (col, row) = Board.cell(color, pos)
            val rect = RectF(col * unit, row * unit, (col + 1) * unit, (row + 1) * unit)
            p.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                lighten(dye.fill, 0.14f).toArgb(),
                darken(dye.fill, 0.06f).toArgb(),
                Shader.TileMode.CLAMP,
            )
            c.drawRect(rect, p)
            p.shader = null
            drawCellRecess(c, rect, theme.cellRecess, unit)
        }
    }

    // Entrance arrows on the four outer turning cells pointing cleanly into each home stretch.
    val entranceArrows = listOf(
        Triple(LudoColor.RED, Offset(0.5f, 7.5f), 0f),
        Triple(LudoColor.GREEN, Offset(7.5f, 0.5f), 90f),
        Triple(LudoColor.YELLOW, Offset(14.5f, 7.5f), 180f),
        Triple(LudoColor.BLUE, Offset(7.5f, 14.5f), 270f),
    )
    for ((color, cellCenter, deg) in entranceArrows) {
        drawEntranceArrow(c, cellCenter.x * unit, cellCenter.y * unit, unit, deg, theme.colors[color].fill)
    }

    // 5. Crisp grid lines over the cross.
    p.style = Paint.Style.STROKE
    p.strokeWidth = (unit * 0.042f).coerceAtLeast(1f)
    p.color = theme.colors.line.toArgb()
    for (i in 0..Board.SIZE) {
        val from = if (i in 6..9) 0f else 6f
        c.drawLine(i * unit, from * unit, i * unit, (Board.SIZE - from) * unit, p)
        c.drawLine(from * unit, i * unit, (Board.SIZE - from) * unit, i * unit, p)
    }

    // 6. Central home jewel: four raised bevelled triangles meeting at the centre.
    val cx = 7.5f * unit
    val cy = 7.5f * unit
    val corners = listOf(
        Offset(6f, 9f) * unit,
        Offset(6f, 6f) * unit,
        Offset(9f, 6f) * unit,
        Offset(9f, 9f) * unit,
    )
    for (color in LudoColor.entries) {
        val a = corners[color.ordinal]
        val b = corners[(color.ordinal + 1) % 4]
        val tri = AndroidPath().apply {
            moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(cx, cy); close()
        }
        val dye = theme.colors[color]
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            a.x, a.y, cx, cy,
            lighten(dye.fill, 0.16f).toArgb(),
            darken(dye.fill, 0.14f).toArgb(),
            Shader.TileMode.CLAMP,
        )
        c.drawPath(tri, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = (unit * 0.06f).coerceAtLeast(1.4f)
        p.color = theme.colors.thread.toArgb()
        c.drawPath(tri, p)
    }
    // Small jewel button at the exact middle.
    brush.ball(cx, cy, unit * 0.25f, theme.cornerOrnament.toArgb())

    // Soft light over the whole face, from the top left.
    p.style = Paint.Style.FILL
    p.shader = LinearGradient(
        0f, 0f, inner, inner,
        intArrayOf(Color.White.copy(alpha = 0.12f).toArgb(), Color.Transparent.toArgb(), Color.Black.copy(alpha = 0.05f).toArgb()),
        floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
    )
    c.drawRect(0f, 0f, inner, inner, p)
    p.shader = null
    }

    return bmp
}

private fun drawTrayBevel(c: AndroidCanvas, rect: RectF, radius: Float, recess: Color, unit: Float) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (unit * 0.065f).coerceAtLeast(1.2f)
        color = recess.toArgb()
    }
    c.drawRoundRect(rect, radius, radius, p)
}

private fun drawCellRecess(c: AndroidCanvas, rect: RectF, recess: Color, unit: Float) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val band = (unit * 0.075f).coerceAtLeast(1.2f)
    p.color = recess.toArgb()
    c.drawRect(rect.left, rect.top, rect.right, rect.top + band, p)
    c.drawRect(rect.left, rect.top, rect.left + band, rect.bottom, p)
    p.color = Color.White.copy(alpha = 0.4f).toArgb()
    c.drawRect(rect.left + band, rect.bottom - band * 0.7f, rect.right, rect.bottom, p)
    c.drawRect(rect.right - band * 0.7f, rect.top + band, rect.right, rect.bottom, p)
}

private fun drawAndroidStar(c: AndroidCanvas, cx: Float, cy: Float, radius: Float, color: Color, filled: Boolean, unit: Float) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = color.toArgb()
    p.style = if (filled) Paint.Style.FILL else Paint.Style.STROKE
    p.strokeWidth = (unit * 0.065f).coerceAtLeast(1.2f)
    val path = AndroidPath()
    val points = 8
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) radius else radius * 0.46f
        val a = -PI / 2 + i * PI / points
        val x = cx + (cos(a) * r).toFloat()
        val y = cy + (sin(a) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    c.drawPath(path, p)
}

private fun drawEntranceArrow(c: AndroidCanvas, cx: Float, cy: Float, unit: Float, deg: Float, color: Color) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color.toArgb()
    }
    c.withRotation(deg, cx, cy) {
        val path = AndroidPath().apply {
            moveTo(cx - unit * 0.24f, cy - unit * 0.12f)
            lineTo(cx + unit * 0.02f, cy - unit * 0.12f)
            lineTo(cx + unit * 0.02f, cy - unit * 0.26f)
            lineTo(cx + unit * 0.30f, cy)
            lineTo(cx + unit * 0.02f, cy + unit * 0.26f)
            lineTo(cx + unit * 0.02f, cy + unit * 0.12f)
            lineTo(cx - unit * 0.24f, cy + unit * 0.12f)
            close()
        }
        drawPath(path, p)
    }
}

/** Calm triangular turn pointer pointing toward the active corner's die. */
fun DrawScope.drawTurnArrow(color: Color, pointLeft: Boolean) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        if (pointLeft) {
            moveTo(0f, h * 0.5f)
            lineTo(w * 0.85f, h * 0.12f)
            lineTo(w * 0.65f, h * 0.5f)
            lineTo(w * 0.85f, h * 0.88f)
        } else {
            moveTo(w, h * 0.5f)
            lineTo(w * 0.15f, h * 0.12f)
            lineTo(w * 0.35f, h * 0.5f)
            lineTo(w * 0.15f, h * 0.88f)
        }
        close()
    }
    drawPath(path, Color.Black.copy(alpha = 0.26f), style = Stroke(width = h * 0.12f, cap = StrokeCap.Round))
    drawPath(path, color)
}

internal fun lighten(c: Color, amount: Float): Color = Color(
    red = (c.red + (1f - c.red) * amount).coerceIn(0f, 1f),
    green = (c.green + (1f - c.green) * amount).coerceIn(0f, 1f),
    blue = (c.blue + (1f - c.blue) * amount).coerceIn(0f, 1f),
    alpha = c.alpha,
)

internal fun darken(c: Color, amount: Float): Color = Color(
    red = (c.red * (1f - amount)).coerceIn(0f, 1f),
    green = (c.green * (1f - amount)).coerceIn(0f, 1f),
    blue = (c.blue * (1f - amount)).coerceIn(0f, 1f),
    alpha = c.alpha,
)
