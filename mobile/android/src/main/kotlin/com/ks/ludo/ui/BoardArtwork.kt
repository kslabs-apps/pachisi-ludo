package com.ks.ludo.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withRotation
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.ks.ludo.engine.Board
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Position
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Cap baked bitmap width so phones stay light while a 12.1" tablet (~1850 px) stays razor-sharp. */
internal const val MAX_BOARD_BITMAP_PX = 2048
private const val BG_TILE_PX = 256

/**
 * Repeats a subtle, cohesive board-motif background tile across any aspect ratio without stretching
 * (Spec 18 §2c layer a). Only one small tile bitmap is kept in memory.
 */
@Composable
fun ThemeBackground(bg: ResolvedBackground, modifier: Modifier = Modifier) {
    var tile by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(bg.id) {
        tile = withContext(Dispatchers.Default) { bakeBackgroundTile(bg, BG_TILE_PX).asImageBitmap() }
    }
    Canvas(modifier.fillMaxSize()) {
        drawRect(bg.base)
        val image = tile ?: return@Canvas
        val step = (image.width * (density / 2f).coerceIn(0.85f, 1.35f)).toInt().coerceAtLeast(160)
        var y = 0
        while (y < size.height) {
            var x = 0
            while (x < size.width) {
                drawImage(image, dstOffset = IntOffset(x, y), dstSize = IntSize(step, step))
                x += step
            }
            y += step
        }
    }
}

/**
 * Bakes the seamless background tile off the main thread. Zero `if (theme.id == ...)` checks —
 * uses only [ResolvedBackground.surface], [ResolvedBackground.base], and [ResolvedBackground.motif].
 */
fun bakeBackgroundTile(bg: ResolvedBackground, tilePx: Int = BG_TILE_PX): Bitmap {
    val bmp = createBitmap(tilePx, tilePx)
    val c = AndroidCanvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val s = tilePx.toFloat()

    c.drawColor(bg.base.toArgb())
    drawSurfaceGrain(c, s, s, bg.surface, bg.base, seed = 41)

    // Subtle tilted board-motif repeat (four-square crest + soft diamond stars) at low contrast.
    p.style = Paint.Style.STROKE
    p.strokeWidth = s * 0.014f
    p.color = bg.motif.copy(alpha = 0.42f).toArgb()
    val centres = listOf(Offset(s * 0.25f, s * 0.25f), Offset(s * 0.75f, s * 0.75f))
    for (at in centres) {
        c.withRotation(18f, at.x, at.y) {
            val half = s * 0.115f
            val r = RectF(at.x - half, at.y - half, at.x + half, at.y + half)
            drawRoundRect(r, s * 0.025f, s * 0.025f, p)
            drawLine(at.x, at.y - half, at.x, at.y + half, p)
            drawLine(at.x - half, at.y, at.x + half, at.y, p)
            drawCircle(at.x, at.y, s * 0.032f, p)
        }
    }
    p.style = Paint.Style.FILL
    p.color = bg.motif.copy(alpha = 0.30f).toArgb()
    val diamonds = listOf(Offset(s * 0.75f, s * 0.25f), Offset(s * 0.25f, s * 0.75f))
    for (at in diamonds) {
        val d = androidDiamondPath(at.x, at.y, s * 0.065f)
        c.drawPath(d, p)
    }
    return bmp
}

/**
 * Bakes the full lifelike square board bitmap for [theme] at [rawSizePx] (capped at [MAX_BOARD_BITMAP_PX]).
 * Includes raised bevelled frame, surface grain, yard motifs, recessed crisp track cells, safe stars,
 * home-stretch entrance arrows, central four-triangle home jewel, and corner ornaments.
 */
