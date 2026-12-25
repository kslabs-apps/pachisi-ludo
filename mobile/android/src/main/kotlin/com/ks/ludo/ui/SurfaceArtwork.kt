package com.ks.ludo.ui

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import com.ks.ludo.engine.LudoColor
import kotlin.random.Random

// Material: the grain of every surface as one small repeating tile, and the edge of the board.

/**
 * The grain of one surface: one or two tiny pictures of light and dark, stretched softly by the canvas until they
 * repeat every [span] pixels. Small loops only, so the first board after a cold start is not held up.
 */
internal class Grain(surface: SurfaceKind, span: Float, fineness: Int) {
    private val rng = Random(17)
    private val layers: List<Paint> = when (surface) {
        SurfaceKind.CLOTH -> listOf(woven(WEAVE, 4, span / (32 * fineness)), noise(5, 5, 14, span))
        SurfaceKind.WOOD -> listOf(noise(2 * fineness, 56 * fineness, 34, span), noise(2, 9 * fineness, 34, span))
        SurfaceKind.STONE -> listOf(noise(44 * fineness, 44 * fineness, 20, span), noise(7 * fineness, 7 * fineness, 16, span))
        SurfaceKind.MARBLE -> listOf(noise(4, 4, 12, span))
        SurfaceKind.SAND -> listOf(noise(64 * fineness, 64 * fineness, 26, span), noise(4 * fineness, 20 * fineness, 24, span))
        SurfaceKind.NIGHT -> listOf(noise(5 * fineness, 5 * fineness, 26, span))
        SurfaceKind.SNOW -> listOf(noise(6 * fineness, 6 * fineness, 18, span), noise(48 * fineness, 48 * fineness, 10, span))
        SurfaceKind.PARCHMENT -> listOf(noise(5 * fineness, 5 * fineness, 24, span), noise(36 * fineness, 18 * fineness, 13, span))
        SurfaceKind.BRASS -> listOf(noise(3 * fineness, 80 * fineness, 17, span))
        SurfaceKind.FESTIVE -> listOf(woven(TWILL, 4, span / (32 * fineness)), noise(5, 5, 18, span))
    }

    /** Runs [draw] once for each layer, [strength] from 0 to 1. */
    inline fun lay(strength: Float, draw: (Paint) -> Unit) {
        for (layer in layers()) {
            layer.alpha = (strength * 255f).toInt()
            draw(layer)
        }
    }

    fun layers(): List<Paint> = layers

    private fun noise(cols: Int, rows: Int, depth: Int, span: Float): Paint =
        tiled(IntArray(cols * rows) { tone(rng.nextInt(-depth, depth + 1)) }, cols, rows, span / cols, span / rows)

    private fun woven(tones: IntArray, side: Int, cell: Float): Paint =
        tiled(IntArray(side * side) { tone(tones[it]) }, side, side, cell / side, cell / side)

    /** Clear white above zero, clear black below. */
    private fun tone(value: Int): Int = if (value >= 0) WHITE.fade(value / 255f) else BLACK.fade(-value / 255f)

    private fun tiled(pixels: IntArray, cols: Int, rows: Int, wide: Float, high: Float): Paint {
        val picture = createBitmap(cols, rows).apply { setPixels(pixels, 0, cols, 0, 0, cols, rows) }
        return Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(picture, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { setLocalMatrix(Matrix().apply { setScale(wide, high) }) }
        }
    }

    private companion object {
        val WEAVE = intArrayOf(26, 26, 18, -34, -30, -34, 18, -34, 18, -34, 26, 26, 18, -34, -30, -34)
        val TWILL = intArrayOf(16, 16, -16, -16, 16, -16, -16, 16, -16, -16, 16, 16, -16, 16, 16, -16)
    }
}

