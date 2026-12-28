package com.ks.ludo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import com.ks.ludo.engine.Board
import com.ks.ludo.engine.Captured
import com.ks.ludo.engine.GameState
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Move
import com.ks.ludo.engine.Player
import com.ks.ludo.engine.Position
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

internal val yards = mapOf(
    LudoColor.RED to Offset(0f, 0f),
    LudoColor.GREEN to Offset(9f, 0f),
    LudoColor.YELLOW to Offset(9f, 9f),
    LudoColor.BLUE to Offset(0f, 9f),
)

/** Matches the bevelled outer frame inset baked by [bakeBoardBitmap]. */
internal const val FRAME_INSET_FRACTION = 0.016f

/** A place on the board in cells, and how big a token is there (1 fills a square). */
internal class Spot(val at: Offset, val scale: Float = 1f)

/** Where every token stands. Tokens that share a square stand side by side, smaller. */
internal fun spots(players: List<Player>, inwards: Float = 0f): Map<Pair<LudoColor, Int>, Spot> {
    val result = mutableMapOf<Pair<LudoColor, Int>, Spot>()
    val onCells = players.flatMap { p -> p.tokens.mapIndexed { i, position -> Triple(p.color, i, position) } }
        .filter { (color, token, position) ->
            when (position) {
                Position.YARD -> result[color to token] = Spot(yardSpot(color, token, inwards), 1.3f)
                Position.HOME -> result[color to token] = Spot(homeSpot(color, token), HOME_SCALE)
                else -> return@filter true
            }
            false
        }
    for ((cell, tokens) in onCells.groupBy { (color, _, position) -> Board.cell(color, position) }) {
        if (tokens.size == 2) {
            tokens.forEachIndexed { i, (color, token, _) ->
                val at = if (i == 0) 0.29f else 0.71f
                result[color to token] = Spot(Offset(cell.column + at, cell.row + at), 0.62f)
            }
            continue
        }
        val side = ceil(sqrt(tokens.size.toDouble())).toInt()
        val rows = (tokens.size + side - 1) / side
        tokens.forEachIndexed { i, (color, token, _) ->
            val x = (i % side + 0.5f) / side
            val y = 0.5f + (i / side - (rows - 1) / 2f) / side
            result[color to token] = Spot(Offset(cell.column + x, cell.row + y), 1f / side)
        }
    }
    return result
}

internal fun yardSpot(color: LudoColor, token: Int, inwards: Float = 0f): Offset = yards.getValue(color).let { yard ->
    yard + Offset(if (token % 2 == 0) 2.1f else 3.9f, if (token < 2) 2.1f else 3.9f) + towardsMiddle(yard) * inwards
}

/** One step from a home towards the middle of the board, along both sides. */
private fun towardsMiddle(yard: Offset) = Offset(if (yard.x < 7f) 1f else -1f, if (yard.y < 7f) 1f else -1f)

/** A finished token's size: four of them stand side by side. */
private const val HOME_SCALE = 0.5f

/** In the colour's own part of the middle, all four along its outer edge: what a board draws in the very middle stays free. */
private fun homeSpot(color: LudoColor, token: Int): Offset {
    val out = 1.22f
    val along = (token - 1.5f) * 0.5f
    return Offset(7.5f, 7.5f) + when (color) {
        LudoColor.RED -> Offset(-out, along)
        LudoColor.GREEN -> Offset(along, -out)
        LudoColor.YELLOW -> Offset(out, along)
        LudoColor.BLUE -> Offset(along, out)
    }
}

private fun cellCenter(color: LudoColor, token: Int, position: Int, inwards: Float): Offset =
    if (position == Position.YARD) yardSpot(color, token, inwards)
    else if (position == Position.HOME) homeSpot(color, token)
    else Board.cell(color, position).let { Offset(it.column + 0.5f, it.row + 0.5f) }

/** Position and lift height of the moving token along its path. */
private fun movingPose(move: Move, progress: Float, inwards: Float): Pair<Offset, Float> {
    val places = move.path.map { cellCenter(move.color, move.token, it, inwards) }
    if (places.size < 2) return places.first() to 0f
    val way = progress.coerceIn(0f, 1f) * (places.size - 1)
    val leg = floor(way).toInt().coerceIn(0, places.size - 2)
    val part = way - leg
    val lift = LifelikeMotion.hopLift(part)
    val pos = places[leg] + (places[leg + 1] - places[leg]) * part
    return pos to lift
}

