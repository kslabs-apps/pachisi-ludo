package com.ks.ludo.ui

import android.app.Activity
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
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
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// The pace the eye follows easily (owner, 2026-12-25; the measures are in specs/screens.md, "Pace").
private const val ROLL_MILLIS = 450
private const val STEP_MILLIS = 210
private const val ENTER_MILLIS = 340
private const val READ_MILLIS = 700
private const val THINK_MILLIS = 550
private const val ONLY_MOVE_MILLIS = 400
private const val BURST_MILLIS = 1100
private const val CELEBRATION_MILLIS = PartyMotion.MILLIS
private const val RESULT_HOLD_MILLIS = 1000L

/** The clock and the battery of the phone in white over a dark table; as the app's theme has it when the game closes. */
@Composable
internal fun SystemBarIcons(overDark: Boolean, navigationOverDark: Boolean = overDark) {
    val view = LocalView.current
    DisposableEffect(view, overDark, navigationOverDark) {
        val bars = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        val status = bars?.isAppearanceLightStatusBars
        val navigation = bars?.isAppearanceLightNavigationBars
        bars?.isAppearanceLightStatusBars = !overDark
        bars?.isAppearanceLightNavigationBars = !navigationOverDark
        onDispose {
            if (status != null) bars.isAppearanceLightStatusBars = status
            if (navigation != null) bars.isAppearanceLightNavigationBars = navigation
        }
    }
}

/** With the system's animations off Compose jumps to the end; a move and a capture still fade over, briefly. */
private object FadeEvenWithoutMotion : MotionDurationScale {
    override val scaleFactor: Float get() = 1f
}

