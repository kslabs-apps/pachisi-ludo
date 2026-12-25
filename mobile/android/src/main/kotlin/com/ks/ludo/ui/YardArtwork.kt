package com.ks.ludo.ui

import android.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.ks.ludo.engine.LudoColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// The ornaments of the homes. A home is 6 x 6 units; its coloured band is about 0.1 to 0.96 on every side.

private val CREAM = rgb(0xFFF6E2)
private val GOLD = rgb(0xF3BE4A)
private val AMBER = rgb(0xFFB43C)
private val CLAY = rgb(0xB65A30)
private val FIR = rgb(0x14573A)
private val LEAF = rgb(0x7DB04A)
private val ROSE = rgb(0xE9607A)
private val CORAL = rgb(0xE4694F)
private val BERRY = rgb(0xD2363F)
private val JADE = rgb(0x2F9C7C)
private val LAPIS = rgb(0x2F5FB0)
private val SKY = rgb(0x7CC4E8)
private val SANDSTONE = rgb(0xDDB077)
private val WALNUT = rgb(0x5A3419)
private val MAPLE = rgb(0xEBCB93)
private val NIGHT = rgb(0x231B38)
private val STONE = rgb(0xCFA27A)
private val ROPE = rgb(0xD9B376)

private val LIGHTS = intArrayOf(rgb(0xFFD55A), rgb(0xFF7A9C), rgb(0x7FE3C4), rgb(0x8FB8FF), rgb(0xFFA24A))
private val FLAGS = intArrayOf(rgb(0x3B7BD0), rgb(0xFFFFFF), rgb(0xD8433C), rgb(0x3C9A5F), rgb(0xF4C53A))
private val GLASS = intArrayOf(rgb(0x3FA7D6), rgb(0x59B36B), rgb(0xE2574C), rgb(0xF0B43A), rgb(0x8C6BD1))

/** What the ornaments of one home need to know. */
internal class Yard(theme: BoardTheme, dye: Dye, val color: LudoColor) {
    private val pale = dye.on.luminance() < 0.4f
    val dyed: Int = dye.fill.toArgb()

    /** Lines that read on this dye: the light ornament colours, or deep shades on yellow. */
    val line: Int = if (pale) dyed.darker(0.58f) else theme.cornerOrnament.toArgb()
    val soft: Int = if (pale) dyed.darker(0.42f) else theme.colors.thread.toArgb()
}

