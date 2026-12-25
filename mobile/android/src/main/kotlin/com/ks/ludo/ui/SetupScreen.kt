package com.ks.ludo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ks.ludo.GameController
import com.ks.ludo.NameRule
import com.ks.ludo.R
import com.ks.ludo.Setup
import com.ks.ludo.engine.Board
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

/** From here on who plays and how they play stand side by side, so that all of it is seen at once on a tablet. */
private val WIDE = 760.dp
private val LOBBY = 1040.dp

/** Four choices fit side by side from this width on, in both languages, unless the text is large. */
private val FOUR_ACROSS = 440.dp

/** With less height than this the start button keeps its place under what scrolls. */
private val ROOMY = 720.dp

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
    val start = {
        game.start(chosen())
        onPlay()
    }

    val toSettings = {
        game.setup = chosen()
        onSettings()
    }

    var editNames by rememberSaveable { mutableStateOf(false) }
    var showRules by rememberSaveable { mutableStateOf(false) }
    val apart = Arrangement.spacedBy(8.dp)
    val largeText = density.fontScale >= 1.3f

    val header = @Composable {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Crest(Modifier.size(40.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
            IconButton(onClick = toSettings, modifier = Modifier.testTag("settings")) { Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.common_settings)) }
        }
    }
    val resume = @Composable { wide: Boolean -> game.inProgress?.let { ResumeCard(it, game.names(it), wide, onPlay) } ?: Unit }
    val who: @Composable ColumnScope.(Int, Boolean) -> Unit = { columns, wide ->
        SectionTitle(stringResource(R.string.setup_mode))
        Grid(Mode.entries, columns, Modifier.selectableGroup()) { mode, modifier ->
            Choice(modeName(mode), rules.mode == mode, { change(rules.copy(mode = mode)) }, modifier.testTag("mode-${mode.name}"), oneLine = columns == 4)
        }

        SectionTitle(stringResource(R.string.setup_seats))
        Hint(stringResource(R.string.setup_seats_hint))
        // Two rows of seats take up what the other column is longer by.
        val fill = wide && rules.mode.seats.size > 2
        Grid(rules.mode.seats, 2, if (fill) Modifier.weight(1f) else Modifier, fill) { color, modifier ->
            val name = NameRule().clean(names.getValue(color).text.toString())
            Seat(rules.mode, color, name, color in setup.computers, modifier.testTag("seat-${color.name}")) { computer ->
                setup = setup.copy(computers = if (computer) setup.computers + color else setup.computers - color)
            }
        }

        // The fields are made only when someone asks for them.
        val people = rules.mode.seats - setup.computers
        if (people.isNotEmpty()) {
            Expander(stringResource(R.string.setup_names_edit), null, editNames, { editNames = it }, Modifier.testTag("names"))
            if (editNames) {
                Hint(stringResource(R.string.setup_names_hint))
                for (color in people) key(color) { NameField(color, names.getValue(color), last = color == people.last()) }
            }
        }
    }
    val out = @Composable { columns: Int ->
        SectionTitle(stringResource(R.string.setup_out))
        Grid(Rules.startChoices, columns, Modifier.selectableGroup()) { out, modifier ->
            val text = when (out) {
                0 -> R.string.out_classic
                1 -> R.string.out_one
                2 -> R.string.out_fast
                else -> R.string.out_rush
            }
            Choice(stringResource(text), rules.tokensOut == out, { change(rules.copy(tokensOut = out)) }, modifier.testTag("out-$out"), oneLine = columns == 4)
        }
    }
    val house = @Composable {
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
    }
    val boardPicker = @Composable {
        Surface(
            onClick = onOpenBoardChooser,
            modifier = Modifier.fillMaxWidth().testTag("setup-board-chooser"),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                Modifier.heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BoardSwatchDot(boardTheme.current, Modifier.size(30.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.board_choose), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(boardTheme.current.nameRes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    // With a game to continue, that is the main thing to do; a new one steps back.
    val play = @Composable { modifier: Modifier ->
        val button = modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("start")
        val shape = MaterialTheme.shapes.small
        if (game.inProgress == null) {
            Button(start, button, shape = shape) { Text(stringResource(R.string.setup_start)) }
        } else {
            OutlinedButton({ confirm = true }, button, shape = shape) { Text(stringResource(R.string.over_setup)) }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            if (maxWidth >= WIDE) {
                val column = (minOf(maxWidth, LOBBY) - 64.dp) / 2
                val columns = if (column >= FOUR_ACROSS && !largeText) 4 else 2
                val roomy = maxHeight >= ROOMY && !largeText
                Column(Modifier.widthIn(max = LOBBY).fillMaxSize()) {
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = apart,
                    ) {
                        header()
                        WovenEdge(Modifier.fillMaxWidth())
                        if (game.inProgress != null) Box(Modifier.padding(top = 8.dp)) { resume(true) }
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = apart) {
                                who(columns, true)
                                // Here and not beside the rules: the seats give up the height it needs, so the start button stays in sight.
                                if (rules.mode.seats.size > 2) boardPicker()
                            }
                            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = apart) {
                                out(columns)
                                if (rules.mode.seats.size <= 2) boardPicker()
                                SectionTitle(stringResource(R.string.setup_rules))
                                house()
                                if (roomy) {
                                    // Both columns end on one line, unless the name fields make the left one much longer.
                                    if (!editNames) Spacer(Modifier.weight(1f))
                                    play(Modifier.padding(top = 8.dp))
                                }
                            }
                        }
                        Box(Modifier.padding(top = 8.dp)) { Hint(stringResource(R.string.setup_always)) }
                    }
                    if (!roomy && !typing) {
                        HorizontalDivider()
                        Box(Modifier.padding(horizontal = 16.dp)) { play(Modifier.padding(vertical = 12.dp)) }
                    }
                }
            } else {
                Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = apart,
                    ) {
                        header()
                        resume(false)
                        who(2, false)
                        out(2)
                        boardPicker()
                        val on = listOfNotNull(rules.threeSixes, rules.captureToEnter, rules.partnerCarryOver.takeIf { rules.mode == Mode.TEAMS }, rules.autoMove)
                        Expander(
                            stringResource(R.string.setup_rules),
                            stringResource(R.string.setup_rules_summary, on.count { it }.toString(), on.size.toString()),
                            showRules, { showRules = it }, Modifier.padding(top = 8.dp).testTag("rules"),
                        )
                        if (showRules) {
                            house()
                            Hint(stringResource(R.string.setup_always))
                        }
                    }
                    if (!typing) {
                        HorizontalDivider()
                        Box(Modifier.padding(horizontal = 16.dp)) { play(Modifier.padding(vertical = 12.dp)) }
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

/** The game in progress; [wide] puts its button beside what it says, behind an edge in the colour whose turn it is. */
@Composable
private fun ResumeCard(state: GameState, names: Map<LudoColor, String>, wide: Boolean, onPlay: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        val button = @Composable { modifier: Modifier ->
            Button(onClick = onPlay, shape = MaterialTheme.shapes.small, modifier = modifier.heightIn(min = 48.dp).testTag("resume")) {
                Text(stringResource(R.string.setup_resume_action))
            }
        }
        if (wide) {
            Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(6.dp).fillMaxHeight().background(LocalBoardColors.current[state.turn].fill))
                Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Progress(state, names) }
                button(Modifier.padding(end = 16.dp).widthIn(min = 240.dp))
            }
        } else {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Progress(state, names)
                button(Modifier.fillMaxWidth())
            }
        }
    }
}

/** Whose turn it is in the game in progress, and how many tokens each player has home. */
@Composable
private fun Progress(state: GameState, names: Map<LudoColor, String>) {
    Text(stringResource(R.string.setup_resume_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        TokenBadge(state.turn, Modifier.size(24.dp))
        val mode = modeName(state.rules.mode)
        Text(
            stringResource(R.string.setup_resume_text, mode, playerName(state.turn, names)),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.spokenAs(stringResource(R.string.setup_resume_text, mode, spokenName(state.turn, names))),
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (player in state.players) {
            val home = stringResource(R.string.setup_resume_home, spokenName(player.color, names), player.homeCount.toString())
            Row(
                Modifier.clearAndSetSemantics { contentDescription = home },
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                TokenBadge(player.color, Modifier.size(20.dp))
                Text("${player.homeCount}/${Board.TOKENS}", style = MaterialTheme.typography.bodyMedium)
            }
        }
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
            Modifier.heightIn(min = 64.dp).padding(8.dp),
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
private fun NameField(color: LudoColor, state: TextFieldState, last: Boolean) {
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