@Composable
fun GameScreen(
    controller: GameController,
    state: GameState,
    sound: SoundPlayer,
    boardTheme: BoardThemePreference,
    speed: GameSpeedPreference,
    onOpenBoardChooser: () -> Unit,
    onBack: () -> Unit,
    /** Something lies over the game, as the board chooser does: nobody rolls or moves by themselves until it is gone. */
    paused: Boolean = false,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isTv = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) }
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }

    val shown = controller.shown
    val step = shown?.step
    var settled by remember(shown?.id) { mutableStateOf(shown == null || shown.id <= controller.settled) }
    val progress = remember(shown?.id) { Animatable(if (settled) 1f else 0f) }
    val captureProgress = remember(shown?.id) { Animatable(if (settled) 1f else 0f) }
    val impactProgress = remember(shown?.id) { Animatable(1f) }
    var skipRequested by remember(shown?.id) { mutableStateOf(false) }
    // The animation on the board now; a tap ends only this job, never the turn that waits for it (LD-005).
    val playing = remember { arrayOfNulls<Job>(1) }

    val waits by rememberUpdatedState(paused)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var burst by remember { mutableStateOf<LudoColor?>(null) }
    val burstProgress = remember { Animatable(1f) }

    // Turn light elapsed clock: runs ONLY up to 6 s after a turn/step, then stops completely (0% idle CPU).
    var turnElapsedMs by remember(state.turn, shown?.id) { mutableLongStateOf(0L) }
    val lightHandoff = remember { Animatable(1f) }
    val lit = if (!settled && step != null) step.player else state.turn
    LaunchedEffect(lit) {
        lightHandoff.snapTo(if (reduceMotion) 1f else 0f)
        lightHandoff.animateTo(1f, tween(LifelikeMotion.TURN_HANDOFF_MILLIS.toInt(), easing = LinearEasing))
    }
    val light = { LifelikeMotion.turnLightIntensity(turnElapsedMs, reduceMotion) * lightHandoff.value }
    var prevTurnColor by remember { mutableStateOf<LudoColor?>(null) }
    LaunchedEffect(state.turn, shown?.id, reduceMotion, state.phase) {
        if (reduceMotion || state.phase == Phase.OVER) {
            turnElapsedMs = LifelikeMotion.TURN_REST_MILLIS
            return@LaunchedEffect
        }
        val startedAt = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val elapsed = (now - startedAt) / 1_000_000L
            if (elapsed >= LifelikeMotion.TURN_REST_MILLIS) {
                turnElapsedMs = LifelikeMotion.TURN_REST_MILLIS
                break
            }
            turnElapsedMs = elapsed
        }
    }

    // Plays optional gentle turn chime when control passes to a human seat.
    LaunchedEffect(state.turn, state.phase, settled) {
        if (!settled) return@LaunchedEffect
        if (state.phase == Phase.ROLL && state.player(state.turn).kind == PlayerKind.HUMAN && prevTurnColor != null && prevTurnColor != state.turn) {
            sound.playYourTurn()
        }
        prevTurnColor = state.turn
    }

    // Shows roll/move + simultaneous capture run-back, supporting instant tap-to-skip.
    LaunchedEffect(shown?.id, state) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!settled && step != null) {
                val move = step.move
                val pace = speed.current
                val millis = if (reduceMotion) {
                    LifelikeMotion.CAPTURE_REDUCE_MOTION_MILLIS.toInt()
                } else {
                    when {
                        move == null -> pace.of(ROLL_MILLIS)
                        move.path.first() == Position.YARD -> pace.of(ENTER_MILLIS)
                        else -> (move.path.size - 1) * pace.of(STEP_MILLIS)
                    }
                }
                val events = GameEvents.of(shown.before, step)
                if (move == null) {
                    sound.play(Sound.ROLL, pace.soundRate)
                    if (!reduceMotion && sound.vibrationOn && state.player(step.player).kind == PlayerKind.HUMAN) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                if (events.any { it is GameEvent.Entered }) sound.play(Sound.ENTER)

                if (!skipRequested) launch(if (reduceMotion) FadeEvenWithoutMotion else EmptyCoroutineContext) {
                    var landed = 0
                    progress.animateTo(1f, tween(millis, easing = LinearEasing)) {
                        if (!reduceMotion && move != null && move.path.first() != Position.YARD) {
                            val now = (value * (move.path.size - 1) + 0.001f).toInt()
                            if (now > landed) {
                                sound.playHop(landed, move.color.ordinal)
                                landed = now
                            }
                        }
                    }

                    // Capture moment: impact ring + knock sound/vibration + simultaneous run home (<= 0.9 s).
                    if (move != null && move.captured.isNotEmpty()) {
                        sound.playCapture(pace.soundRate)
                        if (sound.vibrationOn) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (!reduceMotion) {
                            launch {
                                impactProgress.snapTo(0f)
                                impactProgress.animateTo(1f, tween(pace.of(220), easing = LinearEasing))
                            }
                            delay(pace.of(LifelikeMotion.CAPTURE_IMPACT_MILLIS.toInt()).toLong())
                        }
                        val runMs = LifelikeMotion.captureReturnDurationMs(move.captured, reduceMotion).toInt().let { if (reduceMotion) it else pace.of(it) }
                        captureProgress.animateTo(1f, tween(runMs, easing = LinearEasing))
                    }
                }.also { playing[0] = it }.join()
                progress.snapTo(1f)
                captureProgress.snapTo(1f)
                impactProgress.snapTo(1f)

                controller.settled = shown.id
                settled = true
                when {
                    events.any { it is GameEvent.Won } -> sound.playWin()
                    events.any { it is GameEvent.Home } -> sound.playHome()
                    events.any { it is GameEvent.Safe } -> sound.play(Sound.SAFE)
                }
                events.filterIsInstance<GameEvent.Home>().firstOrNull()?.takeIf { step.outcome != Outcome.OVER }?.let { home ->
                    burst = home.color
                    scope.launch {
                        burstProgress.snapTo(0f)
                        burstProgress.animateTo(1f, tween(BURST_MILLIS, easing = LinearEasing))
                    }
                }
                if (!skipRequested && step.move == null && step.outcome != Outcome.CHOOSE) delay(pace.of(READ_MILLIS).toLong())
            }
            snapshotFlow { waits }.first { !it }
            val computer = state.player(state.turn).kind == PlayerKind.COMPUTER
            val only = if (state.rules.autoMove) Ludo.distinctMoves(state).singleOrNull() else null
            when {
                state.phase == Phase.ROLL && computer -> {
                    delay(speed.current.of(THINK_MILLIS).toLong())
                    snapshotFlow { waits }.first { !it }
                    controller.roll(state)
                }
                state.phase == Phase.MOVE && (computer || only != null) -> {
                    delay(speed.current.of(if (computer) THINK_MILLIS else ONLY_MOVE_MILLIS).toLong())
                    snapshotFlow { waits }.first { !it }
                    controller.move(only ?: Computer.choose(state))
                }
            }
        }
    }

    val skipAnimation = {
        if (!settled) {
            skipRequested = true
            playing[0]?.cancel()
        }
    }

    val human = settled && state.player(state.turn).kind == PlayerKind.HUMAN
    val choices = if (human && state.phase == Phase.MOVE) Ludo.distinctMoves(state) else emptyList()
    val board = if (!settled && shown != null) shown.before else state
    val roller = if (!settled && step != null) step.player else state.turn.takeIf { state.phase != Phase.OVER }
    val humanCount = state.players.count { it.kind == PlayerKind.HUMAN }

    // With a remote or a keyboard the focus follows the game: the die, then the first token to choose, else the board.
    val inputMode = LocalInputModeManager.current
    val dieFocus = remember { FocusRequester() }
    val tokenFocus = remember { FocusRequester() }
    val boardFocus = remember { FocusRequester() }
    // Not `isTv`: after a tap or a mouse click a television cannot take the focus either, until the next key.
    val byKeys = inputMode.inputMode == InputMode.Keyboard
    // A video or a notification floating over the game takes the focus away; it is asked for again when that has gone (LD-007).
    val inFront = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(byKeys, inFront, settled, state.turn, state.phase, choices, paused) {
        if (!byKeys || !inFront || paused) return@LaunchedEffect
        withFrameNanos { }
        runCatching {
            when {
                human && state.phase == Phase.ROLL -> dieFocus.requestFocus()
                choices.isNotEmpty() -> tokenFocus.requestFocus()
                else -> boardFocus.requestFocus()
            }
        }
    }

    val names = controller.names(state)
    val called = @Composable { color: LudoColor -> playerName(color, names) }
    val spoken = @Composable { color: LudoColor -> spokenName(color, names) }
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val slack = with(density) { 4.dp.roundToPx() }
    val scrolls by remember(slack) { derivedStateOf { scroll.maxValue in slack until Int.MAX_VALUE } }
    val resolvedBg = boardTheme.resolvedBackground

    val status = @Composable { modifier: Modifier ->
        Surface(
            modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val done = step.takeIf { settled }
                val now = if (settled) state else board
                Text(
                    done?.let { eventText(it, called) }.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    minLines = 1,
                    modifier = done?.let { Modifier.spokenAs(eventText(it, spoken)) } ?: Modifier,
                )
                Text(
                    promptText(now, called),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("prompt").spokenAs(promptText(now, spoken)),
                )
            }
        }
    }

    val tokens = board.player(board.movingColor).tokens
    val inYard = stringResource(R.string.token_yard)
    val onWay = tokens.map { stringResource(R.string.token_track, stepsToHome(it).toString()) }

    Box(Modifier.fillMaxSize()) {
        // Layer (a): seamless repeating theme background filling any screen ratio without stretching.
        ThemeBackground(resolvedBg, Modifier.fillMaxSize())
        SystemBarIcons(overDark = resolvedBg.base.luminance() < 0.4f)

        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Clean subtle top bar scrim so controls remain crisp over every background.
            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f), contentColor = MaterialTheme.colorScheme.onSurface) {
                TopBar(modeName(state.rules.mode), onBack) {
                    val boardLabel = stringResource(R.string.board_choose)
                    IconButton(onClick = onOpenBoardChooser, modifier = Modifier.testTag("open-themes").semantics { contentDescription = boardLabel }) {
                        BoardSwatchDot(boardTheme.current, Modifier.size(24.dp))
                    }
                    SpeedButton(speed, stringResource(R.string.settings_speed))
                    SoundToggle(sound.on, stringResource(R.string.settings_sound), sound::set)
                }
            }

            BoxWithConstraints(Modifier.fillMaxSize()) {
                val metrics = computeResponsiveMetrics(maxWidth.value, maxHeight.value, density.fontScale)
                val sideDp = metrics.boardSideDp.dp
                val marginDp = metrics.marginDp.dp
                val dieSize = metrics.dieSizeDp.dp
                val badgeSize = metrics.badgeSizeDp.dp
                val arrowSize = metrics.arrowSizeDp.dp
                val padPadding = metrics.padPaddingDp.dp

                val boardView = @Composable { modifier: Modifier ->
                    BoardView(
                        state = board,
                        move = step?.move.takeIf { !settled },
                        moveProgress = progress::value,
                        captureProgress = captureProgress::value,
                        impactProgress = impactProgress::value,
                        activeTurn = roller,
                        turnLight = light,
                        ringSpin = { (turnElapsedMs % 3000L) / 3000f },
                        reduceMotion = reduceMotion,
                        onSkipAnimation = skipAnimation,
                        isAnimating = !settled,
                        choices = choices,
                        describe = { if (tokens[it] == Position.YARD) inYard else onWay[it] },
                        onChoose = controller::move,
                        burst = burst,
                        burstProgress = burstProgress::value,
                        scrolls = scrolls,
                        firstChoice = tokenFocus,
                        modifier = modifier
                            .testTag("board")
                            .then(
                                if (!byKeys) Modifier
                                else Modifier.focusRequester(boardFocus).onKeyEvent { event ->
                                    val enter = event.key == Key.Enter || event.key == Key.DirectionCenter || event.key == Key.Spacebar
                                    if (enter && !settled && event.type == KeyEventType.KeyDown) skipAnimation()
                                    enter && !settled
                                }.focusable(),
                            ),
                    )
                }

                val pad = @Composable { color: LudoColor, modifier: Modifier ->
                    if (color in state.rules.mode.colors) {
                        val isLeftSide = color == LudoColor.RED || color == LudoColor.BLUE
                        val isTopSeat = color == LudoColor.RED || color == LudoColor.GREEN
                        PlayerPad(
                            state = board,
                            color = color,
                            name = called(color),
                            spoken = spoken(color),
                            active = color == roller,
                            turnLight = light,
                            die = if (settled) state.die.takeIf { state.phase == Phase.MOVE } else step?.die,
                            rolling = if (!settled && step?.move == null && !reduceMotion) progress::value else null,
                            onRoll = if (human && state.phase == Phase.ROLL && color == state.turn) ({ controller.roll(state) }) else null,
                            dieSize = dieSize,
                            badgeSize = badgeSize,
                            arrowSize = arrowSize,
                            padPadding = padPadding,
                            arrowPointsRight = isLeftSide,
                            turned = isTopSeat && LifelikeMotion.shouldTurnTopCard(state.rules.mode, state.player(color).kind, humanCount, metrics.isWide, isTv),
                            scrolls = scrolls,
                            sideDie = metrics.sideDie,
                            modifier = modifier.then(if (human && state.phase == Phase.ROLL && color == state.turn) Modifier.focusRequester(dieFocus) else Modifier),
                        )
                    } else {
                        Spacer(modifier)
                    }
                }

                if (metrics.isWide) {
                    Row(
                        Modifier.fillMaxSize().padding(horizontal = marginDp, vertical = marginDp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                pad(LudoColor.RED, Modifier.fillMaxWidth())
                                if (sideDp >= 520.dp) status(Modifier.fillMaxWidth())
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (sideDp < 520.dp) status(Modifier.fillMaxWidth())
                                pad(LudoColor.BLUE, Modifier.fillMaxWidth())
                            }
                        }
                        boardView(Modifier.size(sideDp))
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            pad(LudoColor.GREEN, Modifier.fillMaxWidth())
                            pad(LudoColor.YELLOW, Modifier.fillMaxWidth())
                        }
                    }
                } else {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = marginDp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val rowWidth = Modifier.fillMaxWidth()
                        Row(rowWidth, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pad(LudoColor.RED, Modifier.weight(1f))
                            pad(LudoColor.GREEN, Modifier.weight(1f))
                        }
                        boardView(Modifier.size(sideDp))
                        Row(rowWidth, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pad(LudoColor.BLUE, Modifier.weight(1f))
                            pad(LudoColor.YELLOW, Modifier.weight(1f))
                        }
                        status(Modifier.fillMaxWidth().padding(bottom = 4.dp))
                    }
                }
            }
        }
    }
    if (state.phase == Phase.OVER && settled) OverDialog(state, names, onAgain = controller::again, onNew = onBack)
}