/** Position and small settle bounce for a captured token running backwards to its yard. */
private fun returningPose(captured: Captured, progress: Float, inwards: Float): Pair<Offset, Float> {
    val returnPath = LifelikeMotion.captureReturnPath(captured)
    val places = returnPath.map { cellCenter(captured.color, captured.token, it, inwards) }
    if (places.size < 2) return places.first() to 0f
    val way = progress.coerceIn(0f, 1f) * (places.size - 1)
    val leg = floor(way).toInt().coerceIn(0, places.size - 2)
    val part = way - leg
    val pos = places[leg] + (places[leg + 1] - places[leg]) * part
    val bounce = LifelikeMotion.settleBounce(progress)
    return pos to bounce
}

/**
 * The lifelike board with cached bitmap artwork, active turn light, hopping tokens with trail,
 * simultaneous capture run-back animation, and accessible tap/D-pad targets (>= 48 dp).
 */
@Composable
fun BoardView(
    state: GameState,
    move: Move?,
    moveProgress: () -> Float,
    choices: List<Int>,
    describe: (Int) -> String,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
    captureProgress: () -> Float = { 0f },
    impactProgress: () -> Float = { 1f },
    activeTurn: LudoColor? = null,
    turnLight: () -> Float = { 0.72f },
    ringSpin: () -> Float = { 0f },
    reduceMotion: Boolean = false,
    onSkipAnimation: () -> Unit = {},
    isAnimating: Boolean = false,
    burst: LudoColor? = null,
    burstProgress: () -> Float = { 1f },
    scrolls: Boolean = false,
    firstChoice: FocusRequester? = null,
) {
    val chosen = LocalBoardTheme.current
    // What is on the screen: the tokens change together with the board, once that is drawn.
    var theme by remember { mutableStateOf(chosen) }
    val accent = MaterialTheme.colorScheme.primary
    val inwards = theme.layout.inwards
    val places = remember(state.players, inwards) { spots(state.players, inwards) }
    // From the top down, so that a tall token never hides the sign of the one below it.
    val drawn = remember(places) { places.entries.sortedBy { it.value.at.y } }
    val mover = state.movingColor
    val choose by rememberUpdatedState(onChoose)
    val skip by rememberUpdatedState(onSkipAnimation)
    val animatingNow by rememberUpdatedState(isAnimating)

    var boardPx by remember { mutableIntStateOf(0) }
    var boardBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var bakedPx by remember { mutableIntStateOf(0) }
    val covered = LocalCovered.current
    // Bake strictly one bitmap for the active theme at the size currently needed on screen, and none while the
    // chooser lies over it: 19 boards of this size are more memory than a small phone has to spare (LD-010).
    LaunchedEffect(chosen.id, boardPx, covered) {
        val same = bakedPx == boardPx && theme.id == chosen.id
        if (boardPx >= 120 && !same && !(covered && boardBitmap != null)) {
            // A window being resized bakes only the last size.
            if (boardBitmap != null && theme.id == chosen.id) delay(BAKE_WAIT_MILLIS)
            boardBitmap = withContext(Dispatchers.Default) {
                bakeBoardBitmap(chosen, boardPx).asImageBitmap()
            }
            theme = chosen
            bakedPx = boardPx
        }
    }

    val tap = { place: Offset ->
        if (animatingNow) {
            skip()
            true
        } else if (boardPx > 0) {
            val pad = boardPx * FRAME_INSET_FRACTION
            val unit = (boardPx - pad * 2f) / Board.SIZE.toFloat()
            val at = (place - Offset(pad, pad)) / unit
            val token = tapped(at, mover, state.player(mover).tokens, choices, places)
            if (token != null) choose(token)
            token != null
        } else false
    }
    val latestTap by rememberUpdatedState(tap)

    BoxWithConstraints(
        modifier
            .onSizeChanged { boardPx = it.width }
            .then(
                if (scrolls) Modifier.pointerInput(Unit) { detectTapGestures { latestTap(it) } }
                else Modifier.quickTap(onTap = tap),
            ),
    ) {
        val boardDp = maxWidth
        val padDp = boardDp * FRAME_INSET_FRACTION
        val cellDp = (boardDp - padDp * 2f) / Board.SIZE

        val image = boardBitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Dynamic layer: turn light glow, movable rings, tokens, hop trail, impact flash, capture return.
        Canvas(Modifier.fillMaxSize()) {
            val pad = size.width * FRAME_INSET_FRACTION
            val unit = (size.width - pad * 2f) / Board.SIZE
            val boardOrigin = Offset(pad, pad)

            // Active player's soft yard turn light (stops breathing after 6 s; steady under Reduce Motion).
            if (activeTurn != null) {
                val glowAlpha = turnLight()
                if (glowAlpha > 0f) {
                    val yardOrigin = boardOrigin + yards.getValue(activeTurn) * unit
                    val yardColor = theme.colors[activeTurn].fill
                    val round = theme.layout.home
                    if (round != null) {
                        val middle = yardOrigin + (Offset(3f, 3f) + towardsMiddle(yards.getValue(activeTurn)) * inwards) * unit
                        val glow = Brush.radialGradient(
                            0f to theme.homeGlow.copy(alpha = 0.24f * glowAlpha), 0.62f to yardColor.copy(alpha = 0.4f * glowAlpha), 1f to Color.Transparent,
                            center = middle, radius = unit * (round + 0.75f),
                        )
                        drawCircle(glow, unit * (round + 0.75f), middle)
                        drawCircle(theme.homeGlow.copy(alpha = 0.7f * glowAlpha), unit * round, middle, style = Stroke((unit * 0.13f).coerceAtLeast(2.2f)))
                    } else {
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.homeGlow.copy(alpha = 0.24f * glowAlpha), yardColor.copy(alpha = 0.36f * glowAlpha), Color.Transparent),
                                center = yardOrigin + Offset(3f, 3f) * unit,
                                radius = unit * 3.8f,
                            ),
                            topLeft = yardOrigin + Offset(unit * 0.08f, unit * 0.08f),
                            size = Size(unit * 5.84f, unit * 5.84f),
                            cornerRadius = CornerRadius(unit * 0.42f),
                        )
                        drawRoundRect(
                            color = theme.homeGlow.copy(alpha = 0.55f * glowAlpha),
                            topLeft = yardOrigin + Offset(unit * 0.14f, unit * 0.14f),
                            size = Size(unit * 5.72f, unit * 5.72f),
                            cornerRadius = CornerRadius(unit * 0.40f),
                            style = Stroke(width = (unit * 0.11f).coerceAtLeast(2.2f)),
                        )
                    }
                }
            }

            val movingKey = move?.let { it.color to it.token }
            val returningKeys = if (move != null && move.captured.isNotEmpty() && captureProgress() > 0f) {
                move.captured.map { it.color to it.token }.toSet()
            } else emptySet()

            val spinDeg = if (reduceMotion) 0f else ringSpin() * 360f
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(unit * 0.24f, unit * 0.16f), 0f)

            // Static tokens.
            for ((who, spot) in drawn) {
                if (who == movingKey || who in returningKeys) continue
                val center = boardOrigin + spot.at * unit
                val tokenRadius = unit * 0.50f * spot.scale
                if (who.first == mover && who.second in choices) {
                    withTransform({ rotate(spinDeg, center) }) {
                        drawCircle(
                            color = accent.copy(alpha = 0.92f),
                            radius = tokenRadius + unit * 0.22f,
                            center = center,
                            style = Stroke(width = (unit * 0.10f).coerceAtLeast(2.2f), pathEffect = dashEffect),
                        )
                    }
                    drawCircle(
                        color = theme.colors.thread.copy(alpha = 0.55f),
                        radius = tokenRadius + unit * 0.10f,
                        center = center,
                        style = Stroke(width = (unit * 0.06f).coerceAtLeast(1.4f)),
                    )
                }
                drawLifelikeToken(who.first, center, tokenRadius, theme)
            }

            // Moving / capturing token with fading thread dot trail.
            if (move != null) {
                val p = moveProgress().coerceIn(0f, 1f)
                val (pos, lift) = movingPose(move, p, inwards)
                if (reduceMotion) {
                    val dest = cellCenter(move.color, move.token, move.path.last(), inwards)
                    val start = cellCenter(move.color, move.token, move.path.first(), inwards)
                    drawLifelikeToken(move.color, boardOrigin + start * unit, unit * 0.52f, theme, alpha = 1f - p)
                    drawLifelikeToken(move.color, boardOrigin + dest * unit, unit * 0.52f, theme, alpha = p)
                } else {
                    // Fading dot trail behind the hopping token.
                    val trailColor = theme.colors[move.color].fill
                    for (stepBack in 1..4) {
                        val trailP = (p - stepBack * 0.055f).coerceAtLeast(0f)
                        if (trailP > 0f && trailP < p) {
                            val (tPos, _) = movingPose(move, trailP, inwards)
                            drawCircle(
                                color = trailColor.copy(alpha = (0.45f - stepBack * 0.09f).coerceAtLeast(0.08f)),
                                radius = unit * (0.20f - stepBack * 0.03f),
                                center = boardOrigin + tPos * unit,
                            )
                        }
                    }
                    drawLifelikeToken(
                        color = move.color,
                        center = boardOrigin + pos * unit,
                        radius = unit * 0.54f,
                        theme = theme,
                        lift = if (p >= 1f) 0f else lift,
                    )
                }

                // Short impact flash ring when landing on captured token(s).
                val imp = impactProgress()
                if (move.captured.isNotEmpty() && imp in 0.001f..0.999f) {
                    val impactCenter = boardOrigin + cellCenter(move.color, move.token, move.path.last(), inwards) * unit
                    drawCircle(
                        color = theme.cornerOrnament.copy(alpha = (1f - imp) * 0.9f),
                        radius = unit * (0.35f + imp * 1.1f),
                        center = impactCenter,
                        style = Stroke(width = (unit * 0.14f * (1f - imp)).coerceAtLeast(1.5f)),
                    )
                }

                // Captured tokens running backwards simultaneously to their yards (<= 0.9 s).
                val cp = captureProgress()
                if (move.captured.isNotEmpty() && cp > 0f) {
                    for (cap in move.captured) {
                        if (reduceMotion) {
                            val from = boardOrigin + cellCenter(cap.color, cap.token, cap.position, inwards) * unit
                            val to = boardOrigin + yardSpot(cap.color, cap.token, inwards) * unit
                            drawLifelikeToken(cap.color, from, unit * 0.48f, theme, alpha = 1f - cp)
                            drawLifelikeToken(cap.color, to, unit * 0.56f, theme, alpha = cp)
                        } else {
                            val (capPos, bounce) = returningPose(cap, cp, inwards)
                            drawLifelikeToken(
                                color = cap.color,
                                center = boardOrigin + capPos * unit,
                                radius = unit * 0.48f,
                                theme = theme,
                                lift = bounce + 0.18f,
                            )
                        }
                    }
                }
            }
        }

        if (burst != null) {
            Canvas(Modifier.fillMaxSize()) {
                val pad = size.width * FRAME_INSET_FRACTION
                val unit = (size.width - pad * 2f) / Board.SIZE
                drawHomeBurst(Offset(pad, pad) + homeTriangleCenter(burst) * unit, unit, burstProgress(), theme.colors[burst].fill)
            }
        }

        for (token in choices) key(token) {
            TokenButton(
                at = places.getValue(mover to token).at,
                cell = cellDp,
                pad = padDp,
                board = boardDp,
                description = describe(token),
                modifier = Modifier.testTag("token-$token")
                    .then(if (firstChoice != null && token == choices.first()) Modifier.focusRequester(firstChoice) else Modifier),
            ) { choose(token) }
        }
    }
}

