package com.ks.ludo.ui

import com.ks.ludo.engine.Captured
import com.ks.ludo.engine.Mode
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
        val phase = (safeMs % TURN_BREATH_MILLIS).toDouble() / TURN_BREATH_MILLIS
        val breath = (0.5 - 0.5 * kotlin.math.cos(phase * 2.0 * PI)).toFloat()
        return 0.36f + 0.58f * breath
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
        val scaled = 180L + maxSteps * 22L
        return scaled.coerceIn(220L, CAPTURE_MAX_RETURN_MILLIS)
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
     * Table-top orientation: top player names rotate 180° to face opposite seats only when
     * 2+ humans share a portrait touch device (never on TV or solo against computers).
     */
    fun shouldRotateTopNames(mode: Mode, humanCount: Int, isWide: Boolean, isTv: Boolean): Boolean =
        !isTv && !isWide && humanCount >= 2 && mode.colors.size >= 3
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
)

/**
 * Computes responsive dimensions for every screen size (360×640 phone, Pixel 11, foldable,
 * 8" tablet, 12.1" Lenovo tablet upright & wide, split screen, and Google TV).
 *
 * Upright keeps side margins <= 8 dp so the board claims the full width.
 * Wide fills available height while leaving comfortable flanking space for player pads.
 */
fun computeResponsiveMetrics(widthDp: Float, heightDp: Float, fontScale: Float = 1f): BoardLayoutMetrics {
    val safeW = widthDp.coerceAtLeast(240f)
    val safeH = heightDp.coerceAtLeast(240f)
    val isWide = safeW > safeH
    val marginDp = 8f
    val clampedFont = fontScale.coerceIn(1f, 1.8f)

    val boardSideDp = if (isWide) {
        // Reserve flanking space for left and right player pads proportional to width.
        val minPadPair = (safeW * 0.28f).coerceIn(220f, 380f)
        min(safeH - marginDp * 2f, safeW - minPadPair).coerceAtLeast(200f)
    } else {
        // Upright: full width minus at most 8 dp on each side, leaving room for pads + status.
        val padReserve = (safeH * 0.26f * (0.9f + 0.1f * clampedFont)).coerceIn(180f, 340f)
        min(safeW - marginDp * 2f, (safeH - padReserve).coerceAtLeast(200f)).coerceAtLeast(200f)
    }

    val dieSizeDp = (boardSideDp * 0.145f).coerceIn(44f, 112f)
    val badgeSizeDp = (boardSideDp * 0.052f).coerceIn(20f, 38f)
    val arrowSizeDp = (dieSizeDp * 0.44f).coerceIn(20f, 44f)
    val padPaddingDp = (boardSideDp * 0.02f).coerceIn(8f, 16f)

    return BoardLayoutMetrics(
        boardSideDp = boardSideDp,
        dieSizeDp = dieSizeDp,
        badgeSizeDp = badgeSizeDp,
        arrowSizeDp = arrowSizeDp,
        padPaddingDp = padPaddingDp,
        marginDp = marginDp,
        isWide = isWide,
    )
}
