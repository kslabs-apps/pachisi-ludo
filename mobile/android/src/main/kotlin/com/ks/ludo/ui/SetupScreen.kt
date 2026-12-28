package com.ks.ludo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ks.ludo.GameController
import com.ks.ludo.NameRule
import com.ks.ludo.R
import com.ks.ludo.Setup
import com.ks.ludo.engine.GameState
import com.ks.ludo.engine.Ludo
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Mode
import com.ks.ludo.engine.PlayerKind
import com.ks.ludo.engine.Rules
import com.ks.ludo.engine.SavedGame

/** Keeps the choices over a rotation, in the form they are saved in; the fields keep the names. */
private val SetupSaver = Saver<Setup, List<String>>(
    save = { setup -> listOf(SavedGame.write(Ludo.newGame(setup.rules))) + setup.computers.map { it.name } },
    restore = { saved -> SavedGame.read(saved[0])?.let { Setup(it.rules, saved.drop(1).map(LudoColor::valueOf).toSet()) } },
)

/** With this shape the board stands on the left and the choices on the right; else the board above them. */
private val WIDE = 560.dp

/** Less than this and the board is no picture any more; the choices get its room. */
private val SMALLEST_PICTURE = 72.dp

/** The seats as the yards lie on the board: Red and Green above, Blue and Yellow below. */
private val Mode.seats: List<LudoColor>
    get() = if (colors.size == 4) listOf(LudoColor.RED, LudoColor.GREEN, LudoColor.BLUE, LudoColor.YELLOW) else colors