/** Ornaments in the band, drawn before the tray. */
internal fun Brushwork.yardBand(motif: YardMotif, yard: Yard) {
    when (motif) {
        YardMotif.STITCHED -> eachSide(6f) {
            stitches(1.3f, 0.24f, 4.7f, 0.24f, 0.05f, yard.soft, 0.16f, 0.12f)
            stitches(1.3f, 0.8f, 4.7f, 0.8f, 0.05f, yard.soft, 0.16f, 0.12f)
            for (i in 0..4) at(1.7f + i * 0.65f, 0.52f, 0.46f, 45f) {
                if (i % 2 == 0) flower(4, yard.soft, yard.line) else {
                    box(-0.26f, -0.26f, 0.26f, 0.26f, yard.line)
                    box(-0.1f, -0.1f, 0.1f, 0.1f, yard.dyed)
                }
            }
        }
        YardMotif.WOOD_INLAY -> eachSide(6f) {
            box(0.7f, 0.27f, 5.3f, 0.77f, WALNUT)
            for (i in 0..8) {
                val x = 0.96f + i * 0.51f
                shape(MAPLE) { moveTo(x - 0.25f, 0.73f); lineTo(x, 0.31f); lineTo(x + 0.25f, 0.73f) }
                shape(yard.dyed.lighter(0.12f)) { moveTo(x - 0.11f, 0.69f); lineTo(x, 0.5f); lineTo(x + 0.11f, 0.69f) }
            }
            line(0.7f, 0.25f, 5.3f, 0.25f, 0.045f, GOLD)
            line(0.7f, 0.79f, 5.3f, 0.79f, 0.045f, GOLD)
        }
        YardMotif.BUTTON_SEAM -> eachSide(6f) { side ->
            for (y in floatArrayOf(0.2f, 0.84f)) {
                line(0.6f, y + 0.03f, 5.4f, y + 0.03f, 0.07f, BLACK.fade(0.16f))
                stitches(0.6f, y, 5.4f, y, 0.055f, yard.line, 0.2f, 0.12f)
            }
            if (side % 2 == 0) {
                trace(CREAM, 0.055f) { moveTo(1.4f, 0.52f); cubicTo(1.75f, 0.2f, 1.95f, 0.85f, 2.3f, 0.52f); quadTo(2.5f, 0.36f, 2.72f, 0.53f) }
                at(3.62f, 0.53f, 1.95f, 90f) { needle() }
            }
        }
        YardMotif.RANGOLI -> {
            eachSide(6f) {
                for (i in 0..8) {
                    val x = 1.16f + i * 0.46f
                    shape(if (i % 2 == 0) CREAM else ROSE.lighter(0.25f)) { petalDown(x, 0.14f, 0.2f, 0.4f) }
                    shape(AMBER) { petalDown(x, 0.14f, 0.09f, 0.2f) }
                    dot(x, 0.7f, 0.05f, yard.line)
                }
            }
            for ((x, y) in MIDDLES) at(x, y, 0.88f) { lamp() }
        }
        YardMotif.PINE_SNOW -> {
            for (i in 0..5) {
                val x = 1.25f + i * 0.7f
                line(x, 0.3f, x, 0.5f, 0.03f, CREAM)
                ball(x, 0.64f, 0.14f, if (i % 2 == 0) GOLD else BERRY)
            }
            drift(0.05f, 0.34f, 1f)
            flakes()
            for (i in 0..4) at(1.6f + i * 0.7f, 5.45f, if (i % 2 == 0) 0.86f else 0.64f) { firTree() }
            drift(5.95f, 5.68f, -1f)
        }
        YardMotif.LEAF_MOSS -> eachSide(6f) {
            trace(yard.dyed.darker(0.5f), 0.07f) {
                moveTo(1.1f, 0.55f)
                for (i in 0..3) { val x = 1.1f + i * 0.95f; cubicTo(x + 0.3f, 0.3f, x + 0.6f, 0.8f, x + 0.95f, 0.55f) }
            }
            for (i in 0..7) {
                val up = i % 2 == 0
                at(1.45f + i * 0.46f, if (up) 0.35f else 0.72f, 0.5f, if (up) 35f else 145f) { leaf(if (i % 3 == 0) LEAF.lighter(0.35f) else LEAF) }
            }
            for (x in floatArrayOf(2f, 3.9f)) ball(x, 0.56f, 0.08f, if (yard.color == LudoColor.RED) CREAM else CORAL)
        }
        YardMotif.CARVED_SANDSTONE -> eachSide(6f) {
            box(0.8f, 0.2f, 5.2f, 0.26f, SANDSTONE)
            box(0.8f, 0.26f, 5.2f, 0.3f, BLACK.fade(0.3f))
            for (i in 0..7) {
                val x = 1.18f + i * 0.52f
                shape(BLACK.fade(0.32f)) { lotus(x + 0.035f, 0.92f, 0.23f, 0.56f) }
                shape(SANDSTONE.lighter(0.2f)) { lotus(x, 0.89f, 0.23f, 0.56f) }
                shape(SANDSTONE.darker(0.22f)) { lotus(x + 0.01f, 0.89f, 0.15f, 0.4f) }
                shape(yard.dyed) { lotus(x, 0.89f, 0.09f, 0.26f) }
            }
        }
        YardMotif.FORT_ARCH -> eachSide(6f) {
            for (i in 0..6) {
                val x = 1.2f + i * 0.6f
                shape(BLACK.fade(0.3f)) { lotus(x + 0.04f, 0.64f, 0.2f, 0.4f) }
                shape(STONE.lighter(0.12f)) { lotus(x, 0.62f, 0.2f, 0.4f) }
            }
            box(0.6f, 0.58f, 5.4f, 0.96f, STONE)
            box(0.6f, 0.58f, 5.4f, 0.63f, STONE.lighter(0.4f))
            line(0.6f, 0.79f, 5.4f, 0.79f, 0.03f, WALNUT.fade(0.5f))
            for (i in 0..6) {
                val x = 1.05f + i * 0.6f
                line(x, 0.65f, x, 0.77f, 0.03f, WALNUT.fade(0.5f))
                line(x + 0.3f, 0.81f, x + 0.3f, 0.94f, 0.03f, WALNUT.fade(0.5f))
            }
        }
        YardMotif.SHELL_RIPPLE -> eachSide(6f) { side ->
            shape(SKY.lighter(0.45f).fade(0.32f)) { crests(0.4f, 0.17f); lineTo(5.6f, 0.4f); lineTo(5.95f, 0.05f); lineTo(0.05f, 0.05f); lineTo(0.4f, 0.4f) }
            trace(WHITE.fade(0.9f), 0.055f) { crests(0.4f, 0.17f) }
            trace(WHITE.fade(0.4f), 0.04f) { crests(0.74f, 0.12f) }
            at(3f, 0.6f, 0.56f, -90f * side) { if (side % 2 == 0) starfish(CORAL.lighter(0.2f)) else shell(CREAM) }
            for (i in 0..2) ring(3.6f + i * 0.2f, 0.72f - i * 0.12f, 0.04f + i * 0.02f, 0.03f, WHITE.fade(0.8f))
        }
        YardMotif.CONSTELLATION -> eachSide(6f) { side ->
            val ys = floatArrayOf(0.62f, 0.32f, 0.56f, 0.3f, 0.7f, 0.42f)
            for (i in 0..4) line(1.3f + i * 0.68f, ys[(i + side) % 6], 1.98f + i * 0.68f, ys[(i + side + 1) % 6], 0.035f, yard.line.fade(0.75f))
            for (i in 0..5) at(1.3f + i * 0.68f, ys[(i + side) % 6], if (i % 2 == 0) 0.44f else 0.3f) { spark(yard.line.lighter(if (i % 2 == 0) 0.3f else 0f)) }
            for (i in 0..7) dot(1.1f + i * 0.53f, if (i % 2 == 0) 0.84f else 0.18f, 0.028f, yard.soft.fade(0.85f))
        }
        YardMotif.BUNTING -> {
            for (half in 0..1) garland(1f + half * 2f, 3f + half * 2f, 0.2f, 0.2f, 4) { x, y, i ->
                shape(BLACK.fade(0.22f)) { moveTo(x - 0.18f, y + 0.04f); lineTo(x + 0.24f, y + 0.04f); lineTo(x + 0.04f, y + 0.52f) }
                shape(WHITE) { moveTo(x - 0.22f, y); lineTo(x + 0.22f, y); lineTo(x, y + 0.5f) }
                shape(LIGHTS[(i + half * 2) % LIGHTS.size].darker(0.06f)) { moveTo(x - 0.15f, y + 0.04f); lineTo(x + 0.15f, y + 0.04f); lineTo(x, y + 0.38f) }
            }
            for ((k, x) in floatArrayOf(0.5f, 5.5f).withIndex()) for (i in 0..1) at(x, 2.3f + i * 1.4f, 0.9f) { balloon(LIGHTS[(i * 2 + k) % LIGHTS.size]) }
            for (i in 0..2) at(1.75f + i * 1.25f, 5.43f, 0.86f) { tent(if (i % 2 == 0) CORAL else LAPIS.lighter(0.15f)) }
        }
        YardMotif.MITHAI_SWIRL -> eachSide(6f) {
            box(0.62f, 0.66f, 5.38f, 1f, rgb(0x8A5C16))
            box(0.62f, 0.68f, 5.38f, 0.92f, GOLD)
            box(0.62f, 0.69f, 5.38f, 0.75f, rgb(0xFFF0B8))
            for (i in 0..15) dot(0.9f + i * 0.28f, 0.84f, 0.055f, rgb(0xA8711C))
            for (i in 0..4) at(1.6f + i * 0.7f, 0.38f, 0.38f, 40f + i * 67f) {
                when (i % 3) {
                    0 -> leaf(rgb(0xA9C95A))
                    1 -> { oval(0.03f, 0.05f, 0.24f, 0.44f, BLACK.fade(0.2f)); oval(0f, 0f, 0.24f, 0.44f, rgb(0xF6E3C0)); line(0f, -0.3f, 0f, 0.3f, 0.05f, rgb(0xC48F55)) }
                    else -> { box(-0.3f, -0.3f, 0.3f, 0.3f, rgb(0xE9EDF2)); line(-0.2f, 0.1f, 0.2f, -0.15f, 0.06f, rgb(0xA9B2BF)) }
                }
            }
        }
        YardMotif.ORBIT -> {
            frame(0.3f, 0.3f, 5.7f, 5.7f, 0.035f, yard.line.fade(0.85f), 0.9f)
            frame(0.7f, 0.7f, 5.3f, 5.3f, 0.03f, yard.soft.fade(0.55f), 0.6f)
            eachSide(6f) { side ->
                at(1.75f + side * 0.35f, 0.31f, 0.36f, -90f * side) { ball(0f, 0f, 0.5f, GLASS[(side + 2) % GLASS.size]) }
                for (i in 0..4) at(1.5f + i * 0.75f, if (i % 2 == 0) 0.52f else 0.17f, 0.2f) { spark(yard.soft) }
            }
            at(3.4f, 0.5f, 0.9f, 8f) { comet(yard.line) }
            at(2.6f, 5.5f, 0.9f, 188f) { comet(yard.line) }
        }
        YardMotif.POOL_INLAY -> eachSide(6f) {
            line(1.2f, 0.2f, 4.8f, 0.2f, 0.04f, WHITE.fade(0.9f))
            line(1.2f, 0.84f, 4.8f, 0.84f, 0.04f, WHITE.fade(0.9f))
            for (i in 0..2) {
                val x = 1.9f + i * 1.1f
                shape(rgb(0xF7F3EA)) { moveTo(x - 0.45f, 0.52f); quadTo(x, -0.02f, x + 0.45f, 0.52f); quadTo(x, 1.06f, x - 0.45f, 0.52f) }
                for (d in intArrayOf(-1, 1)) at(x + d * 0.23f, 0.52f, 0.28f, 90f * d) { leaf(JADE) }
                at(x, 0.52f, 0.4f) { flower(6, if (i % 2 == 0) CORAL else LAPIS, GOLD) }
                if (i < 2) at(x + 0.55f, 0.52f, 0.22f) { star(4, 0.5f, 0.2f, WHITE) }
            }
        }
        YardMotif.GLASS_RING -> {
            frame(0.52f, 0.52f, 5.48f, 5.48f, 0.5f, yard.dyed.darker(0.34f), 0.35f)
            frame(0.56f, 0.56f, 5.5f, 5.5f, 0.42f, yard.dyed.darker(0.18f), 0.33f)
            frame(0.79f, 0.79f, 5.21f, 5.21f, 0.035f, WHITE.fade(0.4f), 0.12f)
            frame(0.26f, 0.26f, 5.74f, 5.74f, 0.03f, WHITE.fade(0.28f), 0.55f)
            eachSide(6f) { side ->
                for (i in 0..2) at(floatArrayOf(1.65f, 2.12f, 3.9f)[i] + side * 0.2f, 0.52f, 0.46f, -90f * side) { marble(GLASS[(i + side * 2) % GLASS.size]) }
            }
        }
        YardMotif.PRAYER_FLAGS -> {
            for (half in 0..1) garland(0.95f + half * 2.05f, 3f + half * 2.05f, 0.2f, 0.16f, 4) { x, y, i ->
                box(x - 0.15f, y + 0.03f, x + 0.23f, y + 0.47f, BLACK.fade(0.2f))
                val flag = FLAGS[(i + half * 4) % FLAGS.size]
                box(x - 0.19f, y, x + 0.19f, y + 0.43f, flag)
                for (k in 0..2) line(x - 0.1f, y + 0.12f + k * 0.1f, x + 0.1f, y + 0.12f + k * 0.1f, 0.025f, flag.darker(0.35f))
            }
            flakes()
            for (i in 0..3) at(1.65f + i * 0.9f, 5.47f, if (i % 2 == 0) 0.98f else 0.8f) { peak() }
        }
        YardMotif.COMPASS_MAP -> eachSide(6f) { side ->
            rope(0.5f, 5.5f, 0.26f, 0.17f)
            trace(yard.soft, 0.07f, floatArrayOf(0.13f, 0.14f)) {
                moveTo(1.35f, 0.7f)
                cubicTo(2f, 0.45f, 2.6f, 0.9f, 3.2f, 0.66f)
                cubicTo(3.7f, 0.5f, 4.2f, 0.85f, 4.65f, 0.62f)
            }
            if (side % 2 == 0) at(3f, 0.62f, 0.52f, -90f * side) { boat() }
        }
        YardMotif.STRING_LIGHTS -> eachSide(6f) { side ->
            for (half in 0..1) garland(1.1f + half * 1.9f, 3f + half * 1.9f, 0.24f, 0.26f, 3) { x, y, i -> bulb(x, y + 0.13f, LIGHTS[(i + half * 3 + side) % LIGHTS.size]) }
        }
        YardMotif.LANTERN -> {
            line(1.2f, 0.16f, 4.8f, 0.16f, 0.04f, yard.line)
            for (i in 0..2) at(1.75f + i * 1.25f, 0.56f, 0.78f) { lantern() }
            for (i in 0..1) at(2.38f + i * 1.25f, 0.46f, 0.52f) { bat() }
            for (i in 0..2) for (x in floatArrayOf(0.52f, 5.48f)) at(x, 2f + i, 0.76f) { window() }
            for (i in 0..3) at(1.65f + i * 0.9f, 5.45f, 0.84f) { window() }
        }
    }
}

