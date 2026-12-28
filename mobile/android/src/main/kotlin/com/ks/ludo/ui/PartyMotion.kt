package com.ks.ludo.ui

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// Only numbers and no Android types, so that it is tested without a phone.

/** How the celebration moves, by the milliseconds since it began. Everything has come to rest at [MILLIS]. */
object PartyMotion {
    const val MILLIS = 5_000

    /** The cup at rest looks a little down at the player's side, so that one sees into it. */
    const val PITCH = 0.24f

    private const val FALL = 480f
    private const val STILL = 4_700f

    /** How high the cup is over its place, in cup heights: it drops in and bounces twice. */
    fun cupLift(ms: Float): Float = when {
        ms < FALL -> 0.9f * (1 - (ms / FALL) * (ms / FALL))
        ms < 760f -> hop((ms - FALL) / 280f, 0.12f)
        ms < 930f -> hop((ms - 760f) / 170f, 0.04f)
        else -> 0f
    }

    private fun hop(t: Float, height: Float) = 4 * height * t * (1 - t)

    /** It grows while it falls. */
    fun cupScale(ms: Float): Float = 0.6f + 0.4f * (ms / FALL).coerceIn(0f, 1f)

    /** Two and a half turns that get slower and end with the star in front. */
    fun cupYaw(ms: Float): Float = -5 * PI.toFloat() * slowing(ms)

    fun rayAlpha(ms: Float): Float = ((ms - 350f) / 500f).coerceIn(0f, 1f)

    /** In degrees. */
    fun rayTurn(ms: Float): Float = -80f * slowing(ms)

    private fun slowing(ms: Float): Float {
        val left = 1 - (ms / STILL).coerceIn(0f, 1f)
        return left * left
    }

    /** One colour side of a piece of paper that turns over: its width from 0 to 1, below 0 when the back shows. */
    fun paperWidth(turns: Float): Float = cos(turns * 2 * PI.toFloat())

    /** The side of the cup in dp: what the words leave [free], a part of the [width], never lost and never huge. */
    fun cupSide(free: Float, width: Float): Float = min(free, width).coerceIn(88f, 260f)

    /** From 1 to 0 and back without a jump: how strongly glitter twinkles. */
    fun twinkle(t: Float): Float = abs(sin(t * PI.toFloat()))
}

/** Where a firework goes off, as a part of the screen, and when, in milliseconds. */
internal class Firework(val x: Float, val y: Float, val at: Float)

internal val Fireworks = listOf(Firework(0.2f, 0.17f, 450f), Firework(0.82f, 0.13f, 1_150f), Firework(0.5f, 0.09f, 1_950f))
internal const val FIREWORK_MILLIS = 1_250f

/** A piece of paper: where it starts and how it falls (all times in milliseconds). */
internal class Paper(
    val x: Float, val start: Float, val fall: Float, val sway: Float, val swayRate: Float,
    val spin: Float, val tumble: Float, val w: Float, val h: Float, val color: Int,
)

/** The confetti of one layer. The [near] one has fewer, larger and quicker pieces. All are gone at the end. */
internal fun papers(near: Boolean): List<Paper> {
    val random = Random(if (near) 11 else 23)
    val size = if (near) 1.45f else 0.85f
    return List(if (near) 38 else 64) {
        Paper(
            x = random.nextFloat(), start = 250f + random.nextFloat() * 1_600f,
            fall = (if (near) 2_000f else 2_500f) + random.nextFloat() * 600f,
            sway = 0.01f + random.nextFloat() * 0.035f, swayRate = 1f + random.nextFloat() * 1.6f,
            spin = -260f + random.nextFloat() * 520f, tumble = 2f + random.nextFloat() * 3.5f,
            w = (6f + random.nextFloat() * 5f) * size, h = (5f + random.nextFloat() * 4f) * size,
            color = random.nextInt(1000),
        )
    }
}
