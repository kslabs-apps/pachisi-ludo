package com.ks.ludo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import androidx.compose.material3.MaterialTheme
import com.ks.ludo.engine.Board
import com.ks.ludo.engine.GameState
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Move
import com.ks.ludo.engine.Player
import com.ks.ludo.engine.Position
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

private val yards = mapOf(
    LudoColor.RED to Offset(0f, 0f), LudoColor.GREEN to Offset(9f, 0f),
    LudoColor.YELLOW to Offset(9f, 9f), LudoColor.BLUE to Offset(0f, 9f),
)

/** A place on the board in cells, and how big a token is there (1 fills a square). */
internal class Spot(val at: Offset, val scale: Float = 1f)

/** Where every token stands. Tokens that share a square stand side by side, smaller. */
internal fun spots(players: List<Player>): Map<Pair<LudoColor, Int>, Spot> {
    val result = mutableMapOf<Pair<LudoColor, Int>, Spot>()
    val onCells = players.flatMap { p -> p.tokens.mapIndexed { i, position -> Triple(p.color, i, position) } }
        .filter { (color, token, position) ->
            when (position) {
                Position.YARD -> result[color to token] = Spot(yardSpot(color, token), 1.3f)
                Position.HOME -> result[color to token] = Spot(homeSpot(color, token), 0.56f)
                else -> return@filter true
            }
            false
        }
    for ((cell, tokens) in onCells.groupBy { (color, _, position) -> Board.cell(color, position) }) {
        if (tokens.size == 2) {
            // Corner to corner leaves two tokens the most room.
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

private fun yardSpot(color: LudoColor, token: Int): Offset =
    yards.getValue(color) + Offset(if (token % 2 == 0) 2.1f else 3.9f, if (token < 2) 2.1f else 3.9f)

/** In the colour's own triangle: three tokens along its base, the fourth towards the middle. */
private fun homeSpot(color: LudoColor, token: Int): Offset {
    val out = if (token < 3) 1.16f else 0.58f
    val along = if (token < 3) (token - 1) * 0.58f else 0f
    return Offset(7.5f, 7.5f) + when (color) {
        LudoColor.RED -> Offset(-out, along)
        LudoColor.GREEN -> Offset(along, -out)
        LudoColor.YELLOW -> Offset(out, along)
        LudoColor.BLUE -> Offset(along, out)
    }
}

/** A moving token between two squares of its path, with a small hop. */
private fun onTheWay(move: Move, progress: Float): Offset {
    val places = move.path.map { position ->
        if (position == Position.YARD) yardSpot(move.color, move.token)
        else Board.cell(move.color, position).let { Offset(it.column + 0.5f, it.row + 0.5f) }
    }
    val way = progress * (places.size - 1)
    val leg = floor(way).toInt().coerceIn(0, places.size - 2)
    val part = way - leg
    val hop = 0.3f * sin(PI * part).toFloat()
    return places[leg] + (places[leg + 1] - places[leg]) * part - Offset(0f, hop)
}

/**
 * The board with its tokens. [choices] are the tokens the player may move now: each is ringed, takes a tap
 * near it, and is a button for a screen reader or a keyboard.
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
    burst: LudoColor? = null,
    burstProgress: () -> Float = { 1f },
    scrolls: Boolean = false,
) {
    val colors = LocalBoardColors.current
    val accent = MaterialTheme.colorScheme.primary
    val ground = MaterialTheme.colorScheme.background
    val places = remember(state.players) { spots(state.players) }
    val mover = state.movingColor
    val choose by rememberUpdatedState(onChoose)

    var width by remember { mutableIntStateOf(0) }
    val tap = { place: Offset ->
        val at = place / (width / Board.SIZE.toFloat())
        val token = tapped(at, mover, state.player(mover).tokens, choices, places)
        if (token != null) choose(token)
        token != null
    }
    val latest by rememberUpdatedState(tap)

    BoxWithConstraints(
        modifier.onSizeChanged { width = it.width }.then(
            if (scrolls) Modifier.pointerInput(Unit) { detectTapGestures { latest(it) } } else Modifier.quickTap(onTap = tap),
        ),
    ) {
        val cell = maxWidth / Board.SIZE
        Canvas(Modifier.fillMaxSize()) { drawBoard(colors, ground) }
        Canvas(Modifier.fillMaxSize()) {
            val unit = size.width / Board.SIZE
            val moving = move?.let { it.color to it.token }
            for ((who, spot) in places) {
                if (who == moving) continue
                if (who.first == mover && who.second in choices) {
                    drawCircle(accent, unit * (0.46f * spot.scale + 0.2f), spot.at * unit)
                    drawCircle(colors.thread, unit * (0.46f * spot.scale + 0.08f), spot.at * unit)
                }
                drawToken(who.first, spot.at * unit, unit * 0.46f * spot.scale, colors)
            }
            if (move != null) drawToken(move.color, onTheWay(move, moveProgress()) * unit, unit * 0.52f, colors)
        }
        if (burst != null) Canvas(Modifier.fillMaxSize()) {
            val unit = size.width / Board.SIZE
            drawSparkBurst(homeTriangleCenter(burst) * unit, unit, burstProgress(), colors[burst].fill)
        }
        for (token in choices) key(token) {
            TokenButton(places.getValue(mover to token).at, cell, describe(token), Modifier.testTag("token-$token")) { choose(token) }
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

/** How far from a token a tap still counts, in cells. */
private const val TAP_REACH = 1.6f

/** A token for a screen reader and the keyboard. Touch is handled by the board: neighbours would overlap. */
@Composable
private fun TokenButton(at: Offset, cell: Dp, description: String, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val ring = MaterialTheme.colorScheme.primary
    val target = maxOf(48.dp, cell)
    val board = cell * Board.SIZE
    Box(
        // Place first: semantics before the offset would put the screen reader's frame in the corner of the board.
        Modifier
            .offset((at.x * cell - target / 2).coerceIn(0.dp, board - target), (at.y * cell - target / 2).coerceIn(0.dp, board - target))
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
        if (focused) Canvas(Modifier.fillMaxSize()) { drawRoundRect(ring, cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(2.dp.toPx())) }
    }
}

private fun DrawScope.drawBoard(colors: BoardColors, ground: Color) {
    val unit = size.width / Board.SIZE
    fun cell(column: Int, row: Int) = Offset(column * unit, row * unit)
    fun middle(column: Int, row: Int) = Offset((column + 0.5f) * unit, (row + 0.5f) * unit)
    val square = Size(unit, unit)
    val line = (unit * 0.04f).coerceAtLeast(1f)

    for ((color, corner) in yards) {
        val dye = colors[color]
        val at = corner * unit
        // The yard: dyed cloth with a stitched border and a ground for the four tokens.
        drawRoundRect(dye.fill, at + Offset(unit * 0.12f, unit * 0.12f), Size(unit * 5.76f, unit * 5.76f), CornerRadius(unit * 0.5f))
        for (i in 0..8) {
            val step = 0.6f + i * 0.6f
            for (stitch in listOf(Offset(step, 0.6f), Offset(step, 5.4f), Offset(0.6f, step), Offset(5.4f, step))) {
                drawDiamond(at + stitch * unit, unit * 0.14f, dye.on.copy(alpha = 0.75f))
            }
        }
        drawRoundRect(colors.cell, at + Offset(unit, unit), Size(unit * 4, unit * 4), CornerRadius(unit * 0.4f))
        for (token in 0 until Board.TOKENS) {
            drawCircle(dye.fill, unit * 0.62f, yardSpot(color, token) * unit, style = Stroke(line * 1.5f))
        }
    }

    Board.trackCells.forEachIndexed { index, (column, row) ->
        val start = LudoColor.entries.find { it.startSquare == index }
        drawRect(if (start != null) colors[start].fill else colors.cell, cell(column, row), square)
        if (index in Board.safeSquares) {
            drawStar(middle(column, row), unit * 0.34f, if (start != null) colors[start].on.copy(alpha = 0.85f) else colors.mark)
        }
    }
    for (color in LudoColor.entries) for (position in Position.COLUMN until Position.HOME) {
        val (column, row) = Board.cell(color, position)
        drawRect(colors[color].fill, cell(column, row), square)
    }
    // One grid over the cross.
    for (i in 0..Board.SIZE) {
        val from = if (i in 6..9) 0 else 6
        drawLine(colors.line, cell(i, from), cell(i, Board.SIZE - from), line)
        drawLine(colors.line, cell(from, i), cell(Board.SIZE - from, i), line)
    }

    // Home: four triangles that meet in the middle.
    val center = Offset(7.5f, 7.5f) * unit
    val corners = listOf(cell(6, 9), cell(6, 6), cell(9, 6), cell(9, 9))
    for (color in LudoColor.entries) {
        val (a, b) = corners[color.ordinal] to corners[(color.ordinal + 1) % 4]
        val triangle = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(center.x, center.y); close() }
        drawPath(triangle, colors[color].fill)
        drawPath(triangle, ground, style = Stroke(line * 1.5f))
    }
}