private val MIDDLES = arrayOf(3f to 0.5f, 5.5f to 3f, 3f to 5.5f, 0.5f to 3f)
private val CORNERS = arrayOf(0.64f to 0.64f, 5.36f to 0.64f, 5.36f to 5.36f, 0.64f to 5.36f)

/** One larger piece in each corner of the home, over the corner of the tray but clear of the tokens. */
internal fun Brushwork.yardCorners(motif: YardMotif, yard: Yard) {
    val outer = yard.color.ordinal
    CORNERS.forEachIndexed { i, (x, y) -> at(x, y, 1.04f) { emblem(motif, (i - outer).mod(4)) } }
}

/** The four main figures of a motif, each about 1 x 1 around the middle. Homes, trays and backgrounds all use them. */
internal fun Brushwork.emblem(motif: YardMotif, which: Int) {
    val even = which % 2 == 0
    when (motif) {
        YardMotif.STITCHED -> flower(8, if (even) CREAM else GOLD, if (even) BERRY else CREAM)
        YardMotif.WOOD_INLAY -> parquet()
        YardMotif.BUTTON_SEAM -> if (even) button(if (which == 0) CREAM else GOLD) else spool(if (which == 1) CORAL else SKY)
        YardMotif.RANGOLI -> rangoli(if (even) ROSE else rgb(0x8E4FC0))
        YardMotif.PINE_SNOW -> when (which) {
            0 -> sprigs()
            2 -> firTree()
            else -> snowflake()
        }
        YardMotif.LEAF_MOSS -> when (which) {
            0 -> leaves()
            2 -> toadstool()
            else -> { at(0.05f, 0.05f, 0.95f, 40f * which) { leaves() }; at(-0.04f, -0.04f, 0.66f) { flower(5, CREAM, AMBER) } }
        }
        YardMotif.CARVED_SANDSTONE -> carvedTile()
        YardMotif.FORT_ARCH -> tower()
        YardMotif.SHELL_RIPPLE -> if (even) shell(rgb(if (which == 0) 0xF9D9B5 else 0xF6B9A8)) else starfish(if (which == 1) AMBER else CORAL.lighter(0.15f))
        YardMotif.CONSTELLATION -> if (which == 0) moon() else {
            glow(0f, 0f, 0.5f, GOLD, 0.45f)
            at(0f, 0f, if (even) 0.95f else 0.7f) { spark(CREAM) }
            at(0.33f, 0.3f, 0.26f) { spark(GOLD) }
        }
        YardMotif.BUNTING -> if (even) pinwheel() else {
            at(-0.14f, 0.02f, 0.86f, -8f) { balloon(CORAL) }
            at(0.17f, 0.07f, 0.8f, 10f) { balloon(GOLD) }
        }
        YardMotif.MITHAI_SWIRL -> when (which) {
            0 -> laddoo()
            2 -> jalebi()
            else -> barfi(rgb(if (which == 1) 0xF8E7C6 else 0xB9D48B))
        }
        YardMotif.ORBIT -> planet(rgb(intArrayOf(0xF0A35A, 0x67B7E8, 0xB58BEA, 0xE8836F)[which]), even)
        YardMotif.POOL_INLAY -> inlayTile(if (even) CORAL else LAPIS)
        YardMotif.GLASS_RING -> marble(GLASS[which])
        YardMotif.PRAYER_FLAGS -> if (even) peak() else snowflake()
        YardMotif.COMPASS_MAP -> when (which) {
            0 -> compass()
            2 -> { ring(0f, 0f, 0.42f, 0.08f, ROPE); at(0f, 0f, 0.8f) { cross() } }
            else -> isle()
        }
        YardMotif.STRING_LIGHTS -> if (even) dhol() else { flower(12, AMBER, CLAY); at(0f, 0f, 0.62f) { flower(9, rgb(0xFFD873), CLAY) } }
        YardMotif.LANTERN -> if (which == 0) moon() else lantern()
    }
}