fun bakeBoardBitmap(theme: BoardTheme, rawSizePx: Int): Bitmap {
    val sizePx = rawSizePx.coerceIn(240, MAX_BOARD_BITMAP_PX)
    val bmp = createBitmap(sizePx, sizePx)
    val c = AndroidCanvas(bmp)
    val s = sizePx.toFloat()
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val pad = s * 0.016f
    val inner = s - pad * 2f
    val unit = inner / Board.SIZE

    // 1. Raised bevelled outer frame with top-left warm light & bottom-right shadow.
    val frameRect = RectF(0f, 0f, s, s)
    val corner = s * 0.034f
    p.style = Paint.Style.FILL
    p.shader = LinearGradient(
        0f, 0f, s, s,
        theme.boardRimLight.toArgb(),
        theme.boardRimShadow.toArgb(),
        Shader.TileMode.CLAMP,
    )
    c.drawRoundRect(frameRect, corner, corner, p)
    p.shader = null

    val faceRect = RectF(pad * 0.52f, pad * 0.52f, s - pad * 0.52f, s - pad * 0.52f)
    p.color = theme.boardRim.toArgb()
    c.drawRoundRect(faceRect, corner * 0.85f, corner * 0.85f, p)

    // Clip playable board area.
    val boardRect = RectF(pad, pad, s - pad, s - pad)
    val boardClip = AndroidPath().apply { addRoundRect(boardRect, corner * 0.7f, corner * 0.7f, AndroidPath.Direction.CW) }
    c.withClip(boardClip) {
        c.translate(pad, pad)

    // Base board fill + material grain.
    p.color = theme.colors.cell.toArgb()
    c.drawRect(0f, 0f, inner, inner, p)
    drawSurfaceGrain(c, inner, inner, theme.surface, theme.colors.cell, seed = theme.id.hashCode())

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

        // Yard dyed base with subtle top-left directional lighting.
        p.shader = LinearGradient(
            yardRect.left, yardRect.top, yardRect.right, yardRect.bottom,
            lighten(dye.fill, 0.14f).toArgb(),
            darken(dye.fill, 0.12f).toArgb(),
            Shader.TileMode.CLAMP,
        )
        c.drawRoundRect(yardRect, unit * 0.42f, unit * 0.42f, p)
        p.shader = null

        drawYardMotif(c, ox, oy, unit, dye, theme)

        // Inner bright tray for the four resting tokens with soft recessed bevel.
        val trayRect = RectF(ox + unit * 0.96f, oy + unit * 0.96f, ox + unit * 5.04f, oy + unit * 5.04f)
        p.color = darken(dye.fill, 0.28f).copy(alpha = 0.28f).toArgb()
        c.drawRoundRect(RectF(trayRect.left, trayRect.top + unit * 0.05f, trayRect.right, trayRect.bottom + unit * 0.05f), unit * 0.36f, unit * 0.36f, p)
        p.color = theme.colors.cell.toArgb()
        c.drawRoundRect(trayRect, unit * 0.36f, unit * 0.36f, p)
        drawTrayBevel(c, trayRect, unit * 0.36f, theme.cellRecess, unit)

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
        } else {
            p.color = theme.colors.cell.toArgb()
            c.drawRect(rect, p)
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
    p.style = Paint.Style.FILL
    p.color = theme.cornerOrnament.toArgb()
    c.drawCircle(cx, cy, unit * 0.24f, p)
    p.style = Paint.Style.STROKE
    p.strokeWidth = (unit * 0.05f).coerceAtLeast(1f)
    p.color = theme.colors.thread.toArgb()
    c.drawCircle(cx, cy, unit * 0.24f, p)
    }

    // Inner bevel stroke separating frame and board face.
    p.style = Paint.Style.STROKE
    p.strokeWidth = (s * 0.006f).coerceAtLeast(1f)
    p.color = Color.Black.copy(alpha = 0.28f).toArgb()
    c.drawRoundRect(boardRect, corner * 0.7f, corner * 0.7f, p)

    // Subtle brass/snow/lamp corner studs pinned to the outer frame (layer c).
    drawFrameOrnaments(c, s, pad, theme)

    return bmp
}