/** The token a tap at [at] (in cells) means, or null. Every yard token moves alike: anywhere in the yard will do. */
internal fun tapped(at: Offset, mover: LudoColor, tokens: List<Int>, choices: List<Int>, places: Map<Pair<LudoColor, Int>, Spot>): Int? {
    val inYard = (at - yards.getValue(mover)).let { it.x in 0f..6f && it.y in 0f..6f }
    choices.firstOrNull { inYard && tokens[it] == Position.YARD }?.let { return it }
    fun away(token: Int) = (places.getValue(mover to token).at - at).getDistance()
    return choices.minByOrNull(::away)?.takeIf { away(it) <= TAP_REACH }
}

/** Before another board is baked. */
internal const val BAKE_WAIT_MILLIS = 120L

/** The board chooser lies over this screen: what is behind it draws no new pictures until it is gone. */
val LocalCovered = compositionLocalOf { false }

/** How far from a token a tap still counts, in cells. */
private const val TAP_REACH = 1.6f

/** A token target for screen readers and keyboard/D-pad (always >= 48 dp, even on small phones). */
@Composable
private fun TokenButton(at: Offset, cell: Dp, pad: Dp, board: Dp, description: String, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val ring = MaterialTheme.colorScheme.primary
    val target = maxOf(48.dp, cell)
    val left = (pad + at.x * cell - target / 2).coerceIn(0.dp, (board - target).coerceAtLeast(0.dp))
    val top = (pad + at.y * cell - target / 2).coerceIn(0.dp, (board - target).coerceAtLeast(0.dp))
    Box(
        Modifier
            .offset(left, top)
            .size(target)
            .then(modifier)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                val enter = event.key == Key.Enter || event.key == Key.DirectionCenter || event.key == Key.Spacebar
                if (enter && event.type == KeyEventType.KeyUp) onClick()
                enter
            }
            .focusable()
            .semantics {
                contentDescription = description
                role = Role.Button
                onClick { onClick(); true }
            },
    ) {
        if (focused) {
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(ring, cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(2.5.dp.toPx()))
            }
        }
    }
}