// ---- pieces, each about 1 x 1 around the middle ----

private fun Brushwork.flower(count: Int, petal: Int, heart: Int) {
    val half = (0.95f / count).coerceAtMost(0.2f)
    around(count) { oval(0.03f, -0.27f, half, 0.21f, BLACK.fade(0.22f)) }
    around(count) { oval(0f, -0.3f, half, 0.2f, petal) }
    dot(0f, 0f, 0.13f, heart)
    dot(-0.03f, -0.03f, 0.05f, WHITE.fade(0.5f))
}

private fun Brushwork.leaf(color: Int) {
    shape(color) { moveTo(0f, 0.5f); quadTo(0.46f, 0f, 0f, -0.5f); quadTo(-0.46f, 0f, 0f, 0.5f) }
    shape(BLACK.fade(0.16f)) { moveTo(0f, 0.5f); quadTo(0.46f, 0f, 0f, -0.5f) }
    line(0f, 0.55f, 0f, -0.3f, 0.045f, color.darker(0.4f))
}

private fun Brushwork.leaves() {
    for (i in 0..4) at(0f, 0f, 1f, -100f + i * 72f) { at(0f, -0.27f, 0.56f) { leaf(if (i % 2 == 0) LEAF else LEAF.darker(0.22f)) } }
    dot(0f, 0f, 0.09f, CORAL)
    dot(0.13f, 0.05f, 0.08f, CORAL.darker(0.12f))
}

private fun Brushwork.toadstool() {
    oval(0.02f, 0.42f, 0.4f, 0.09f, BLACK.fade(0.25f))
    shape(CREAM) { moveTo(-0.1f, 0f); lineTo(-0.14f, 0.4f); quadTo(0f, 0.48f, 0.14f, 0.4f); lineTo(0.1f, 0f) }
    shape(rgb(0xC9402F)) { moveTo(-0.46f, 0.1f); cubicTo(-0.42f, -0.62f, 0.42f, -0.62f, 0.46f, 0.1f); quadTo(0f, 0.24f, -0.46f, 0.1f) }
    dot(-0.18f, -0.1f, 0.08f, CREAM)
    dot(0.1f, -0.22f, 0.07f, CREAM)
    dot(0.24f, 0.02f, 0.06f, CREAM)
}

private fun Path.petalDown(x: Float, top: Float, half: Float, length: Float) {
    moveTo(x - half, top)
    quadTo(x - half * 0.85f, top + length * 0.7f, x, top + length)
    quadTo(x + half * 0.85f, top + length * 0.7f, x + half, top)
}

private fun Brushwork.lamp() {
    glow(0f, -0.2f, 0.5f, AMBER, 0.75f)
    shape(BLACK.fade(0.25f)) { moveTo(-0.42f, 0.12f); quadTo(-0.28f, 0.54f, 0.04f, 0.54f); quadTo(0.36f, 0.54f, 0.5f, 0.12f) }
    shape(CLAY) { moveTo(-0.46f, 0.06f); quadTo(-0.3f, 0.48f, 0f, 0.48f); quadTo(0.3f, 0.48f, 0.46f, 0.06f) }
    oval(0f, 0.08f, 0.46f, 0.1f, CLAY.lighter(0.35f))
    oval(0f, 0.09f, 0.34f, 0.06f, rgb(0x6E2F14))
    for (i in -1..1) dot(i * 0.17f, if (i == 0) 0.3f else 0.27f, 0.045f, GOLD)
    shape(AMBER) { moveTo(0f, -0.52f); cubicTo(0.26f, -0.14f, 0.15f, 0.08f, 0f, 0.08f); cubicTo(-0.15f, 0.08f, -0.26f, -0.14f, 0f, -0.52f) }
    shape(rgb(0xFFF6C8)) { moveTo(0f, -0.3f); quadTo(0.14f, 0f, 0f, 0.05f); quadTo(-0.14f, 0f, 0f, -0.3f) }
}

private fun Brushwork.rangoli(petal: Int) {
    dot(0f, 0f, 0.5f, CREAM)
    around(8) {
        shape(petal) { moveTo(0f, -0.48f); quadTo(0.2f, -0.28f, 0f, -0.1f); quadTo(-0.2f, -0.28f, 0f, -0.48f) }
        dot(0f, -0.3f, 0.045f, CREAM)
    }
    at(0f, 0f, 1f, 22.5f) { around(8) { dot(0f, -0.42f, 0.045f, JADE) } }
    dot(0f, 0f, 0.15f, AMBER)
    around(6) { dot(0f, -0.09f, 0.03f, BERRY) }
}

private fun Brushwork.snowflake() = around(6) {
    line(0f, 0f, 0f, -0.46f, 0.07f, WHITE)
    line(0f, -0.26f, 0.13f, -0.39f, 0.055f, WHITE)
    line(0f, -0.26f, -0.13f, -0.39f, 0.055f, WHITE)
}

/** Snowflakes down the left and right side of a home. */
private fun Brushwork.flakes() {
    for (i in 0..2) for (x in floatArrayOf(0.5f, 5.5f)) at(x, 1.85f + i * 1.15f, if (i == 1) 0.62f else 0.44f, 12f * i) { snowflake() }
}

private fun Brushwork.firTree() {
    box(-0.06f, 0.3f, 0.06f, 0.5f, WALNUT)
    for (i in 0..2) {
        val top = 0.02f - i * 0.25f
        val w = 0.4f - i * 0.09f
        shape(FIR.darker(0.12f * (2 - i))) { moveTo(0f, top - 0.26f); lineTo(w, top + 0.34f); quadTo(0f, top + 0.24f, -w, top + 0.34f) }
        shape(WHITE.fade(0.92f)) { moveTo(0f, top - 0.26f); lineTo(w * 0.42f, top); quadTo(w * 0.15f, top - 0.07f, 0f, top + 0.03f); quadTo(-w * 0.2f, top - 0.08f, -w * 0.42f, top) }
    }
}