private fun drawSurfaceGrain(c: AndroidCanvas, w: Float, h: Float, surface: SurfaceKind, base: Color, seed: Int) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val rng = Random(seed)
    val dark = darken(base, 0.22f)
    val light = lighten(base, 0.22f)
    when (surface) {
        SurfaceKind.CLOTH -> {
            p.strokeWidth = 1f
            val step = (w / 48f).coerceAtLeast(4f)
            var i = 0f
            while (i < w) {
                p.color = dark.copy(alpha = 0.05f).toArgb()
                c.drawLine(i, 0f, i, h, p)
                p.color = light.copy(alpha = 0.045f).toArgb()
                c.drawLine(0f, i, w, i, p)
                i += step
            }
        }
        SurfaceKind.WOOD -> {
            p.style = Paint.Style.STROKE
            p.strokeWidth = (w / 140f).coerceAtLeast(1.2f)
            repeat(28) {
                val y = rng.nextFloat() * h
                p.color = (if (it % 2 == 0) dark else light).copy(alpha = 0.08f).toArgb()
                val path = AndroidPath().apply {
                    moveTo(0f, y)
                    cubicTo(w * 0.33f, y + (rng.nextFloat() - 0.5f) * 18f, w * 0.66f, y + (rng.nextFloat() - 0.5f) * 18f, w, y)
                }
                c.drawPath(path, p)
            }
        }
        SurfaceKind.STONE, SurfaceKind.PARCHMENT -> {
            repeat(180) {
                p.color = (if (it % 3 == 0) light else dark).copy(alpha = 0.06f).toArgb()
                c.drawCircle(rng.nextFloat() * w, rng.nextFloat() * h, rng.nextFloat() * (w * 0.008f) + 1f, p)
            }
        }
        SurfaceKind.MARBLE -> {
            p.style = Paint.Style.STROKE
            p.strokeWidth = (w / 160f).coerceAtLeast(1.2f)
            repeat(9) {
                val x = rng.nextFloat() * w
                p.color = dark.copy(alpha = 0.07f).toArgb()
                val path = AndroidPath().apply {
                    moveTo(x, 0f)
                    cubicTo(x + (rng.nextFloat() - 0.5f) * w * 0.35f, h * 0.35f, x + (rng.nextFloat() - 0.5f) * w * 0.35f, h * 0.7f, rng.nextFloat() * w, h)
                }
                c.drawPath(path, p)
            }
        }
        SurfaceKind.SAND -> {
            p.style = Paint.Style.STROKE
            p.strokeWidth = (w / 110f).coerceAtLeast(1.5f)
            val rows = 10
            for (r in 0..rows) {
                val y = r * (h / rows)
                p.color = light.copy(alpha = 0.09f).toArgb()
                val path = AndroidPath().apply {
                    moveTo(0f, y)
                    quadTo(w * 0.25f, y - 10f, w * 0.5f, y)
                    quadTo(w * 0.75f, y + 10f, w, y)
                }
                c.drawPath(path, p)
            }
        }
        SurfaceKind.NIGHT -> {
            repeat(55) {
                p.color = Color.White.copy(alpha = 0.08f + rng.nextFloat() * 0.14f).toArgb()
                c.drawCircle(rng.nextFloat() * w, rng.nextFloat() * h, rng.nextFloat() * 2.1f + 0.8f, p)
            }
        }
        SurfaceKind.SNOW -> {
            repeat(42) {
                p.color = Color.White.copy(alpha = 0.16f).toArgb()
                c.drawCircle(rng.nextFloat() * w, rng.nextFloat() * h, rng.nextFloat() * 3.2f + 1.2f, p)
            }
        }
        SurfaceKind.BRASS -> {
            p.shader = RadialGradient(w * 0.3f, h * 0.25f, w * 0.9f, light.copy(alpha = 0.16f).toArgb(), Color.Transparent.toArgb(), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, h, p)
            p.shader = null
        }
        SurfaceKind.FESTIVE -> {
            repeat(18) {
                p.color = light.copy(alpha = 0.09f).toArgb()
                c.drawCircle(rng.nextFloat() * w, rng.nextFloat() * h, rng.nextFloat() * (w * 0.05f) + 6f, p)
            }
        }
    }
}