/** The first screen: go on with the last game, or agree on a new one. */
@Composable
fun SetupScreen(
    game: GameController,
    boardTheme: BoardThemePreference,
    onOpenBoardChooser: () -> Unit,
    onPlay: () -> Unit,
    onSettings: () -> Unit,
) {
    var setup by rememberSaveable(stateSaver = SetupSaver) { mutableStateOf(game.setup) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val rules = setup.rules
    val change = { new: Rules -> setup = setup.copy(rules = new) }
    val names = LudoColor.entries.associateWith { rememberTextFieldState(game.setup.names[it].orEmpty()) }
    val chosen = {
        setup.copy(names = names.mapValues { (_, field) -> NameRule().clean(field.text.toString()) }.filterValues { it.isNotEmpty() })
    }
    // While someone types, the keyboard needs the room that the start button has.
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    val typing by remember(keyboard, density) { derivedStateOf { keyboard.getBottom(density) > 0 } }
    var editNames by rememberSaveable { mutableStateOf(false) }
    var namesSaved by rememberSaveable { mutableStateOf(false) }
    val saveNames = {
        game.saveNames(chosen().names)
        editNames = false
        namesSaved = true
    }
    val start = {
        game.start(chosen())
        onPlay()
    }

    // Nothing typed is ever dropped, saved with the button or not (LD-012).
    val resume = {
        game.saveNames(chosen().names)
        onPlay()
    }
    val toSettings = {
        game.saveNames(chosen().names)
        game.setup = chosen()
        onSettings()
    }

    val people = rules.mode.seats - setup.computers
    val editing = editNames && people.isNotEmpty()
    var showRules by rememberSaveable { mutableStateOf(false) }
    val largeText = density.fontScale >= 1.3f
    val window = LocalWindowInfo.current
    val roomToType by remember(keyboard, density, window) {
        derivedStateOf { with(density) { (window.containerSize.height - keyboard.getBottom(density)).toDp() } >= ROOM_TO_SAVE }
    }
    val table = boardTheme.resolvedBackground
    val onTable = if (table.base.luminance() < 0.4f) Color.White else TABLE_INK

    val header = @Composable {
        CompositionLocalProvider(LocalContentColor provides onTable) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
                IconButton(onClick = toSettings, modifier = Modifier.testTag("settings")) { Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.common_settings)) }
            }
        }
    }
    val who = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.setup_mode), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
            if (people.isNotEmpty()) {
                val open = { on: Boolean ->
                    if (on) {
                        editNames = true
                        namesSaved = false
                    } else saveNames()
                }
                TextButton(onClick = { open(!editNames) }, modifier = Modifier.testTag("names").semantics { expandedState(editNames, open) }) {
                    Text(stringResource(R.string.setup_names_edit))
                }
            } else {
                Spacer(Modifier.height(48.dp))
            }
        }
        Grid(Mode.entries, 4, Modifier.selectableGroup()) { mode, modifier ->
            val full = modeName(mode)
            Choice(shortModeName(mode), rules.mode == mode, { change(rules.copy(mode = mode)) }, modifier.testTag("mode-${mode.name}").semantics { contentDescription = full }, oneLine = true)
        }
        Grid(rules.mode.seats, 2) { color, modifier ->
            val name = NameRule().clean(names.getValue(color).text.toString())
            Seat(rules.mode, color, name, color in setup.computers, modifier.testTag("seat-${color.name}")) { computer ->
                setup = setup.copy(computers = if (computer) setup.computers + color else setup.computers - color)
            }
        }
        // The fields are made only when someone asks for them.
        if (editing) {
            Hint(stringResource(R.string.setup_names_hint))
            val firstField = remember { BringIntoViewRequester() }
            // On a low screen the fields would open out of sight.
            LaunchedEffect(Unit) {
                withFrameNanos { }
                firstField.bringIntoView()
            }
            for (color in people) key(color) {
                Box(if (color == people.first()) Modifier.bringIntoViewRequester(firstField) else Modifier) {
                    NameField(color, names.getValue(color), last = color == people.last(), onDone = saveNames)
                }
            }
        } else if (namesSaved) {
            Text(
                stringResource(R.string.setup_names_saved),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("names-saved").semantics { liveRegion = LiveRegionMode.Polite },
            )
        } else {
            Text(stringResource(R.string.setup_seats_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val how = @Composable {
        Expander(stringResource(R.string.setup_rules), outName(rules.tokensOut), showRules, { showRules = it }, Modifier.testTag("rules"))
        if (showRules) {
            Text(stringResource(R.string.setup_out), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
            Grid(Rules.startChoices, 2, Modifier.selectableGroup()) { out, modifier ->
                Choice(outName(out), rules.tokensOut == out, { change(rules.copy(tokensOut = out)) }, modifier.testTag("out-$out"))
            }
            Surface(shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column {
                    Rule(R.string.rule_three_sixes, R.string.rule_three_sixes_hint, rules.threeSixes) { change(rules.copy(threeSixes = it)) }
                    HorizontalDivider()
                    Rule(R.string.rule_capture, R.string.rule_capture_hint, rules.captureToEnter) { change(rules.copy(captureToEnter = it)) }
                    HorizontalDivider()
                    if (rules.mode == Mode.TEAMS) {
                        Rule(R.string.rule_carry_over, R.string.rule_carry_over_hint, rules.partnerCarryOver) { change(rules.copy(partnerCarryOver = it)) }
                        HorizontalDivider()
                    }
                    Rule(R.string.rule_auto, R.string.rule_auto_hint, rules.autoMove) { change(rules.copy(autoMove = it)) }
                }
            }
            Hint(stringResource(R.string.setup_always))
        }
    }
    // With a game to continue, that is the main thing to do; a new one steps back.
    // With a remote or a keyboard one press starts the game.
    val mainButton = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    LaunchedEffect(inputMode, namesSaved) {
        if (inputMode != InputMode.Keyboard) return@LaunchedEffect
        withFrameNanos { }
        runCatching { mainButton.requestFocus() }
    }
    val play = @Composable {
        val shape = MaterialTheme.shapes.medium
        val going = game.inProgress
        if (going == null) {
            Button(start, Modifier.focusRequester(mainButton).fillMaxWidth().heightIn(min = 56.dp).testTag("start"), shape = shape) {
                Text(stringResource(R.string.setup_start), style = MaterialTheme.typography.titleMedium)
            }
        } else {
            InProgress(going, game.names(going))
            val again = @Composable { modifier: Modifier ->
                Button(resume, modifier.focusRequester(mainButton).heightIn(min = 56.dp).testTag("resume"), shape = shape) { Text(stringResource(R.string.setup_resume_action), textAlign = TextAlign.Center) }
            }
            val new = @Composable { modifier: Modifier ->
                OutlinedButton({ confirm = true }, modifier.heightIn(min = 56.dp).testTag("start"), shape = shape) { Text(stringResource(R.string.over_setup), textAlign = TextAlign.Center) }
            }
            if (largeText) {
                again(Modifier.fillMaxWidth())
                new(Modifier.fillMaxWidth())
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    new(Modifier.weight(1f))
                    again(Modifier.weight(1.4f))
                }
            }
        }
    }
    val choices = @Composable { modifier: Modifier ->
        Column(modifier) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                who()
                how()
            }
            // Whoever edits names saves them first; the button stays above the keyboard where there is room for it.
            if (editing && (!typing || roomToType)) {
                Button(
                    saveNames,
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp).fillMaxWidth().heightIn(min = 56.dp).testTag("names-save"),
                    shape = MaterialTheme.shapes.medium,
                ) { Text(stringResource(R.string.setup_names_save), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }
            } else if (!editing && !typing) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { play() }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        ThemeBackground(table, Modifier.fillMaxSize())
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= WIDE && maxWidth > maxHeight
            SystemBarIcons(overDark = onTable == Color.White, navigationOverDark = if (wide) onTable == Color.White else MaterialTheme.colorScheme.surface.luminance() < 0.4f)
            if (wide) {
                val panel = (maxWidth * 0.46f).coerceIn(300.dp, 560.dp)
                Row(Modifier.safeDrawingPadding().fillMaxSize()) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        header()
                        BoardPlace(boardTheme.current, onTable, onOpenBoardChooser, Modifier.weight(1f).fillMaxWidth())
                    }
                    Box(Modifier.width(panel).fillMaxHeight().padding(12.dp), contentAlignment = Alignment.Center) {
                        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) { choices(Modifier.fillMaxWidth()) }
                    }
                }
            } else {
                val room = maxHeight
                val share = if ((editNames || showRules) && !largeText) OPEN_SHEET_SHARE else SHEET_SHARE
                Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).fillMaxSize()) {
                    header()
                    // The board takes what the choices leave; the choices never take all of it, except from someone who types.
                    if (typing) Spacer(Modifier.height(8.dp))
                    else BoardPlace(boardTheme.current, onTable, onOpenBoardChooser, Modifier.weight(1f).heightIn(min = 0.dp).fillMaxWidth())
                    Surface(
                        Modifier.fillMaxWidth().heightIn(max = if (typing) room else room * share),
                        shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = CornerSize(0.dp), bottomEnd = CornerSize(0.dp)),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                    ) {
                        Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)), contentAlignment = Alignment.TopCenter) {
                            choices(Modifier.widthIn(max = 640.dp).fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.setup_replace_title)) },
            text = { Text(stringResource(R.string.setup_replace_text)) },
            confirmButton = { Button(onClick = start, shape = MaterialTheme.shapes.small, modifier = Modifier.testTag("replace")) { Text(stringResource(R.string.setup_start)) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

/** How much of the window the choices take at most when they stand under the board. */
private const val SHEET_SHARE = 0.72f

/** With the names or the rules open the choices scroll anyway, and the board keeps enough room for its picture. */
private const val OPEN_SHEET_SHARE = 0.62f

/** With less than this above the keyboard, the field gets it all; the keyboard's own Done saves too. */
private val ROOM_TO_SAVE = 280.dp

/** Writing on a light table. */
private val TABLE_INK = Color(0xFF1F1B16)

/** Opens and closes for a screen reader. */
private fun SemanticsPropertyReceiver.expandedState(open: Boolean, set: (Boolean) -> Unit) {
    if (open) collapse { set(false); true } else expand { set(true); true }
}

/** The chosen board, as large as there is room, with its name under it; a tap opens the chooser. */
@Composable
private fun BoardPlace(theme: BoardTheme, onTable: Color, onClick: () -> Unit, modifier: Modifier) {
    val label = stringResource(R.string.board_choose)
    val name = stringResource(theme.nameRes)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth - 32.dp, maxHeight - 72.dp, 760.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (side >= SMALLEST_PICTURE) {
                BoardPicture(
                    theme,
                    Modifier.size(side).shadow(10.dp, RoundedCornerShape(side * 0.03f)).clickable(onClickLabel = label, onClick = onClick).testTag("setup-board").clearAndSetSemantics { },
                    bakePx = if (side > 340.dp) 1200 else 800,
                )
            }
            Surface(
                onClick = onClick,
                modifier = Modifier.testTag("setup-board-chooser").semantics { contentDescription = "$label, $name" },
                shape = CircleShape,
                color = onTable.copy(alpha = 0.14f),
                contentColor = onTable,
                border = BorderStroke(1.dp, onTable.copy(alpha = 0.45f)),
            ) {
                Row(
                    Modifier.heightIn(min = 40.dp).padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, style = MaterialTheme.typography.titleSmall)
                    Text("›", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** 2, 3, 4 or 2 v 2: under "Players" the number is enough; a screen reader hears the whole name. */
@Composable
private fun shortModeName(mode: Mode): String = when (mode) {
    Mode.TWO -> "2"
    Mode.THREE -> "3"
    Mode.FOUR -> "4"
    Mode.TEAMS -> stringResource(R.string.mode_teams_short)
}

@Composable
private fun outName(out: Int): String = stringResource(
    when (out) {
        0 -> R.string.out_classic
        1 -> R.string.out_one
        2 -> R.string.out_fast
        else -> R.string.out_rush
    },
)

/** What is being played and whose turn it is in the game in progress. */
@Composable
private fun InProgress(state: GameState, names: Map<LudoColor, String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        TokenBadge(state.turn, Modifier.size(24.dp))
        val mode = modeName(state.rules.mode)
        Text(
            stringResource(R.string.setup_resume_text, mode, playerName(state.turn, names)),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.spokenAs(stringResource(R.string.setup_resume_text, mode, spokenName(state.turn, names))),
        )
    }
}

@Composable
private fun Seat(mode: Mode, color: LudoColor, name: String, computer: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    val seat = seatName(mode, color, if (computer) PlayerKind.COMPUTER else PlayerKind.HUMAN)
    val dye = LocalBoardColors.current[color].fill
    Surface(
        checked = !computer,
        onCheckedChange = { onChange(!it) },
        modifier = modifier.semantics {
            role = Role.Button
            stateDescription = seat
        },
        shape = MaterialTheme.shapes.medium,
        // A person's seat wears its colour, so who plays is seen at a glance; the word below says it too.
        color = if (computer) MaterialTheme.colorScheme.surface else dye.copy(alpha = 0.14f).compositeOver(MaterialTheme.colorScheme.surface),
        border = if (computer) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else BorderStroke(2.dp, dye),
    ) {
        Row(
            Modifier.heightIn(min = 60.dp).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TokenBadge(color, Modifier.size(24.dp))
            Column {
                // A wide name gets smaller, not shorter, as on its pad in the game.
                val style = MaterialTheme.typography.bodyLarge
                Text(
                    if (computer || name.isEmpty()) colorName(color) else name,
                    style = style,
                    autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
                // Read as the state, not twice.
                Box(Modifier.clearAndSetSemantics { }) {
                    Text(seat, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** What fits by [NameRule] goes into a name field, typed or pasted; the rest is left out. */
private val NameInput = InputTransformation {
    val typed = asCharSequence().toString()
    val kept = NameRule().typed(originalText.toString(), typed)
    if (kept != typed) {
        val behind = typed.length - selection.end
        replace(0, length, kept)
        placeCursorBeforeCharAt((kept.length - behind).coerceIn(0, kept.length))
    }
}

/** A person's own name, if they want one; left empty, the colour stays the name. */
@Composable
private fun NameField(color: LudoColor, state: TextFieldState, last: Boolean, onDone: () -> Unit) {
    val label = stringResource(R.string.setup_names_field, colorName(color))
    OutlinedTextField(
        state = state,
        modifier = Modifier.fillMaxWidth().testTag("name-${color.name}").semantics { contentDescription = label },
        textStyle = MaterialTheme.typography.bodyLarge,
        placeholder = { Text(colorName(color), style = MaterialTheme.typography.bodyLarge) },
        leadingIcon = { TokenBadge(color, Modifier.size(24.dp)) },
        inputTransformation = NameInput,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            autoCorrectEnabled = false,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        onKeyboardAction = if (last) KeyboardActionHandler { onDone() } else null,
        shape = MaterialTheme.shapes.small,
    )
}

@Composable
private fun Rule(title: Int, hint: Int, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Hint(stringResource(hint))
        }
        Switch(on, onCheckedChange = null)
    }
}

@Composable
internal fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