/** A wreath of fir twigs with three berries. */
private fun Brushwork.sprigs() {
    around(6) {
        line(0f, -0.08f, 0f, -0.46f, 0.05f, FIR.darker(0.2f))
        for (k in 1..4) for (d in intArrayOf(-1, 1)) line(0f, -0.05f - k * 0.08f, d * 0.12f, -0.14f - k * 0.08f, 0.05f, if (k > 3) WHITE else FIR.lighter(0.12f))
    }
    ball(-0.09f, 0.05f, 0.12f, BERRY)
    ball(0.1f, 0.06f, 0.12f, BERRY)
    ball(0f, -0.1f, 0.12f, BERRY)
}

/** Snow with a soft uneven rim along the top or the bottom of the home; [way] points into the home. */
private fun Brushwork.drift(edge: Float, deep: Float, way: Float) {
    for (pass in 0..1) shape(if (pass == 0) BLACK.fade(0.16f) else WHITE) {
        val low = deep + if (pass == 0) 0.05f else 0f
        moveTo(0f, edge)
        lineTo(0f, low - way * 0.06f)
        for (i in 0..5) quadTo(i + 0.5f, low + way * (if (i % 2 == 0) 0.16f else 0.04f), i + 1f, low - way * 0.06f)
        lineTo(6f, edge)
    }
}

private fun Path.lotus(x: Float, base: Float, half: Float, height: Float) {
    moveTo(x - half, base)
    cubicTo(x - half, base - height * 0.6f, x - half * 0.3f, base - height * 0.7f, x, base - height)
    cubicTo(x + half * 0.3f, base - height * 0.7f, x + half, base - height * 0.6f, x + half, base)
}

private fun Brushwork.carvedTile() {
    box(-0.44f, -0.42f, 0.5f, 0.52f, BLACK.fade(0.3f), 0.06f)
    box(-0.48f, -0.48f, 0.48f, 0.48f, SANDSTONE, 0.06f)
    line(-0.45f, -0.46f, 0.45f, -0.46f, 0.04f, SANDSTONE.lighter(0.5f))
    line(-0.46f, -0.45f, -0.46f, 0.45f, 0.04f, SANDSTONE.lighter(0.4f))
    dot(0f, 0f, 0.4f, SANDSTONE.darker(0.3f))
    around(8) { oval(0f, -0.25f, 0.1f, 0.15f, SANDSTONE.darker(0.45f)) }
    around(8) { oval(-0.015f, -0.26f, 0.085f, 0.135f, SANDSTONE.lighter(0.22f)) }
    dot(0.01f, 0.01f, 0.12f, SANDSTONE.darker(0.4f))
    dot(0f, 0f, 0.1f, SANDSTONE.lighter(0.3f))
}

private fun Brushwork.tower() {
    box(-0.36f, -0.02f, 0.46f, 0.54f, BLACK.fade(0.28f), 0.05f)
    box(-0.4f, 0.02f, 0.4f, 0.5f, STONE, 0.04f)
    box(0.12f, 0.02f, 0.4f, 0.5f, BLACK.fade(0.14f), 0.04f)
    box(-0.46f, -0.02f, 0.46f, 0.08f, STONE.lighter(0.35f), 0.03f)
    shape(WALNUT) { lotus(0f, 0.5f, 0.13f, 0.36f) }
    shape(AMBER) { lotus(0f, 0.5f, 0.08f, 0.26f) }
    for (x in floatArrayOf(-0.3f, 0f, 0.3f)) box(x - 0.035f, -0.2f, x + 0.035f, 0f, STONE.lighter(0.2f))
    shape(CLAY) { moveTo(-0.4f, -0.17f); cubicTo(-0.34f, -0.44f, -0.08f, -0.4f, 0f, -0.52f); cubicTo(0.08f, -0.4f, 0.34f, -0.44f, 0.4f, -0.17f) }
    line(-0.42f, -0.17f, 0.42f, -0.17f, 0.05f, GOLD)
    trace(WHITE.fade(0.4f), 0.04f) { moveTo(-0.28f, -0.24f); quadTo(-0.2f, -0.36f, -0.06f, -0.4f) }
}

private fun Path.crests(y: Float, h: Float) {
    moveTo(0.6f, y)
    for (i in 0..5) {
        val x = 0.6f + i * 0.8f
        cubicTo(x + 0.27f, y - h, x + 0.53f, y + h, x + 0.8f, y)
    }
}

private fun Brushwork.shell(color: Int) {
    for (pass in 0..1) {
        val d = if (pass == 0) 0.04f else 0f
        // The shadow is one flat colour: its parts lie over each other.
        val tone = if (pass == 0) color.darker(0.55f) else color
        shape(tone) { moveTo(d - 0.1f, d + 0.44f); lineTo(d - 0.42f, d - 0.12f); lineTo(d + 0.42f, d - 0.12f); lineTo(d + 0.1f, d + 0.44f) }
        for (i in -2..2) dot(d + i * 0.17f, d - 0.24f + abs(i) * 0.085f, 0.155f, tone)
        box(d - 0.18f, d + 0.32f, d + 0.18f, d + 0.46f, tone, 0.05f)
    }
    for (i in -2..2) line(i * 0.03f, 0.34f, i * 0.17f, -0.26f + abs(i) * 0.09f, 0.035f, color.darker(0.34f))
}

private fun Brushwork.starfish(color: Int) {
    at(0.03f, 0.04f) { star(5, 0.46f, 0.21f, BLACK.fade(0.25f)) }
    star(5, 0.42f, 0.19f, color)
    around(5) { line(0f, 0f, 0f, -0.39f, 0.13f, color) }
    around(5) { for (k in 0..2) dot(0f, -0.1f - k * 0.11f, 0.028f, color.lighter(0.65f)) }
}

private fun Brushwork.spark(color: Int) = shape(color) {
    moveTo(0f, -0.5f)
    quadTo(0.07f, -0.07f, 0.5f, 0f)
    quadTo(0.07f, 0.07f, 0f, 0.5f)
    quadTo(-0.07f, 0.07f, -0.5f, 0f)
    quadTo(-0.07f, -0.07f, 0f, -0.5f)
}

private fun Brushwork.moon() {
    glow(0f, 0f, 0.6f, rgb(0xFFF0B8), 0.5f)
    shape(rgb(0xFFEDB5)) { addArc(-0.42f, -0.42f, 0.42f, 0.42f, -50f, -260f); quadTo(-0.36f, 0.02f, 0.27f, -0.32f) }
    dot(-0.26f, -0.08f, 0.05f, rgb(0xE8CC85))
    dot(-0.18f, 0.2f, 0.065f, rgb(0xE8CC85))
    at(0.26f, -0.02f, 0.3f) { spark(CREAM) }
}