private fun drawYardMotif(c: AndroidCanvas, ox: Float, oy: Float, unit: Float, dye: Dye, theme: BoardTheme) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val accent = dye.on.copy(alpha = 0.62f).toArgb()
    val ornament = theme.cornerOrnament.copy(alpha = 0.85f).toArgb()
    val midX = ox + unit * 3f
    val midY = oy + unit * 3f

    when (theme.motif) {
        YardMotif.STITCHED, YardMotif.BUTTON_SEAM -> {
            p.style = Paint.Style.FILL
            p.color = accent
            for (i in 0..8) {
                val step = 0.6f + i * 0.6f
                for (pt in listOf(Offset(step, 0.55f), Offset(step, 5.45f), Offset(0.55f, step), Offset(5.45f, step))) {
                    c.drawPath(androidDiamondPath(ox + pt.x * unit, oy + pt.y * unit, unit * 0.12f), p)
                }
            }
            if (theme.motif == YardMotif.BUTTON_SEAM) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = (unit * 0.06f).coerceAtLeast(1f)
                p.color = ornament
                c.drawRoundRect(RectF(ox + unit * 0.36f, oy + unit * 0.36f, ox + unit * 5.64f, oy + unit * 5.64f), unit * 0.35f, unit * 0.35f, p)
            }
        }
        YardMotif.WOOD_INLAY, YardMotif.GLASS_RING -> {
            p.style = Paint.Style.STROKE
            p.strokeWidth = (unit * 0.07f).coerceAtLeast(1.2f)
            p.color = ornament
            c.drawRoundRect(RectF(ox + unit * 0.44f, oy + unit * 0.44f, ox + unit * 5.56f, oy + unit * 5.56f), unit * 0.3f, unit * 0.3f, p)
            for (pt in listOf(Offset(0.6f, 0.6f), Offset(5.4f, 0.6f), Offset(0.6f, 5.4f), Offset(5.4f, 5.4f))) {
                p.style = Paint.Style.FILL
                c.drawCircle(ox + pt.x * unit, oy + pt.y * unit, unit * 0.16f, p)
            }
        }
        YardMotif.RANGOLI, YardMotif.MITHAI_SWIRL, YardMotif.POOL_INLAY -> {
            p.style = Paint.Style.STROKE
            p.strokeWidth = (unit * 0.07f).coerceAtLeast(1.2f)
            p.color = ornament
            c.drawCircle(midX, midY, unit * 2.48f, p)
            p.style = Paint.Style.FILL
            for (i in 0 until 12) {
                val a = i * (2.0 * PI / 12.0)
                val px = midX + (cos(a) * unit * 2.42f).toFloat()
                val py = midY + (sin(a) * unit * 2.42f).toFloat()
                p.color = if (i % 2 == 0) ornament else accent
                c.drawCircle(px, py, unit * 0.15f, p)
            }
        }
        YardMotif.PINE_SNOW -> {
            p.style = Paint.Style.FILL
            p.color = Color.White.copy(alpha = 0.85f).toArgb()
            for (i in 0..5) {
                val x = ox + (0.65f + i * 0.94f) * unit
                c.drawCircle(x, oy + unit * 0.52f, unit * 0.24f, p)
            }
            p.color = ornament
            for (pt in listOf(Offset(0.65f, 5.38f), Offset(5.35f, 5.38f))) {
                c.drawPath(androidDiamondPath(ox + pt.x * unit, oy + pt.y * unit, unit * 0.22f), p)
            }
        }
        YardMotif.LEAF_MOSS -> {
            p.style = Paint.Style.FILL
            p.color = ornament
            for (i in 0 until 8) {
                val a = i * (PI / 4.0)
                val px = midX + (cos(a) * unit * 2.45f).toFloat()
                val py = midY + (sin(a) * unit * 2.45f).toFloat()
                c.drawCircle(px, py, unit * 0.18f, p)
            }
        }
        YardMotif.CARVED_SANDSTONE, YardMotif.FORT_ARCH -> {
            p.style = Paint.Style.STROKE
            p.strokeWidth = (unit * 0.09f).coerceAtLeast(1.5f)
            p.color = ornament
            c.drawRoundRect(RectF(ox + unit * 0.36f, oy + unit * 0.36f, ox + unit * 5.64f, oy + unit * 5.64f), unit * 0.15f, unit * 0.15f, p)
            p.style = Paint.Style.FILL
            for (i in 0..4) {
                val bx = ox + (0.85f + i * 1.07f) * unit
                c.drawRect(bx - unit * 0.22f, oy + unit * 0.2f, bx + unit * 0.22f, oy + unit * 0.55f, p)
            }
        }
        YardMotif.SHELL_RIPPLE -> {
            p.style = Paint.Style.STROKE
            p.strokeWidth = (unit * 0.06f).coerceAtLeast(1.1f)
            p.color = accent
            c.drawCircle(midX, midY, unit * 2.35f, p)
            c.drawCircle(midX, midY, unit * 2.58f, p)
        }
        YardMotif.CONSTELLATION, YardMotif.ORBIT -> {
            val stars = listOf(Offset(0.6f, 0.7f), Offset(2.1f, 0.5f), Offset(4.1f, 0.65f), Offset(5.3f, 2.2f), Offset(0.55f, 4.2f), Offset(5.35f, 5.1f))
            p.style = Paint.Style.STROKE
            p.strokeWidth = (unit * 0.04f).coerceAtLeast(1f)
            p.color = ornament
            c.drawLine(ox + stars[0].x * unit, oy + stars[0].y * unit, ox + stars[1].x * unit, oy + stars[1].y * unit, p)
            c.drawLine(ox + stars[1].x * unit, oy + stars[1].y * unit, ox + stars[2].x * unit, oy + stars[2].y * unit, p)
            p.style = Paint.Style.FILL
            for (st in stars) c.drawCircle(ox + st.x * unit, oy + st.y * unit, unit * 0.12f, p)
        }
        YardMotif.BUNTING, YardMotif.PRAYER_FLAGS, YardMotif.STRING_LIGHTS -> {
            p.style = Paint.Style.FILL
            val palette = listOf(theme.colors[LudoColor.RED].fill, theme.colors[LudoColor.YELLOW].fill, theme.colors[LudoColor.GREEN].fill, theme.colors[LudoColor.BLUE].fill)
            for (i in 0..4) {
                val fx = ox + (0.7f + i * 1.15f) * unit
                p.color = if (theme.motif == YardMotif.STRING_LIGHTS) ornament else palette[i % palette.size].copy(alpha = 0.85f).toArgb()
                if (theme.motif == YardMotif.STRING_LIGHTS) {
                    c.drawCircle(fx, oy + unit * 0.54f, unit * 0.16f, p)
                    c.drawCircle(fx, oy + unit * 5.46f, unit * 0.16f, p)
                } else {
                    val tri = AndroidPath().apply {
                        moveTo(fx - unit * 0.28f, oy + unit * 0.25f)
                        lineTo(fx + unit * 0.28f, oy + unit * 0.25f)
                        lineTo(fx, oy + unit * 0.72f)
                        close()
                    }
                    c.drawPath(tri, p)
                }
            }
        }
        YardMotif.COMPASS_MAP -> {
            p.style = Paint.Style.STROKE
            p.strokeWidth = (unit * 0.06f).coerceAtLeast(1.1f)
            p.color = ornament
            c.drawRoundRect(RectF(ox + unit * 0.4f, oy + unit * 0.4f, ox + unit * 5.6f, oy + unit * 5.6f), unit * 0.25f, unit * 0.25f, p)
            drawAndroidStar(c, ox + unit * 0.7f, oy + unit * 0.7f, unit * 0.28f, theme.cornerOrnament, filled = false, unit = unit)
        }
        YardMotif.LANTERN -> {
            p.style = Paint.Style.FILL
            for (pt in listOf(Offset(0.65f, 0.65f), Offset(5.35f, 0.65f), Offset(0.65f, 5.35f), Offset(5.35f, 5.35f))) {
                p.color = theme.cornerOrnament.copy(alpha = 0.35f).toArgb()
                c.drawCircle(ox + pt.x * unit, oy + pt.y * unit, unit * 0.32f, p)
                p.color = ornament
                c.drawCircle(ox + pt.x * unit, oy + pt.y * unit, unit * 0.16f, p)
            }
        }
    }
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

