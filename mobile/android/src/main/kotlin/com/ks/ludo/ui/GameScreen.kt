package com.ks.ludo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.ks.ludo.GameController
import com.ks.ludo.R
import com.ks.ludo.engine.Board
import com.ks.ludo.engine.Computer
import com.ks.ludo.engine.GameEvent
import com.ks.ludo.engine.GameEvents
import com.ks.ludo.engine.GameState
import com.ks.ludo.engine.Ludo
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Outcome
import com.ks.ludo.engine.Phase
import com.ks.ludo.engine.PlayerKind
import com.ks.ludo.engine.Position
import com.ks.ludo.sound.Sound
import com.ks.ludo.sound.SoundPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ROLL_MILLIS = 280
private const val STEP_MILLIS = 85
private const val READ_MILLIS = 500L
private const val THINK_MILLIS = 200L
/** Before the app plays a person's only move: long enough to see the roll, no wait. */
private const val ONLY_MOVE_MILLIS = 150L
private const val BURST_MILLIS = 650
private const val CELEBRATION_MILLIS = 3600

@Composable
fun GameScreen(controller: GameController, state: GameState, sound: SoundPlayer, onBack: () -> Unit) {
    val shown = controller.shown
    val step = shown?.step
    var settled by remember(shown?.id) { mutableStateOf(shown == null || shown.id <= controller.settled) }
    val progress = remember(shown?.id) { Animatable(if (settled) 1f else 0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    // A token home: sparks on its home triangle, played beside the game, never holding it up.
    var burst by remember { mutableStateOf<LudoColor?>(null) }
    val burstProgress = remember { Animatable(1f) }

    // Shows the last roll or move, then plays for the computer. Stops while the app is in the background.
    LaunchedEffect(shown?.id, state) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!settled && step != null && shown != null) {
                val move = step.move
                val millis = move?.let { (it.path.size - 1) * STEP_MILLIS } ?: ROLL_MILLIS
                val events = GameEvents.of(shown.before, step)
                if (move == null) sound.play(Sound.ROLL)
                if (events.any { it is GameEvent.Entered }) sound.play(Sound.ENTER)
                // A soft step each time the token lands on a square on its way.
                var landed = 0
                progress.animateTo(1f, tween(millis, easing = LinearEasing)) {
                    if (move != null && move.path.first() != Position.YARD) {
                        val now = (value * (move.path.size - 1) + 0.001f).toInt()
                        if (now > landed) {
                            landed = now
                            sound.play(Sound.HOP)
                        }
                    }
                }
                controller.settled = shown.id
                settled = true
                when {
                    events.any { it is GameEvent.Won } -> sound.play(Sound.WIN)
                    events.any { it is GameEvent.Capture } -> sound.play(Sound.HISS)
                    events.any { it is GameEvent.Home } -> sound.play(Sound.HOME)
                    events.any { it is GameEvent.Safe } -> sound.play(Sound.SAFE)
                }
                events.filterIsInstance<GameEvent.Home>().firstOrNull()?.takeIf { step.outcome != Outcome.OVER }?.let { home ->
                    burst = home.color
                    scope.launch {
                        burstProgress.snapTo(0f)
                        burstProgress.animateTo(1f, tween(BURST_MILLIS, easing = LinearEasing))
                    }
                }
                if (step.move == null && step.outcome != Outcome.CHOOSE) delay(READ_MILLIS)
            }
            val computer = state.player(state.turn).kind == PlayerKind.COMPUTER
            val only = if (state.rules.autoMove) Ludo.distinctMoves(state).singleOrNull() else null
            when {
                state.phase == Phase.ROLL && computer -> {
                    delay(THINK_MILLIS)
                    controller.roll()
                }
                state.phase == Phase.MOVE && (computer || only != null) -> {
                    delay(if (computer) THINK_MILLIS else ONLY_MOVE_MILLIS)
                    controller.move(only ?: Computer.choose(state))
                }
            }
        }
    }

    val human = settled && state.player(state.turn).kind == PlayerKind.HUMAN
    val choices = if (human && state.phase == Phase.MOVE) Ludo.distinctMoves(state) else emptyList()
    // While a move is shown, the board is the one before it, so a captured token waits for the capture.
    val board = if (!settled && shown != null) shown.before else state
    // The die stays with the one who rolled until the roll has been seen.
    val roller = if (!settled && step != null) step.player else state.turn.takeIf { state.phase != Phase.OVER }

    val names = controller.names(state)
    val called = @Composable { color: LudoColor -> playerName(color, names) }
    val spoken = @Composable { color: LudoColor -> spokenName(color, names) }
    val scroll = rememberScrollState()
    // A pixel or two over from rounding is nothing to scroll (LD-003).
    val slack = with(LocalDensity.current) { 4.dp.roundToPx() }
    val scrolls by remember(slack) { derivedStateOf { scroll.maxValue in slack until Int.MAX_VALUE } }
    val pad = @Composable { color: LudoColor, large: Boolean, modifier: Modifier ->
        if (color in state.rules.mode.colors) {
            PlayerPad(
                state = board,
                color = color,
                name = called(color),
                spoken = spoken(color),
                active = color == roller,
                die = if (settled) state.die.takeIf { state.phase == Phase.MOVE } else step?.die,
                rolling = if (!settled && step?.move == null) progress::value else null,
                onRoll = if (human && state.phase == Phase.ROLL && color == state.turn) controller::roll else null,
                large = large,
                scrolls = scrolls,
                modifier = modifier,
            )
        } else {
            Spacer(modifier)
        }
    }
    val status = @Composable { modifier: Modifier ->
        Column(modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
            val done = step.takeIf { settled }
            val now = if (settled) state else board
            Text(
                done?.let { eventText(it, called) }.orEmpty(),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, minLines = 1,
                modifier = done?.let { Modifier.spokenAs(eventText(it, spoken)) } ?: Modifier,
            )
            Text(
                promptText(now, called),
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                modifier = Modifier.testTag("prompt").spokenAs(promptText(now, spoken)),
            )
        }
    }
    val tokens = board.player(board.movingColor).tokens
    val inYard = stringResource(R.string.token_yard)
    val onWay = tokens.map { stringResource(R.string.token_track, stepsToHome(it).toString()) }
    val cloth = @Composable { modifier: Modifier ->
        BoardView(
            state = board,
            move = step?.move.takeIf { !settled },
            moveProgress = progress::value,
            choices = choices,
            describe = { if (tokens[it] == Position.YARD) inYard else onWay[it] },
            onChoose = controller::move,
            burst = burst,
            burstProgress = burstProgress::value,
            scrolls = scrolls,
            modifier = modifier.testTag("board"),
        )
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding()) {
            TopBar(modeName(state.rules.mode), onBack) {
                SoundToggle(sound.on, stringResource(R.string.settings_sound), sound::set)
            }
            BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                val (room, height) = maxWidth to maxHeight
                if (room > height) {
                    // Wide: the pads stand beside the board, next to their own yards.
                    val side = minOf(height - 12.dp, room - 336.dp)
                    Row(Modifier.fillMaxSize().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                        val large = side >= LARGE_BOARD
                        val apart = Arrangement.spacedBy(12.dp)
                        Column(
                            Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll).heightIn(min = height - 12.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = apart) {
                                pad(LudoColor.RED, large, Modifier.fillMaxWidth())
                                if (large) status(Modifier.fillMaxWidth())
                            }
                            Column(Modifier.padding(top = 12.dp), verticalArrangement = apart) {
                                if (!large) status(Modifier.fillMaxWidth())
                                pad(LudoColor.BLUE, large, Modifier.fillMaxWidth())
                            }
                        }
                        cloth(Modifier.size(side))
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                            pad(LudoColor.GREEN, large, Modifier.fillMaxWidth())
                            pad(LudoColor.YELLOW, large, Modifier.fillMaxWidth())
                        }
                    }
                } else {
                    val large = minOf(room, height - 336.dp) >= LARGE_BOARD
                    val side = minOf(room, maxOf(height - if (large) 336.dp else 272.dp, 216.dp))
                    Column(
                        Modifier.fillMaxSize().verticalScroll(scroll).heightIn(min = height),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val width = Modifier.width(maxOf(side, minOf(room, 360.dp)))
                        Row(width, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pad(LudoColor.RED, large, Modifier.weight(1f))
                            pad(LudoColor.GREEN, large, Modifier.weight(1f))
                        }
                        cloth(Modifier.size(side))
                        Row(width, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pad(LudoColor.BLUE, large, Modifier.weight(1f))
                            pad(LudoColor.YELLOW, large, Modifier.weight(1f))
                        }
                        status(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
    if (state.phase == Phase.OVER && settled) OverDialog(state, names, onAgain = controller::again, onNew = onBack)
}

/** A player's corner of the table: who sits there, how many tokens are home, and the die on their turn. */
@Composable
private fun PlayerPad(
    state: GameState,
    color: LudoColor,
    name: String,
    spoken: String,
    active: Boolean,
    die: Int?,
    rolling: (() -> Float)?,
    onRoll: (() -> Unit)?,
    large: Boolean,
    scrolls: Boolean,
    modifier: Modifier = Modifier,
) {
    val player = state.player(color)
    val dieSize = if (large) LARGE_DIE else DIE
    val scheme = MaterialTheme.colorScheme
    val colors = LocalBoardColors.current
    val seat = seatName(state.rules.mode, color, player.kind)
    val description = stringResource(
        R.string.pad_describe, spoken, seat,
        player.tokens.count { it == Position.YARD }.toString(), player.homeCount.toString(),
    )
    val dieText = if (onRoll != null) stringResource(R.string.die_roll, spoken) else die?.let { stringResource(R.string.die_shows, it.toString()) }
    Surface(
        modifier = modifier.testTag("pad-${color.name}"),
        shape = MaterialTheme.shapes.medium,
        color = if (active) scheme.surfaceContainerHighest else scheme.surface,
        border = if (active) BorderStroke(2.dp, colors[color].fill) else BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Box(
            Modifier
                // clickable keeps the keyboard and the screen reader; the quick tap is there first for pen and finger.
                .then(if (scrolls) Modifier else Modifier.quickTap(press = true) { onRoll?.invoke(); onRoll != null })
                // The die counts at a finger's first touch too, so the system must not take that touch for Back.
                .then(if (onRoll != null && !scrolls) Modifier.systemGestureExclusion() else Modifier)
                .then(if (onRoll != null) Modifier.clickable(role = Role.Button, onClick = onRoll).testTag("roll") else Modifier)
                .padding(if (large) 12.dp else 8.dp),
        ) {
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description }) {
                // The name has the whole width, also over the die; a wide one gets smaller, not shorter.
                val style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall
                val line = with(LocalDensity.current) { style.lineHeight.toDp() }
                Row(Modifier.heightIn(min = line), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokenBadge(color, Modifier.size(if (large) 28.dp else 20.dp))
                    Text(
                        name,
                        style = style,
                        autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
                        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(Modifier.heightIn(min = dieSize).padding(end = if (active) dieSize + 8.dp else 0.dp), verticalArrangement = Arrangement.Center) {
                    Text(seat, style = if (large) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    // One mark for each token, filled when it is home.
                    Canvas(Modifier.padding(top = 4.dp).size(width = 52.dp, height = 8.dp)) {
                        for (i in 0 until Board.TOKENS) {
                            val at = Offset(size.height / 2 + i * 14.dp.toPx(), size.height / 2)
                            drawDiamond(at, size.height / 2, if (i < player.homeCount) scheme.onSurface else scheme.outline)
                            if (i >= player.homeCount) drawDiamond(at, size.height / 2 - 1.5.dp.toPx(), if (active) scheme.surfaceContainerHighest else scheme.surface)
                        }
                    }
                }
            }
            if (active) {
                val turn = rolling?.invoke() ?: 1f
                // The faces that go by while the die rolls; the last one is the roll.
                val face = if (die == null) 5 else if (turn < 0.85f) (die + (turn * 7).toInt()) % 6 + 1 else die
                val ready = onRoll != null
                Canvas(
                    Modifier.align(Alignment.BottomEnd).size(dieSize).rotate(if (rolling == null) 0f else turn * 360f)
                        .semantics { dieText?.let { contentDescription = it } },
                ) {
                    drawDie(
                        pips = face,
                        face = if (ready) scheme.primary else colors.thread,
                        ink = if (ready) scheme.onPrimary else LightInk,
                        rim = if (ready) scheme.primary else colors.mark,
                    )
                }
            }
        }
    }
}

private val DIE = 44.dp

/** On a tablet the board leaves room for a die that is easy to hit from across the table. */
private val LARGE_DIE = 72.dp
private val LARGE_BOARD = 560.dp

/** A thrown die is ivory with dark dots in both themes. */
private val LightInk = Color(0xFF1F1B16)

/**
 * The result, over a celebration: confetti in the winners' colours, a trophy and, when the one person at the
 * table won, "You won!". One animation of [CELEBRATION_MILLIS] that only the drawing reads.
 */
@Composable
private fun OverDialog(state: GameState, names: Map<LudoColor, String>, onAgain: () -> Unit, onNew: () -> Unit) {
    val winners = state.winners
    val colors = LocalBoardColors.current
    val scheme = MaterialTheme.colorScheme
    val people = state.players.filter { it.kind == PlayerKind.HUMAN }
    val you = people.size == 1 && people.first().color in winners
    val party = remember { Animatable(0f) }
    LaunchedEffect(Unit) { party.animateTo(1f, tween(CELEBRATION_MILLIS, easing = LinearEasing)) }
    Dialog(onDismissRequest = onNew, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // A tap beside the card closes it, as before.
        Box(
            Modifier.fillMaxSize().safeDrawingPadding().pointerInput(Unit) { detectTapGestures { onNew() } },
            contentAlignment = Alignment.Center,
        ) {
            Confetti(winners.map { colors[it].fill }, party::value, from = Offset(0.5f, 0.3f), modifier = Modifier.fillMaxSize())
            Surface(
                modifier = Modifier.padding(16.dp).widthIn(min = 280.dp, max = 560.dp).pointerInput(Unit) { detectTapGestures { } },
                shape = MaterialTheme.shapes.extraLarge,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(2.dp, Gold),
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Trophy(colors[winners.first()].fill, party::value, Modifier.size(72.dp).align(Alignment.CenterHorizontally))
                    if (you) {
                        Text(
                            stringResource(R.string.over_you),
                            style = MaterialTheme.typography.headlineSmall, color = scheme.primary,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    val won = @Composable { who: List<String> ->
                        if (who.size == 2) stringResource(R.string.over_team, who[0], who[1]) else stringResource(R.string.over_winner, who.first())
                    }
                    Text(
                        won(winners.map { playerName(it, names) }),
                        style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().spokenAs(won(winners.map { spokenName(it, names) })).semantics { heading() },
                    )
                    val rows = if (winners.size == 2) winners else state.places
                    rows.forEachIndexed { index, color ->
                        val first = color in winners
                        Row(
                            Modifier.fillMaxWidth().then(
                                if (first) Modifier.background(colors[color].fill.copy(alpha = 0.16f), MaterialTheme.shapes.small) else Modifier,
                            ).padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Spacer(Modifier.width(0.dp))
                            TokenBadge(color, Modifier.size(28.dp))
                            val place = @Composable { name: String ->
                                if (winners.size == 2) name else stringResource(R.string.over_place, (index + 1).toString(), name)
                            }
                            Text(
                                place(playerName(color, names)),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.spokenAs(place(spokenName(color, names))),
                            )
                        }
                    }
                    // Side by side when they fit, else one under the other (large text on a small phone).
                    FlowRow(
                        Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(onClick = onNew) { Text(stringResource(R.string.over_setup)) }
                        Button(onClick = onAgain, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.over_again)) }
                    }
                }
            }
        }
    }
}