private fun Brushwork.tent(color: Int) {
    oval(0.03f, 0.46f, 0.46f, 0.07f, BLACK.fade(0.25f))
    box(-0.36f, 0f, 0.36f, 0.46f, CREAM)
    for (i in 0..2) box(-0.36f + i * 0.288f, 0f, -0.216f + i * 0.288f, 0.46f, color)
    shape(NIGHT) { moveTo(0f, 0.08f); lineTo(0.13f, 0.46f); lineTo(-0.13f, 0.46f) }
    shape(color) { moveTo(0f, -0.4f); quadTo(0.1f, -0.1f, 0.48f, 0.04f); lineTo(-0.48f, 0.04f); quadTo(-0.1f, -0.1f, 0f, -0.4f) }
    shape(CREAM) { moveTo(0f, -0.4f); quadTo(0.04f, -0.1f, 0.18f, 0.04f); lineTo(-0.18f, 0.04f); quadTo(-0.04f, -0.1f, 0f, -0.4f) }
    for (i in -3..3) dot(i * 0.137f, 0.05f, 0.065f, if (i % 2 == 0) GOLD else CREAM)
    shape(GOLD) { moveTo(0f, -0.56f); lineTo(0.2f, -0.48f); lineTo(0f, -0.4f) }
}

private fun Brushwork.balloon(color: Int) {
    trace(CREAM.fade(0.9f), 0.03f) { moveTo(0f, 0.2f); quadTo(0.1f, 0.34f, 0f, 0.5f) }
    oval(0.04f, -0.1f, 0.26f, 0.32f, BLACK.fade(0.22f))
    shape(color.darker(0.2f)) { moveTo(0f, 0.14f); lineTo(0.07f, 0.26f); lineTo(-0.07f, 0.26f) }
    oval(0f, -0.14f, 0.26f, 0.32f, color)
    oval(-0.05f, -0.18f, 0.18f, 0.23f, WHITE.fade(0.16f))
    oval(-0.1f, -0.27f, 0.05f, 0.09f, WHITE.fade(0.75f))
}

private fun Brushwork.pinwheel() {
    around(6) { i ->
        shape(if (i % 2 == 0) CORAL else GOLD) { moveTo(0f, 0f); lineTo(0f, -0.48f); quadTo(0.34f, -0.42f, 0.24f, -0.14f) }
        shape(WHITE.fade(0.35f)) { moveTo(0f, 0f); lineTo(0f, -0.48f); lineTo(0.12f, -0.26f) }
    }
    ball(0f, 0f, 0.1f, CREAM)
}

private fun Brushwork.laddoo() {
    ball(0f, 0f, 0.44f, rgb(0xF29A2E), 0f)
    for (i in 0..22) {
        val a = i * 2.4
        val r = 0.082f * sqrt(i.toFloat())
        dot((cos(a) * r).toFloat(), (sin(a) * r).toFloat(), 0.045f, rgb(if (i % 2 == 0) 0xFFC25E else 0xD9771A))
    }
    at(-0.05f, -0.1f, 0.3f, 50f) { leaf(rgb(0x9CC24E)) }
}