private fun drawFrameOrnaments(c: AndroidCanvas, s: Float, pad: Float, theme: BoardTheme) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val r = (pad * 0.34f).coerceAtLeast(2.2f)
    val corners = listOf(Offset(pad * 0.55f, pad * 0.55f), Offset(s - pad * 0.55f, pad * 0.55f), Offset(pad * 0.55f, s - pad * 0.55f), Offset(s - pad * 0.55f, s - pad * 0.55f))
    for (pt in corners) {
        p.color = Color.Black.copy(alpha = 0.28f).toArgb()
        c.drawCircle(pt.x + 1f, pt.y + 1f, r, p)
        p.color = theme.cornerOrnament.toArgb()
        c.drawCircle(pt.x, pt.y, r, p)
    }
}

private fun androidDiamondPath(cx: Float, cy: Float, r: Float): AndroidPath = AndroidPath().apply {
    moveTo(cx, cy - r); lineTo(cx + r, cy); lineTo(cx, cy + r); lineTo(cx - r, cy); close()
}

/**
 * Draws one lifelike token with directional shadow, rim light, specular highlight,
 * and the player's own colour-independent symbol. Dispatches on [BoardTheme.tokenStyle].
 */
fun DrawScope.drawLifelikeToken(
    color: LudoColor,
    center: Offset,
    radius: Float,
    theme: BoardTheme,
    lift: Float = 0f,
    alpha: Float = 1f,
) {
    val dye = theme.colors[color]
    val scale = 1f + lift * 0.26f
    val r = radius * scale
    val shadowShift = Offset(r * (0.14f + lift * 0.28f), r * (0.22f + lift * 0.55f))
    val drawnAt = center - Offset(0f, r * lift * 0.72f)

    // Grounded contact shadow.
    drawOval(
        color = Color.Black.copy(alpha = (0.30f - lift * 0.12f).coerceAtLeast(0.10f) * alpha),
        topLeft = center + shadowShift - Offset(r * 0.92f, r * 0.55f),
        size = Size(r * 1.84f, r * 1.1f),
    )

    when (theme.tokenStyle) {
        TokenStyle.UPRIGHT_PIN -> drawUprightPin(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.MARBLE -> drawGlassMarble(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.BUTTON -> drawStitchedButton(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.BAUBLE -> drawBauble(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.BALLOON -> drawBalloon(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.SHIP -> drawSpaceship(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.BOAT -> drawWoodenBoat(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.LOTUS_DISC, TokenStyle.SWEET, TokenStyle.SEED, TokenStyle.PEBBLE -> drawShadedDisc(color, drawnAt, r, dye, theme, alpha)
    }
}

private fun DrawScope.drawUprightPin(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    // Tall pin body standing proud above the cell with bright rim highlight.
    val head = center - Offset(0f, r * 0.42f)
    val base = center + Offset(0f, r * 0.18f)
    drawCircle(theme.colors.ink.copy(alpha = alpha), r * 0.88f, base)
    drawCircle(
        Brush.radialGradient(listOf(lighten(dye.fill, 0.3f).copy(alpha = alpha), darken(dye.fill, 0.25f).copy(alpha = alpha)), base - Offset(r * 0.2f, r * 0.2f), r * 1.1f),
        r * 0.78f, base,
    )
    // Tapered stem into head.
    val pinBody = Path().apply {
        moveTo(base.x - r * 0.66f, base.y)
        lineTo(head.x - r * 0.56f, head.y)
        lineTo(head.x + r * 0.56f, head.y)
        lineTo(base.x + r * 0.66f, base.y)
        close()
    }
    drawPath(pinBody, Brush.horizontalGradient(listOf(darken(dye.fill, 0.18f).copy(alpha = alpha), lighten(dye.fill, 0.24f).copy(alpha = alpha), darken(dye.fill, 0.24f).copy(alpha = alpha)), head.x - r * 0.7f, head.x + r * 0.7f))
    // Crisp top rim + glossy head.
    drawCircle(Color.White.copy(alpha = 0.92f * alpha), r * 0.72f, head)
    drawCircle(
        Brush.radialGradient(listOf(lighten(dye.fill, 0.35f).copy(alpha = alpha), darken(dye.fill, 0.16f).copy(alpha = alpha)), head - Offset(r * 0.22f, r * 0.24f), r * 0.9f),
        r * 0.60f, head,
    )
    drawSymbol(color, head, r * 0.31f, dye.on.copy(alpha = alpha))
    drawCircle(Color.White.copy(alpha = 0.52f * alpha), r * 0.16f, head - Offset(r * 0.22f, r * 0.25f))
}

private fun DrawScope.drawGlassMarble(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    drawCircle(theme.colors.ink.copy(alpha = 0.6f * alpha), r, center)
    drawCircle(
        Brush.radialGradient(listOf(lighten(dye.fill, 0.45f).copy(alpha = alpha), dye.fill.copy(alpha = alpha), darken(dye.fill, 0.38f).copy(alpha = alpha)), center - Offset(r * 0.28f, r * 0.3f), r * 1.3f),
        r * 0.92f, center,
    )
    drawSymbol(color, center, r * 0.38f, dye.on.copy(alpha = 0.85f * alpha))
    drawCircle(Color.White.copy(alpha = 0.85f * alpha), r * 0.21f, center - Offset(r * 0.28f, r * 0.30f))
}

private fun DrawScope.drawStitchedButton(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    drawCircle(theme.colors.ink.copy(alpha = alpha), r, center)
    drawCircle(lighten(dye.fill, 0.12f).copy(alpha = alpha), r * 0.9f, center)
    drawCircle(theme.colors.thread.copy(alpha = 0.85f * alpha), r * 0.72f, center, style = Stroke(width = r * 0.10f))
    drawCircle(darken(dye.fill, 0.08f).copy(alpha = alpha), r * 0.62f, center)
    drawSymbol(color, center, r * 0.34f, dye.on.copy(alpha = alpha))
}

private fun DrawScope.drawBauble(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    drawRect(theme.cornerOrnament.copy(alpha = alpha), center - Offset(r * 0.22f, r * 1.15f), Size(r * 0.44f, r * 0.32f))
    drawGlassMarble(color, center, r * 0.95f, dye, theme, alpha)
}

private fun DrawScope.drawBalloon(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    val body = center - Offset(0f, r * 0.25f)
    drawLine(theme.colors.thread.copy(alpha = 0.85f * alpha), body + Offset(0f, r * 0.7f), center + Offset(0f, r * 0.45f), strokeWidth = (r * 0.1f).coerceAtLeast(1.2f))
    drawOval(theme.colors.ink.copy(alpha = 0.75f * alpha), body - Offset(r * 0.86f, r * 0.98f), Size(r * 1.72f, r * 1.96f))
    drawOval(
        Brush.radialGradient(listOf(lighten(dye.fill, 0.38f).copy(alpha = alpha), darken(dye.fill, 0.18f).copy(alpha = alpha)), body - Offset(r * 0.25f, r * 0.3f), r * 1.4f),
        body - Offset(r * 0.78f, r * 0.9f), Size(r * 1.56f, r * 1.8f),
    )
    drawSymbol(color, body, r * 0.34f, dye.on.copy(alpha = alpha))
    drawCircle(Color.White.copy(alpha = 0.65f * alpha), r * 0.18f, body - Offset(r * 0.24f, r * 0.32f))
}

private fun DrawScope.drawSpaceship(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    drawOval(theme.colors.ink.copy(alpha = 0.9f * alpha), center - Offset(r * 1.05f, r * 0.56f), Size(r * 2.1f, r * 1.12f))
    drawOval(lighten(dye.fill, 0.18f).copy(alpha = alpha), center - Offset(r * 0.96f, r * 0.48f), Size(r * 1.92f, r * 0.96f))
    val dome = center - Offset(0f, r * 0.28f)
    drawCircle(Color.White.copy(alpha = 0.92f * alpha), r * 0.62f, dome)
    drawCircle(dye.fill.copy(alpha = alpha), r * 0.52f, dome)
    drawSymbol(color, dome, r * 0.28f, dye.on.copy(alpha = alpha))
}

private fun DrawScope.drawWoodenBoat(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    val hull = Path().apply {
        moveTo(center.x - r * 0.92f, center.y)
        lineTo(center.x + r * 0.92f, center.y)
        lineTo(center.x + r * 0.62f, center.y + r * 0.56f)
        lineTo(center.x - r * 0.62f, center.y + r * 0.56f)
        close()
    }
    drawPath(hull, darken(dye.fill, 0.22f).copy(alpha = alpha))
    val sail = Path().apply {
        moveTo(center.x - r * 0.08f, center.y - r * 0.98f)
        lineTo(center.x + r * 0.68f, center.y - r * 0.06f)
        lineTo(center.x - r * 0.08f, center.y - r * 0.06f)
        close()
    }
    drawPath(sail, Color.White.copy(alpha = 0.95f * alpha))
    drawSymbol(color, center + Offset(0f, r * 0.26f), r * 0.26f, dye.on.copy(alpha = alpha))
}

private fun DrawScope.drawShadedDisc(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    drawCircle(theme.colors.ink.copy(alpha = alpha), r, center)
    drawCircle(theme.colors.thread.copy(alpha = 0.94f * alpha), r * 0.90f, center)
    drawCircle(
        Brush.radialGradient(listOf(lighten(dye.fill, 0.30f).copy(alpha = alpha), darken(dye.fill, 0.16f).copy(alpha = alpha)), center - Offset(r * 0.2f, r * 0.2f), r * 1.05f),
        r * 0.78f, center,
    )
    drawSymbol(color, center, r * 0.39f, dye.on.copy(alpha = alpha))
    drawCircle(Color.White.copy(alpha = 0.42f * alpha), r * 0.15f, center - Offset(r * 0.22f, r * 0.24f))
}

/**
 * Draws a tactile 3D-shaded cube die with drop shadow, bevelled rim, specular highlight, and crisp pips.
 */
fun DrawScope.drawLifelikeDie(
    pips: Int,
    theme: BoardTheme,
    ready: Boolean,
    accent: Color,
    onAccent: Color,
    tumbleProgress: Float? = null,
) {
    val side = size.minDimension
    val bounce = if (tumbleProgress != null) 1f + sin(PI * tumbleProgress).toFloat() * 0.14f else 1f
    val face = if (ready) accent else theme.diceFace
    val ink = if (ready) onAccent else theme.diceInk
    val rim = if (ready) darken(accent, 0.22f) else theme.diceRim
    val line = side * 0.06f

    withTransform({
        scale(bounce, bounce, center)
    }) {
        // Drop shadow under cube.
        drawRoundRect(
            Color.Black.copy(alpha = 0.28f),
            Offset(side * 0.06f, side * 0.10f),
            Size(side * 0.92f, side * 0.90f),
            CornerRadius(side * 0.22f),
        )
        // Raised rim bevel.
        drawRoundRect(
            Brush.linearGradient(listOf(lighten(rim, 0.26f), darken(rim, 0.18f))),
            Offset(0f, 0f),
            Size(side * 0.96f, side * 0.96f),
            CornerRadius(side * 0.22f),
        )
        // Rounded ivory/accent face.
        val faceSize = side * 0.96f - 2f * line
        drawRoundRect(
            Brush.linearGradient(listOf(lighten(face, 0.12f), darken(face, 0.06f)), Offset(line, line), Offset(side, side)),
            Offset(line, line),
            Size(faceSize, faceSize),
            CornerRadius(side * 0.17f),
        )
        val lo = line + faceSize * 0.25f
        val mid = line + faceSize * 0.50f
        val hi = line + faceSize * 0.75f
        val dots = buildList {
            if (pips % 2 == 1) add(Offset(mid, mid))
            if (pips >= 2) { add(Offset(lo, lo)); add(Offset(hi, hi)) }
            if (pips >= 4) { add(Offset(hi, lo)); add(Offset(lo, hi)) }
            if (pips == 6) { add(Offset(lo, mid)); add(Offset(hi, mid)) }
        }
        val pipR = faceSize * 0.095f
        for (dot in dots) {
            drawCircle(Color.Black.copy(alpha = 0.22f), pipR, dot + Offset(0f, pipR * 0.18f))
            drawCircle(ink, pipR, dot)
        }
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
