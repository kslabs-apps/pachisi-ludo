package com.ks.ludo.ui

import com.ks.ludo.engine.Captured
import com.ks.ludo.engine.Mode
import com.ks.ludo.engine.PlayerKind
import com.ks.ludo.engine.Position
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure animation, turn-light, capture-path, sound-variation, and responsive-layout math for Spec 18.
 * Kept free of Android framework types so every rule is fast and directly unit-testable.
 */
object LifelikeMotion {
    /** One smooth breath of the active player's turn light (Spec 18 §1b B). */
    const val TURN_BREATH_MILLIS = 1_500L

    /** After 6 s with no tap, the turn light stops breathing and stays steadily lit (0% idle CPU). */
    const val TURN_REST_MILLIS = 6_000L

    /** Smooth transition when turn light moves to the next player. */
    const val TURN_HANDOFF_MILLIS = 250L

    /** Maximum total duration for any captured token(s) to run backwards to their yard. */
    const val CAPTURE_MAX_RETURN_MILLIS = 900L

    /** Short crossfade duration used when system "Reduce motion" is enabled. */
    const val CAPTURE_REDUCE_MOTION_MILLIS = 200L

    /** Brief impact touch beat between capture landing and run-back. */
    const val CAPTURE_IMPACT_MILLIS = 110L

    /** Active player's yard light opacity (0..1): steady when resting or under Reduce Motion. */
    fun turnLightIntensity(elapsedMs: Long, reduceMotion: Boolean): Float {
        if (reduceMotion || elapsedMs >= TURN_REST_MILLIS) return 0.72f
        val safeMs = elapsedMs.coerceAtLeast(0L)
        // Starts and rests at the same brightness, so it never jumps.
        val phase = (safeMs % TURN_BREATH_MILLIS).toDouble() / TURN_BREATH_MILLIS
        return 0.72f + 0.24f * sin(phase * 2.0 * PI).toFloat()
    }

    /** True once the turn light must stop animating and rest at a steady glow. */
    fun isTurnLightResting(elapsedMs: Long, reduceMotion: Boolean): Boolean =
        reduceMotion || elapsedMs >= TURN_REST_MILLIS

    /**
     * Exact positions a captured token runs back through from where it stood back to [Position.YARD].
     * Always ends at [Position.YARD] and includes every track step backwards.
     */
    fun captureReturnPath(captured: Captured): List<Int> {
        if (captured.position <= Position.YARD) return listOf(Position.YARD)
        val path = ArrayList<Int>(captured.position + 2)
        for (pos in captured.position downTo Position.FIRST) {
            path.add(pos)
        }
        path.add(Position.YARD)
        return path
    }

    /** Duration for simultaneous run-back of [captures]: capped strictly at [CAPTURE_MAX_RETURN_MILLIS]. */
    fun captureReturnDurationMs(captures: List<Captured>, reduceMotion: Boolean): Long {
        if (captures.isEmpty()) return 0L
        if (reduceMotion) return CAPTURE_REDUCE_MOTION_MILLIS
        val maxSteps = captures.maxOf { (captureReturnPath(it).size - 1).coerceAtLeast(1) }
        val scaled = 260L + maxSteps * 28L
        return scaled.coerceIn(320L, CAPTURE_MAX_RETURN_MILLIS)
    }

    /** Smooth airborne arc height (0..1) within one hop between adjacent cells. */
    fun hopLift(legPart: Float): Float = sin(PI * legPart.coerceIn(0f, 1f)).toFloat()

    /** Small landing bounce into a yard home circle near the end of a capture run (0..1). */
    fun settleBounce(progress: Float): Float {
        if (progress < 0.85f) return 0f
        val u = ((progress - 0.85f) / 0.15f).coerceIn(0f, 1f)
        return sin(PI * u).toFloat() * 0.18f
    }

    /** Cycles through distinct dice roll sound variants so consecutive rolls never repeat back to back. */
    fun rollSoundVariant(rollSequence: Int, variantCount: Int = 4): Int {
        if (variantCount <= 1) return 0
        val s = rollSequence.coerceAtLeast(0)
        if (variantCount == 2) return s % 2
        // Within each bucket we increment by 1; across a bucket boundary the shift jumps by 2 (mod n),
        // so consecutive values are mathematically guaranteed distinct for every variantCount >= 3.
        return (s + s / variantCount) % variantCount
    }