private fun Brushwork.jalebi() {
    val coil: Path.() -> Unit = {
        for (i in 0..44) {
            val a = i * 2.75 * 2 * PI / 44
            val r = 0.05f + 0.36f * i / 44f
            val x = (cos(a) * r).toFloat()
            val y = (sin(a) * r).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
    at(0.04f, 0.05f) { trace(BLACK.fade(0.25f), 0.13f, build = coil) }
    trace(rgb(0xC9600F), 0.13f, build = coil)
    trace(rgb(0xF9952B), 0.09f, build = coil)
    at(-0.015f, -0.02f) { trace(rgb(0xFFD58A), 0.025f, build = coil) }
}

private fun Brushwork.barfi(color: Int) {
    shape(BLACK.fade(0.25f)) { moveTo(-0.44f, 0.08f); lineTo(0.05f, -0.26f); lineTo(0.52f, 0.08f); lineTo(0.05f, 0.52f) }
    shape(color.darker(0.3f)) { moveTo(-0.46f, -0.04f); lineTo(0.46f, -0.04f); lineTo(0.46f, 0.08f); lineTo(0f, 0.46f); lineTo(-0.46f, 0.08f) }
    shape(color) { moveTo(0f, -0.4f); lineTo(0.46f, -0.04f); lineTo(0f, 0.32f); lineTo(-0.46f, -0.04f) }
    shape(rgb(0xF4F7FA).fade(0.85f)) { moveTo(0f, -0.29f); lineTo(0.27f, -0.06f); lineTo(0.03f, 0.17f); lineTo(-0.3f, -0.02f) }
    at(0f, -0.05f, 0.24f, 65f) { leaf(rgb(0x7FA83A)) }
    at(0.13f, -0.02f, 0.18f, 10f) { leaf(CORAL) }
}

private fun Brushwork.planet(color: Int, ringed: Boolean) = at(0f, 0f, 1f, -22f) {
    if (ringed) {
        arc(0f, 0f, 0.5f, 0.15f, 180f, 180f, 0.07f, color.lighter(0.55f))
        ball(0f, 0f, 0.3f, color, 0.5f)
        arc(0f, -0.06f, 0.27f, 0.08f, 15f, 150f, 0.045f, color.darker(0.3f).fade(0.7f))
        arc(0f, 0f, 0.5f, 0.15f, 0f, 180f, 0.08f, color.lighter(0.6f))
        arc(0f, 0f, 0.42f, 0.11f, 5f, 170f, 0.025f, color.darker(0.35f))
    } else {
        ball(0f, 0f, 0.4f, color, 0.5f)
        val shade = color.darker(0.28f)
        dot(0.12f, -0.08f, 0.09f, shade)
        dot(-0.12f, 0.14f, 0.07f, shade)
        dot(0.14f, 0.19f, 0.045f, shade)
        dot(0.135f, -0.065f, 0.06f, color.darker(0.14f))
    }
}

private fun Brushwork.comet(color: Int) {
    for (d in -1..1) line(-0.45f, d * 0.1f, 0.2f, d * 0.03f, 0.04f, color.fade(0.6f))
    at(0.28f, 0f, 0.42f) { star(5, 0.5f, 0.24f, color) }
}

private fun Brushwork.inlayTile(petal: Int) {
    box(-0.44f, -0.42f, 0.5f, 0.52f, BLACK.fade(0.25f), 0.12f)
    box(-0.48f, -0.48f, 0.48f, 0.48f, rgb(0xF8F5EE), 0.12f)
    frame(-0.42f, -0.42f, 0.42f, 0.42f, 0.03f, GOLD, 0.1f)
    at(0f, 0f, 1f, 45f) { around(4) { at(0f, -0.38f, 0.24f) { leaf(JADE) } } }
    at(0f, 0f, 0.74f) { flower(8, petal, GOLD) }
}

private fun Brushwork.marble(color: Int) {
    oval(0.09f, 0.14f, 0.44f, 0.4f, BLACK.fade(0.35f))
    ball(0f, 0f, 0.43f, color, 0f)
    for ((i, tone) in intArrayOf(WHITE, color.darker(0.5f), GOLD).withIndex()) trace(tone.fade(0.75f), 0.075f) {
        moveTo(-0.27f, 0.03f + i * 0.09f)
        cubicTo(-0.08f, -0.32f + i * 0.09f, 0.06f, 0.36f + i * 0.05f, 0.28f, -0.1f + i * 0.09f)
    }
    arc(0f, 0f, 0.35f, 0.35f, 20f, 80f, 0.05f, WHITE.fade(0.4f))
    oval(-0.15f, -0.21f, 0.12f, 0.075f, WHITE.fade(0.92f))
}

private fun Brushwork.peak() {
    shape(rgb(0x7590AB)) { moveTo(0f, -0.48f); lineTo(0.52f, 0.46f); lineTo(-0.52f, 0.46f) }
    shape(rgb(0x3F5C7A)) { moveTo(0f, -0.48f); lineTo(0.52f, 0.46f); lineTo(0.06f, 0.46f); lineTo(-0.06f, 0.06f) }
    shape(WHITE) { moveTo(0f, -0.48f); lineTo(0.25f, -0.03f); lineTo(0.13f, -0.09f); lineTo(0.05f, 0.08f); lineTo(-0.06f, -0.06f); lineTo(-0.15f, 0.06f); lineTo(-0.26f, -0.01f) }
    shape(rgb(0xC5D9EA)) { moveTo(0f, -0.48f); lineTo(0.25f, -0.03f); lineTo(0.13f, -0.09f); lineTo(0.05f, 0.08f); lineTo(0f, -0.1f) }
}

private fun Brushwork.compass() {
    dot(0.03f, 0.04f, 0.49f, BLACK.fade(0.28f))
    dot(0f, 0f, 0.48f, rgb(0xB98A45))
    dot(0f, 0f, 0.42f, rgb(0xFBF0D2))
    at(0f, 0f, 1f, 45f) { around(4) { shape(rgb(0xB98A45)) { moveTo(0f, -0.3f); lineTo(0.07f, 0f); lineTo(-0.07f, 0f) } } }
    around(4) { i ->
        shape(rgb(if (i == 0) 0xBE3527 else 0x2C4A63)) { moveTo(0f, -0.4f); lineTo(0.09f, -0.06f); lineTo(0f, 0f) }
        shape(rgb(if (i == 0) 0xE9705E else 0x7798B2)) { moveTo(0f, -0.4f); lineTo(-0.09f, -0.06f); lineTo(0f, 0f) }
    }
    dot(0f, 0f, 0.055f, GOLD)
}

private fun Brushwork.isle() {
    oval(0f, 0.32f, 0.5f, 0.19f, rgb(0x5FC0D0))
    oval(0f, 0.3f, 0.43f, 0.14f, WHITE.fade(0.8f))
    oval(0f, 0.28f, 0.38f, 0.13f, rgb(0xF0D08C))
    trace(rgb(0x7A4B22), 0.08f) { moveTo(-0.08f, 0.28f); quadTo(-0.1f, 0f, 0.06f, -0.2f) }
    for (turn in floatArrayOf(-105f, -60f, -10f, 45f, 95f)) at(0.06f, -0.2f, 1f, turn) { at(0f, -0.19f, 0.44f) { leaf(rgb(0x3E8F48)) } }
    dot(0.02f, -0.15f, 0.045f, WALNUT)
    dot(0.11f, -0.14f, 0.045f, WALNUT)
}

private fun Brushwork.cross() {
    for (pass in 0..1) for (d in intArrayOf(-1, 1)) line(-0.26f, -0.26f * d, 0.26f, 0.26f * d, 0.2f - pass * 0.08f, if (pass == 0) CREAM else rgb(0xB5281C))
}

private fun Brushwork.boat() {
    shape(WALNUT) { moveTo(-0.46f, 0.12f); lineTo(0.46f, 0.12f); quadTo(0.34f, 0.44f, 0.2f, 0.44f); lineTo(-0.24f, 0.44f) }
    line(0f, 0.12f, 0f, -0.5f, 0.05f, WALNUT)
    shape(CREAM) { moveTo(0.04f, -0.48f); quadTo(0.42f, -0.2f, 0.36f, 0.04f); lineTo(0.04f, 0.04f) }
    shape(CREAM.darker(0.12f)) { moveTo(-0.04f, -0.36f); lineTo(-0.04f, 0.04f); lineTo(-0.34f, 0.04f) }
}

private fun Brushwork.rope(from: Float, to: Float, y: Float, w: Float) {
    line(from, y + w * 0.3f, to, y + w * 0.3f, w, BLACK.fade(0.28f))
    line(from, y, to, y, w, ROPE.darker(0.35f))
    val n = ((to - from) / (w * 0.75f)).toInt()
    for (i in 0..n) {
        val x = from + (to - from) * i / n
        line(x - w * 0.24f, y + w * 0.24f, x + w * 0.24f, y - w * 0.24f, w * 0.42f, if (i % 2 == 0) ROPE else ROPE.lighter(0.3f))
    }
}

private fun Brushwork.dhol() = at(0f, 0f, 1f, -14f) {
    shape(BLACK.fade(0.25f)) { moveTo(-0.32f, -0.24f); quadTo(0.04f, -0.42f, 0.4f, -0.24f); lineTo(0.4f, 0.32f); quadTo(0.04f, 0.5f, -0.32f, 0.32f) }
    shape(rgb(0xB23A2E)) { moveTo(-0.36f, -0.28f); quadTo(0f, -0.46f, 0.36f, -0.28f); lineTo(0.36f, 0.28f); quadTo(0f, 0.46f, -0.36f, 0.28f) }
    shape(WHITE.fade(0.2f)) { moveTo(-0.36f, -0.24f); quadTo(0f, -0.42f, 0.36f, -0.24f); lineTo(0.36f, -0.12f); quadTo(0f, -0.26f, -0.36f, -0.12f) }
    trace(CREAM, 0.045f) { moveTo(-0.32f, -0.28f); for (i in 1..6) lineTo(-0.32f + i * 0.107f, if (i % 2 == 1) 0.31f else -0.31f) }
    for (x in floatArrayOf(-0.37f, 0.37f)) {
        oval(x, 0f, 0.11f, 0.32f, GOLD)
        oval(x, 0f, 0.075f, 0.26f, CREAM)
    }
    oval(0.37f, 0f, 0.035f, 0.12f, WALNUT)
}

private fun Brushwork.bulb(x: Float, y: Float, color: Int) {
    glow(x, y, 0.3f, color, 0.6f)
    box(x - 0.05f, y - 0.17f, x + 0.05f, y - 0.06f, NIGHT)
    dot(x, y, 0.12f, color)
    dot(x, y, 0.075f, WHITE.fade(0.6f))
}

private fun Brushwork.lantern() {
    glow(0f, 0.08f, 0.6f, AMBER, 0.6f)
    ring(0f, -0.42f, 0.07f, 0.04f, NIGHT)
    shape(NIGHT) { moveTo(-0.1f, -0.36f); lineTo(0.1f, -0.36f); lineTo(0.3f, -0.18f); lineTo(-0.3f, -0.18f) }
    shape(AMBER) { moveTo(-0.24f, -0.18f); lineTo(0.24f, -0.18f); lineTo(0.18f, 0.32f); lineTo(-0.18f, 0.32f) }
    oval(0f, 0.12f, 0.1f, 0.18f, rgb(0xFFF3BE))
    for (x in -1..1) line(x * 0.24f, -0.18f, x * 0.18f, 0.32f, 0.04f, NIGHT)
    box(-0.25f, 0.31f, 0.25f, 0.42f, NIGHT, 0.03f)
}

private fun Brushwork.window() {
    shape(NIGHT.fade(0.6f)) { cusped(0.42f, 0.5f, 0.98f) }
    shape(STONE) { cusped(0.35f, 0.46f, 0.88f) }
    shape(rgb(0xF5A83C)) { cusped(0.25f, 0.42f, 0.72f) }
    shape(rgb(0xFFDD8A)) { cusped(0.14f, 0.42f, 0.46f) }
    line(0f, 0.4f, 0f, -0.2f, 0.035f, NIGHT.fade(0.7f))
    line(-0.22f, 0.1f, 0.22f, 0.1f, 0.035f, NIGHT.fade(0.7f))
}

/** An arch with small cusps, as on a haveli. */
private fun Path.cusped(half: Float, base: Float, height: Float) {
    val top = base - height
    moveTo(-half, base)
    lineTo(-half, top + height * 0.42f)
    quadTo(-half, top + height * 0.2f, -half * 0.55f, top + height * 0.22f)
    quadTo(-half * 0.45f, top + height * 0.05f, 0f, top)
    quadTo(half * 0.45f, top + height * 0.05f, half * 0.55f, top + height * 0.22f)
    quadTo(half, top + height * 0.2f, half, top + height * 0.42f)
    lineTo(half, base)
}

private fun Brushwork.bat() = shape(NIGHT) {
    moveTo(0f, -0.08f); lineTo(0.06f, -0.2f); lineTo(0.1f, -0.06f); quadTo(0.3f, -0.3f, 0.5f, -0.12f)
    quadTo(0.36f, -0.06f, 0.34f, 0.08f); quadTo(0.22f, 0f, 0.14f, 0.12f); lineTo(0f, 0.24f); lineTo(-0.14f, 0.12f)
    quadTo(-0.22f, 0f, -0.34f, 0.08f); quadTo(-0.36f, -0.06f, -0.5f, -0.12f); quadTo(-0.3f, -0.3f, -0.1f, -0.06f); lineTo(-0.06f, -0.2f)
}

private fun Brushwork.parquet() {
    dot(0.03f, 0.04f, 0.49f, BLACK.fade(0.28f))
    dot(0f, 0f, 0.49f, GOLD)
    dot(0f, 0f, 0.45f, WALNUT)
    around(8) {
        shape(MAPLE) { moveTo(0f, -0.43f); lineTo(0.1f, -0.2f); lineTo(0f, 0f) }
        shape(rgb(0xB07A42)) { moveTo(0f, -0.43f); lineTo(-0.1f, -0.2f); lineTo(0f, 0f) }
    }
    dot(0f, 0f, 0.07f, GOLD)
}

private fun Brushwork.button(color: Int) {
    ball(0f, 0f, 0.47f, color, 0f)
    ring(0f, 0f, 0.35f, 0.045f, color.darker(0.28f))
    arc(0f, 0f, 0.41f, 0.41f, 180f, 90f, 0.04f, WHITE.fade(0.7f))
    for (x in floatArrayOf(-0.12f, 0.12f)) for (y in floatArrayOf(-0.12f, 0.12f)) dot(x, y, 0.06f, WALNUT.darker(0.4f))
    for (d in intArrayOf(-1, 1)) line(-0.12f, -0.12f * d, 0.12f, 0.12f * d, 0.055f, CORAL)
}

private fun Brushwork.spool(thread: Int) {
    box(-0.3f, -0.4f, 0.4f, 0.5f, BLACK.fade(0.25f), 0.06f)
    box(-0.27f, -0.32f, 0.27f, 0.32f, thread)
    for (i in 0..6) line(-0.26f, -0.24f + i * 0.09f, 0.26f, -0.28f + i * 0.09f, 0.025f, thread.darker(0.35f))
    box(-0.27f, -0.32f, -0.12f, 0.32f, WHITE.fade(0.22f))
    box(0.14f, -0.32f, 0.27f, 0.32f, BLACK.fade(0.18f))
    for (y in floatArrayOf(-0.46f, 0.3f)) {
        box(-0.38f, y, 0.38f, y + 0.16f, rgb(0xC99A5B), 0.05f)
        box(-0.36f, y + 0.02f, 0.36f, y + 0.06f, MAPLE, 0.02f)
    }
}

private fun Brushwork.needle() {
    shape(BLACK.fade(0.3f)) { moveTo(0.05f, -0.5f); lineTo(0.08f, 0.38f); quadTo(0.05f, 0.5f, 0.01f, 0.38f) }
    shape(rgb(0xDDE4EC)) { moveTo(0f, -0.5f); lineTo(0.045f, 0.38f); quadTo(0f, 0.54f, -0.045f, 0.38f) }
    shape(rgb(0x8D99A8)) { moveTo(0f, -0.5f); lineTo(0.045f, 0.38f); lineTo(0.01f, 0.46f) }
    oval(0f, 0.38f, 0.014f, 0.06f, WALNUT)
}

/** A cord hanging from ([x1], [y]) to ([x2], [y]) with [count] things on it. */
private inline fun Brushwork.garland(x1: Float, x2: Float, y: Float, sag: Float, count: Int, hang: (Float, Float, Int) -> Unit) {
    trace(NIGHT.fade(0.35f), 0.05f) { moveTo(x1, y + 0.03f); quadTo((x1 + x2) / 2f, y + 0.03f + sag, x2, y + 0.03f) }
    trace(CREAM, 0.035f) { moveTo(x1, y); quadTo((x1 + x2) / 2f, y + sag, x2, y) }
    for (i in 0 until count) {
        val t = (i + 0.5f) / count
        hang(x1 + (x2 - x1) * t, y + 2f * t * (1f - t) * sag, i)
    }
}
