package com.ks.ludo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.unit.dp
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

/** The first screen: go on with the last game, or agree on a new one. */
@Composable
fun SetupScreen(game: GameController, onPlay: () -> Unit, onSettings: () -> Unit) {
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

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
                    IconButton(onClick = toSettings, modifier = Modifier.testTag("settings")) { Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.common_settings)) }
                }
                game.inProgress?.let { ResumeCard(it, game.names(it), onPlay) }

                SectionTitle(stringResource(R.string.setup_mode))
                Pairs(Mode.entries, Modifier.selectableGroup()) { mode, modifier ->
                    Choice(modeName(mode), rules.mode == mode, { change(rules.copy(mode = mode)) }, modifier.testTag("mode-${mode.name}"))
                }

                SectionTitle(stringResource(R.string.setup_seats))
                Hint(stringResource(R.string.setup_seats_hint))
                Pairs(rules.mode.colors) { color, modifier ->
                    Seat(rules.mode, color, color in setup.computers, modifier.testTag("seat-${color.name}")) { computer ->
                        setup = setup.copy(computers = if (computer) setup.computers + color else setup.computers - color)
                    }
                }

                val people = rules.mode.colors - setup.computers
                if (people.isNotEmpty()) {
                    Hint(stringResource(R.string.setup_names_hint))
                    for (color in people) key(color) { NameField(color, names.getValue(color), last = color == people.last()) }
                }

                SectionTitle(stringResource(R.string.setup_out))
                Pairs(Rules.startChoices, Modifier.selectableGroup()) { out, modifier ->
                    val text = when (out) {
                        0 -> R.string.out_classic
                        1 -> R.string.out_one
                        2 -> R.string.out_fast
                        else -> R.string.out_rush
                    }
                    Choice(stringResource(text), rules.tokensOut == out, { change(rules.copy(tokensOut = out)) }, modifier.testTag("out-$out"))
                }

                SectionTitle(stringResource(R.string.setup_rules))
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
            if (typing) return@Column
            HorizontalDivider()
            // With a game to continue, that is the main thing to do; a new one steps back.
            val startButton = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).heightIn(min = 52.dp).testTag("start")
            val shape = MaterialTheme.shapes.small
            if (game.inProgress == null) {
                Button(start, startButton, shape = shape) { Text(stringResource(R.string.setup_start)) }
            } else {
                OutlinedButton({ confirm = true }, startButton, shape = shape) { Text(stringResource(R.string.over_setup)) }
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

@Composable
private fun ResumeCard(state: GameState, names: Map<LudoColor, String>, onPlay: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Button(onClick = onPlay, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("resume")) {
                Text(stringResource(R.string.setup_resume_action))
            }
        }
    }
}

@Composable
private fun Seat(mode: Mode, color: LudoColor, computer: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    val seat = seatName(mode, color, if (computer) PlayerKind.COMPUTER else PlayerKind.HUMAN)
    Surface(
        checked = computer,
        onCheckedChange = onChange,
        modifier = modifier.semantics {
            role = Role.Button
            stateDescription = seat
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            Modifier.heightIn(min = 64.dp).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TokenBadge(color, Modifier.size(24.dp))
            Column {
                Text(colorName(color), style = MaterialTheme.typography.bodyLarge)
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