    /** Slightly rises the pitch of wooden hop taps as a token moves further along its roll. */
    fun hopPlaybackRate(hopIndex: Int): Float = (0.98f + hopIndex.coerceIn(0, 6) * 0.045f).coerceAtMost(1.26f)

    /**
     * Table-top orientation: the card of a person in a top seat turns 180° to face them, when
     * 2+ people share a portrait touch device (never on TV, solo, or for the computer).
     */
    fun shouldTurnTopCard(mode: Mode, seat: PlayerKind, humanCount: Int, isWide: Boolean, isTv: Boolean): Boolean =
        !isTv && !isWide && seat == PlayerKind.HUMAN && humanCount >= 2 && mode.colors.size >= 3
}

/** Smoothly scaled board and chrome sizes computed from the available viewport in dp. */
data class BoardLayoutMetrics(
    val boardSideDp: Float,
    val dieSizeDp: Float,
    val badgeSizeDp: Float,
    val arrowSizeDp: Float,
    val padPaddingDp: Float,
    val marginDp: Float,
    val isWide: Boolean,
    /** The die stands beside the name instead of under it: where height is short. */
    val sideDie: Boolean = false,
    /** What the pads, the prompt and the gaps need beside the board, in dp of height. */
    val chromeDp: Float = 0f,
)

/** Die, badge, arrow and padding that go with a board of [side] dp. */
private fun chromeFor(side: Float, margin: Float, wide: Boolean, sideDie: Boolean = false, chrome: Float = 0f): BoardLayoutMetrics {
    val die = (side * 0.145f).coerceIn(44f, 112f)
    return BoardLayoutMetrics(
        boardSideDp = side, dieSizeDp = die, badgeSizeDp = (side * 0.052f).coerceIn(20f, 38f),
        arrowSizeDp = (die * 0.44f).coerceIn(20f, 44f), padPaddingDp = (side * 0.02f).coerceIn(8f, 16f),
        marginDp = margin, isWide = wide, sideDie = sideDie, chromeDp = chrome,
    )
}

/** The height a pad takes, from the lines of text it holds (`PlayerPad`). */
private fun padHeight(m: BoardLayoutMetrics, font: Float, sideDie: Boolean): Float {
    val large = m.dieSizeDp >= 64f
    val name = maxOf((if (large) 28f else 20f) * font, m.badgeSizeDp)
    val seat = (if (large) 24f else 16f) * font + 12f
    return 2 * m.padPaddingDp + if (sideDie) maxOf(m.dieSizeDp, name + seat) else name + maxOf(m.dieSizeDp, seat)
}

/**
 * Computes responsive dimensions for every screen size (360x640 phone, Pixel 11, foldable, 8" and 12" tablet
 * upright and wide, split screen, Google TV). Upright the board takes the whole width less 8 dp on each side when
 * the pads and the prompt fit beside it; where height is short the die goes beside the name first, then the board
 * gets smaller, so that everything is in sight without scrolling.
 */
fun computeResponsiveMetrics(widthDp: Float, heightDp: Float, fontScale: Float = 1f): BoardLayoutMetrics {
    val safeW = widthDp.coerceAtLeast(240f)
    val safeH = heightDp.coerceAtLeast(240f)
    val margin = 8f
    val font = fontScale.coerceIn(1f, 2f)

    if (safeW > safeH) {
        // Reserve flanking space for left and right player pads proportional to width.
        val pads = (safeW * 0.28f).coerceIn(220f, 380f)
        return chromeFor(min(safeH - margin * 2f, safeW - pads).coerceAtLeast(200f), margin, wide = true)
    }

    // The prompt's two lines and its padding, three gaps, and the edges of the column.
    val rest = 44f * font + 12f + 4f + 3 * 6f + 8f
    fun fit(side: Float, sideDie: Boolean) = chromeFor(side, margin, wide = false, sideDie).let { it.copy(chromeDp = rest + 2 * padHeight(it, font, sideDie)) }
    val full = safeW - margin * 2f
    val least = min(full, maxOf(200f, full * 0.62f))
    // Large text needs the whole width of a pad for a name: the die stays under it, and a small phone scrolls.
    val beside = fontScale < 1.3f
    fit(full, sideDie = false).let { if (it.boardSideDp + it.chromeDp <= safeH) return it }
    var side = full
    while (side > least) {
        fit(side, sideDie = beside).let { if (it.boardSideDp + it.chromeDp <= safeH) return it }
        side -= 4f
    }
    return if (beside) fit(least, sideDie = true) else fit(maxOf(least, min(full, safeH * 0.6f)), sideDie = false)
}