/** Fine veins through marble over a square of 1 x 1; they leave on the right where they came in on the left. */
internal fun Brushwork.veins(color: Int) {
    for (i in 0..4) {
        val y = 0.1f + i * 0.2f
        val bend = if (i % 2 == 0) 0.11f else -0.08f
        trace(color.fade(if (i % 2 == 0) 0.16f else 0.1f), if (i % 2 == 0) 0.005f else 0.003f) {
            moveTo(0f, y)
            cubicTo(0.12f, y + bend, 0.3f, y - bend * 0.4f, 0.46f, y + bend * 0.5f)
            cubicTo(0.6f, y + bend * 1.3f, 0.88f, y - bend, 1f, y)
        }
    }
}

/** The frame, one unit wide around a square of [side] units: its material and the small things on it. */
internal fun Brushwork.boardEdge(theme: BoardTheme, side: Float) {
    val light = theme.boardRimLight.toArgb()
    val dark = theme.boardRimShadow.toArgb()
    val accent = theme.cornerOrnament.toArgb()
    val dyes = IntArray(4) { theme.colors[LudoColor.entries[it]].fill.toArgb() }
    fun along(gap: Float, draw: (Float, Int) -> Unit) = eachSide(side) {
        val count = ((side - 3f) / gap).toInt()
        val step = (side - 3f) / count
        for (i in 0 until count) draw(1.5f + (i + 0.5f) * step, i)
    }
    when (theme.edge) {
        EdgeKind.HEM -> eachSide(side) {
            line(1f, 0.55f, side - 1f, 0.55f, 0.24f, dark.fade(0.6f))
            stitches(1f, 0.48f, side - 1f, 0.48f, 0.2f, accent, 0.75f, 0.6f)
        }
        EdgeKind.WOOD -> eachSide(side) { s ->
            for (i in 0..11) {
                val x = (i * 11.3f + s * 4.1f) % (side - 9f)
                line(x, 0.2f + (i % 4) * 0.2f, x + 7f, 0.24f + (i % 4) * 0.19f, 0.07f, (if (i % 2 == 0) light else dark).fade(0.5f))
            }
            line(1f, 0.84f, side - 1f, 0.84f, 0.1f, accent.fade(0.8f))
        }
        EdgeKind.LAMPS -> along(2.4f) { x, i ->
            if (i % 2 == 0) {
                glow(x, 0.5f, 0.85f, accent, 0.7f)
                shape(rgb(0xFFE9A0)) { moveTo(x, 0.06f); quadTo(x + 0.42f, 0.7f, x, 0.8f); quadTo(x - 0.42f, 0.7f, x, 0.06f) }
            } else dot(x, 0.5f, 0.2f, light)
        }
        EdgeKind.SNOW -> along(1.7f) { x, i -> dot(x, 0.2f + (i % 3) * 0.08f, 0.62f + (i % 2) * 0.12f, WHITE.fade(0.92f)) }
        EdgeKind.VINE -> {
            eachSide(side) { line(1f, 0.5f, side - 1f, 0.5f, 0.16f, dark) }
            along(1.25f) { x, i ->
                val up = i % 2 == 0
                shape(if (up) accent else light) { moveTo(x - 0.5f, 0.5f); quadTo(x, if (up) -0.2f else 1.2f, x + 0.55f, if (up) 0.16f else 0.84f); quadTo(x + 0.2f, 0.6f, x - 0.5f, 0.5f) }
            }
        }
        EdgeKind.BLOCKS -> along(3f) { x, i ->
            box(x - 1.42f, 0.14f, x + 1.42f, 0.9f, (if (i % 2 == 0) light else theme.boardRim.toArgb()).fade(0.6f), 0.12f)
            line(x - 1.3f, 0.2f, x + 1.3f, 0.2f, 0.09f, WHITE.fade(0.35f))
            line(x - 1.46f, 0.1f, x - 1.46f, 0.95f, 0.1f, dark)
            if (i % 2 == 0) shape(dark.fade(0.65f)) { lozenge(x, 0.54f, 0.5f, 0.24f) }
        }
        EdgeKind.WAVE -> along(1.6f) { x, _ ->
            arc(x, 0.85f, 0.7f, 0.55f, 180f, 180f, 0.16f, light)
            arc(x, 0.9f, 0.34f, 0.28f, 180f, 180f, 0.12f, WHITE.fade(0.8f))
        }
        EdgeKind.STARS -> along(2.1f) { x, i ->
            if (i % 3 == 0) at(x, 0.5f, 0.75f) { star(4, 0.62f, 0.2f, accent) } else dot(x, if (i % 3 == 1) 0.35f else 0.65f, 0.11f, light)
        }
        EdgeKind.PENNANTS -> along(1.5f) { x, i ->
            shape(if (i % 2 == 0) accent else rgb(0xFFF6E2)) { moveTo(x - 0.7f, 0.12f); lineTo(x + 0.7f, 0.12f); lineTo(x, 0.92f) }
        }
        EdgeKind.BEADS -> along(1.05f) { x, i ->
            dot(x + 0.05f, 0.58f, 0.4f, dark.fade(0.7f))
            dot(x, 0.5f, 0.38f, if (i % 4 == 0) rgb(0xFFF3C4) else accent)
            dot(x - 0.12f, 0.38f, 0.12f, WHITE.fade(0.8f))
        }
        EdgeKind.BULBS -> along(2f) { x, i ->
            glow(x, 0.5f, 0.8f, dyes[i % 4].lighter(0.4f), 0.8f)
            dot(x, 0.5f, 0.27f, dyes[i % 4].lighter(0.65f))
        }
        EdgeKind.PANELS -> along(6f) { x, i ->
            box(x - 2.8f, 0.2f, x + 2.8f, 0.86f, light.fade(0.22f), 0.2f)
            line(x - 2.95f, 0.1f, x - 2.95f, 0.95f, 0.1f, dark)
            line(x - 1.7f, 0.53f, x + 1.7f, 0.53f, 0.16f, if (i % 2 == 0) accent else light.fade(0.6f))
        }
        EdgeKind.INLAY -> along(2.2f) { x, i ->
            val tone = intArrayOf(accent.darker(0.25f), rgb(0xC9A24E), rgb(0xD0604C))[i % 3]
            shape(tone) { lozenge(x, 0.52f, 0.75f, 0.32f) }
            dot(x + 1.1f, 0.52f, 0.13f, dark)
        }
        EdgeKind.ROPE -> {
            eachSide(side) { line(0.8f, 0.52f, side - 0.8f, 0.52f, 0.8f, dark) }
            along(0.62f) { x, i -> line(x - 0.22f, 0.74f, x + 0.22f, 0.28f, 0.34f, if (i % 2 == 0) accent else light) }
        }
        EdgeKind.JALI -> along(1.2f) { x, _ ->
            shape(light.fade(0.75f)) { lozenge(x, 0.52f, 0.5f, 0.38f) }
            dot(x, 0.52f, 0.18f, accent)
        }
    }
    // A fine shadow where the frame meets the fields, then a stud in every corner.
    eachSide(side) { line(0.9f, 0.97f, side - 0.9f, 0.97f, 0.12f, dark.fade(0.85f)) }
    for (x in floatArrayOf(0.85f, side - 0.85f)) for (y in floatArrayOf(0.85f, side - 0.85f)) ball(x, y, 0.62f, accent)
}

private fun android.graphics.Path.lozenge(x: Float, y: Float, half: Float, tall: Float) {
    moveTo(x - half, y)
    lineTo(x, y - tall)
    lineTo(x + half, y)
    lineTo(x, y + tall)
}

/** The motif of the background tile, 4 x 4 units: a few quiet figures, none of them over the seam. */
internal fun Brushwork.backgroundFigures(motif: YardMotif) {
    at(1f, 1f, 1.15f, -10f) { emblem(motif, 0) }
    at(3f, 3f, 1.15f, 10f) { emblem(motif, 2) }
    at(3f, 1f, 0.72f, 12f) { emblem(motif, 1) }
    at(1f, 3f, 0.72f, -12f) { emblem(motif, 3) }
}