/** A player's corner dock: colour badge, name, tokens home, active turn light, corner die, and pointer arrow. */
@Composable
private fun PlayerPad(
    state: GameState,
    color: LudoColor,
    name: String,
    spoken: String,
    active: Boolean,
    turnLight: () -> Float,
    die: Int?,
    rolling: (() -> Float)?,
    onRoll: (() -> Unit)?,
    dieSize: Dp,
    badgeSize: Dp,
    arrowSize: Dp,
    padPadding: Dp,
    arrowPointsRight: Boolean,
    turned: Boolean,
    scrolls: Boolean,
    sideDie: Boolean,
    modifier: Modifier = Modifier,
) {
    val player = state.player(color)
    val scheme = MaterialTheme.colorScheme
    val boardTheme = LocalBoardTheme.current
    val playerColor = boardTheme.colors[color].fill
    val seat = seatName(state.rules.mode, color, player.kind)
    val description = stringResource(
        R.string.pad_describe, spoken, seat,
        player.tokens.count { it == Position.YARD }.toString(), player.homeCount.toString(),
    )
    val dieText = if (onRoll != null) stringResource(R.string.die_roll, spoken) else die?.let { stringResource(R.string.die_shows, it.toString()) }

    Surface(
        modifier = modifier.testTag("pad-${color.name}"),
        shape = MaterialTheme.shapes.medium,
        color = if (active) {
            scheme.surfaceContainerHighest.copy(alpha = 0.96f)
        } else {
            scheme.surface.copy(alpha = 0.90f)
        },
        contentColor = scheme.onSurface,
        border = if (active) {
            BorderStroke(2.5.dp, playerColor)
        } else {
            BorderStroke(1.dp, scheme.outlineVariant)
        },
    ) {
        Box(
            Modifier
                .then(if (scrolls) Modifier else Modifier.quickTap(press = true) { onRoll?.invoke(); onRoll != null })
                .then(if (onRoll != null && !scrolls) Modifier.systemGestureExclusion() else Modifier)
                .then(if (onRoll != null) Modifier.clickable(role = Role.Button, onClick = onRoll).testTag("roll") else Modifier)
                // Soft turn light over the whole card, as on the home (read only while drawing).
                .then(if (active) Modifier.drawBehind { drawRect(playerColor.copy(alpha = 0.16f * turnLight())) } else Modifier)
                .padding(padPadding),
        ) {
            val room = if (active) dieSize + arrowSize * 0.65f + 6.dp else 0.dp
            Column(
                Modifier.fillMaxWidth()
                    .then(if (sideDie) Modifier.heightIn(min = dieSize).padding(end = room) else Modifier)
                    .semantics(mergeDescendants = true) { contentDescription = description }
                    .then(if (turned) Modifier.testTag("turned-${color.name}") else Modifier),
                verticalArrangement = Arrangement.Center,
            ) {
                val style = if (dieSize >= 64.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall
                val line = with(LocalDensity.current) { style.lineHeight.toDp() }
                // Someone who sits opposite reads the whole card, so all of it turns: each part, and the order of the two.
                val turn = if (turned) Modifier.fillMaxWidth().rotate(180f) else Modifier
                val nameLine = @Composable {
                    Row(
                        Modifier
                            .heightIn(min = line)
                            .then(turn),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TokenBadge(color, Modifier.size(badgeSize))
                        Text(
                            name,
                            style = style,
                            autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                val seatAndHome = @Composable {
                    Column(
                        Modifier
                            .then(if (sideDie) Modifier else Modifier.heightIn(min = dieSize).padding(end = room))
                            .then(turn),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val largeText = LocalDensity.current.fontScale >= 1.3f
                        val small = if (dieSize >= 64.dp) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall
                        Text(
                            seat,
                            style = small,
                            autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = small.fontSize, stepSize = 0.5.sp),
                            // Large text may take a second line.
                            maxLines = if (largeText) 2 else 1,
                            softWrap = largeText,
                            overflow = TextOverflow.Ellipsis,
                            color = scheme.onSurfaceVariant,
                        )
                        Canvas(Modifier.padding(top = 4.dp).size(width = 52.dp, height = 8.dp)) {
                            for (i in 0 until Board.TOKENS) {
                                val at = Offset(size.height / 2 + i * 14.dp.toPx(), size.height / 2)
                                drawDiamond(at, size.height / 2, if (i < player.homeCount) scheme.onSurface else scheme.outline)
                                if (i >= player.homeCount) drawDiamond(at, size.height / 2 - 1.5.dp.toPx(), scheme.surface)
                            }
                        }
                    }
                }
                if (turned) seatAndHome() else nameLine()
                if (turned) nameLine() else seatAndHome()
            }

            if (active) {
                val ready = onRoll != null
                Row(
                    Modifier.align(if (turned && !sideDie) Alignment.TopEnd else Alignment.BottomEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (arrowPointsRight) {
                        Canvas(Modifier.size(width = arrowSize * 0.65f, height = arrowSize)) {
                            drawTurnArrow(Gold, pointLeft = false)
                        }
                    }
                    Canvas(
                        Modifier
                            .size(dieSize)
                            .semantics { dieText?.let { contentDescription = it } },
                    ) {
                        drawLifelikeDie(
                            pips = die ?: 5,
                            theme = boardTheme,
                            ready = ready,
                            accent = scheme.primary,
                            onAccent = scheme.onPrimary,
                            tumble = rolling?.invoke() ?: 1f,
                        )
                    }
                    if (!arrowPointsRight) {
                        Canvas(Modifier.size(width = arrowSize * 0.65f, height = arrowSize)) {
                            drawTurnArrow(Gold, pointLeft = true)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The win celebration dialog: the cup, the winner's name, the places, confetti and fireworks around them, and
 * tap-to-skip / play again. After [CELEBRATION_MILLIS] it all stands still.
 */
@Composable
private fun OverDialog(state: GameState, names: Map<LudoColor, String>, onAgain: () -> Unit, onNew: () -> Unit) {
    val winners = state.winners
    val colors = LocalBoardColors.current
    val scheme = MaterialTheme.colorScheme
    val people = state.players.filter { it.kind == PlayerKind.HUMAN }
    val you = people.size == 1 && people.first().color in winners
    val context = LocalContext.current
    val party = remember { Animatable(if (animationsOff(context)) 1f else 0f) }
    LaunchedEffect(Unit) { party.animateTo(1f, tween(CELEBRATION_MILLIS, easing = LinearEasing)) }
    Dialog(onDismissRequest = onNew, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // A second tap meant for the winning move must not throw the result away.
        val openedAt = remember { SystemClock.uptimeMillis() }
        BoxWithConstraints(
            Modifier.fillMaxSize().safeDrawingPadding().pointerInput(Unit) {
                detectTapGestures { if (SystemClock.uptimeMillis() - openedAt > RESULT_HOLD_MILLIS) onNew() }
            },
            contentAlignment = Alignment.Center,
        ) {
            val beside = maxWidth > maxHeight && maxHeight < 480.dp
            val tight = maxHeight < 700.dp
            val outer = if (beside) 8.dp else 16.dp
            val inner = if (tight) 16.dp else 24.dp
            val gap = if (tight) 4.dp else 8.dp
            val room = maxHeight - (outer + inner) * 2
            val wide = maxWidth >= 600.dp
            val dyes = winners.map { colors[it].fill }
            Confetti(dyes, party::value, near = false, modifier = Modifier.fillMaxSize())
            Surface(
                modifier = Modifier.padding(outer).widthIn(min = 280.dp, max = if (beside) 680.dp else 560.dp).pointerInput(Unit) { detectTapGestures { } },
                shape = MaterialTheme.shapes.extraLarge,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(2.dp, Gold),
            ) {
                Box(Modifier.verticalScroll(rememberScrollState()).padding(inner)) {
                    CupWithWords(
                        room = room, beside = beside,
                        cup = { Trophy(dyes.first(), party::value) },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                            if (you) {
                                Text(
                                    stringResource(R.string.over_you),
                                    style = MaterialTheme.typography.titleLarge, color = scheme.primary,
                                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            val won = @Composable { who: List<String> ->
                                if (who.size == 2) stringResource(R.string.over_team, who[0], who[1]) else stringResource(R.string.over_winner, who.first())
                            }
                            // Line heights leave room for Devanagari signs, as in the theme.
                            val big = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold).let {
                                when {
                                    tight -> it
                                    !wide -> it.copy(fontSize = 28.sp, lineHeight = 40.sp)
                                    else -> it.copy(fontSize = 36.sp, lineHeight = 51.sp)
                                }
                            }
                            Text(
                                won(winners.map { playerName(it, names) }),
                                style = big, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().spokenAs(won(winners.map { spokenName(it, names) })).semantics { heading() },
                            )
                            val rows = if (winners.size == 2) winners else state.places
                            // Two places in a line where height is short.
                            rows.withIndex().chunked(if (beside) 2 else 1).forEach { line ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for ((index, color) in line) {
                                        val first = color in winners
                                        Row(
                                            Modifier.weight(1f).then(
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
                                    if (line.size == 1 && beside) Spacer(Modifier.weight(1f))
                                }
                            }
                            FlowRow(
                                Modifier.fillMaxWidth().padding(top = if (tight) 4.dp else 16.dp),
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
            Confetti(dyes, party::value, near = true, modifier = Modifier.fillMaxSize())
        }
    }
}
