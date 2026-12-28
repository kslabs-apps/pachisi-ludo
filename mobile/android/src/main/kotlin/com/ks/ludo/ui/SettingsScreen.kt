package com.ks.ludo.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.ks.ludo.BuildConfig
import com.ks.ludo.Demo
import com.ks.ludo.R
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.sound.SoundPlayer
import com.ks.ludo.sound.SoundStyle
import com.ks.utility.theme.ThemeMode
import com.ks.utility.theme.ThemePreference

@Composable
fun SettingsScreen(
    theme: ThemePreference,
    boardTheme: BoardThemePreference,
    speed: GameSpeedPreference,
    sound: SoundPlayer,
    onOpenBoardChooser: () -> Unit,
    onOpenDiceChooser: () -> Unit,
    onBack: () -> Unit,
    /** "Updates"; nothing in the Google Play build. */
    updates: @Composable () -> Unit,
    onDemo: ((Demo) -> Unit)? = null,
) {
    // Language and theme restart the screen, which then reads them again.
    val language = AppCompatDelegate.getApplicationLocales()[0]?.language.orEmpty()
    val look = @Composable {
        Section(stringResource(R.string.settings_look)) {
            LookRow(stringResource(R.string.board_choose), stringResource(boardTheme.current.nameRes), "settings-board-chooser", onOpenBoardChooser) { BoardSwatchDot(boardTheme.current, it) }
            val dice = LocalDice.current
            val dye = dice.color.on(boardTheme.current, LudoColor.RED)
            val dyed = if (dice.look.coloured) " · " + stringResource(dice.color.nameRes) else ""
            LookRow(stringResource(R.string.dice_title), stringResource(dice.look.nameRes) + dyed, "settings-dice-chooser", onOpenDiceChooser) {
                Canvas(it) { drawGameDie(dice.look, dye, 5) }
            }
            Choices(
                stringResource(R.string.common_theme_title),
                listOf(
                    ThemeMode.SYSTEM to stringResource(R.string.settings_system),
                    ThemeMode.LIGHT to stringResource(R.string.common_theme_light),
                    ThemeMode.DARK to stringResource(R.string.common_theme_dark),
                ),
                theme.mode, "theme", theme::set,
            )
            Choices(
                stringResource(R.string.common_language),
                listOf(
                    "" to stringResource(R.string.settings_system),
                    "en" to stringResource(R.string.common_language_english),
                    "hi" to stringResource(R.string.common_language_hindi),
                ),
                language, "language",
            ) { tag ->
                AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
            }
        }
    }
    val play = @Composable {
        Section(stringResource(R.string.settings_play)) {
            Choices(
                stringResource(R.string.settings_speed),
                listOf(
                    GameSpeed.NORMAL to stringResource(R.string.speed_normal),
                    GameSpeed.FAST to GameSpeed.FAST.label,
                    GameSpeed.FASTEST to GameSpeed.FASTEST.label,
                ),
                speed.current, "speed", speed::set,
            )
            Toggle(R.string.settings_vibration, R.string.settings_vibration_hint, sound.vibrationOn, "vibration", sound::setVibration)
        }
    }
    val sounds = @Composable {
        Section(stringResource(R.string.settings_sound)) {
            Toggle(R.string.settings_sounds, null, sound.on, "sound", sound::set)
            if (sound.on) {
                Choices(
                    stringResource(R.string.settings_sound_style),
                    listOf(SoundStyle.LIVELY to stringResource(R.string.sound_lively), SoundStyle.WOOD to stringResource(R.string.sound_wood)),
                    sound.style, "sound-style", sound::chooseStyle,
                )
                Hint(stringResource(if (sound.style == SoundStyle.LIVELY) R.string.sound_lively_hint else R.string.sound_wood_hint))
                Listen(sound)
                Toggle(R.string.settings_turn_chime, R.string.settings_turn_chime_hint, sound.turnChimeOn, "turn-chime", sound::setTurnChime)
            }
        }
    }
    val rest = @Composable {
        updates()
        // DEV builds only: start where a capture, a token home and the win come within a few rolls.
        if (onDemo != null) {
            OutlinedButton(onClick = { onDemo(Demo.CAPTURES) }, modifier = Modifier.fillMaxWidth().testTag("dev-captures")) {
                Text(stringResource(R.string.dev_captures))
            }
            OutlinedButton(onClick = { onDemo(Demo.ENDGAME) }, modifier = Modifier.fillMaxWidth().testTag("dev-endgame")) {
                Text(stringResource(R.string.dev_endgame))
            }
        }
        Hint(stringResource(R.string.settings_about, BuildConfig.VERSION_NAME))
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            TopBar(stringResource(R.string.common_settings), onBack)
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                // Large text needs the room of a wider screen before it goes into two columns.
                val two = maxWidth >= 720.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
                val page = Modifier.widthIn(max = if (two) 1080.dp else 640.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)
                if (two) {
                    Row(page, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        SettingsColumn(Modifier.weight(1f)) { look(); play() }
                        SettingsColumn(Modifier.weight(1f)) { sounds(); rest() }
                    }
                } else {
                    SettingsColumn(page) { look(); play(); sounds(); rest() }
                }
            }
        }
    }
}

@Composable
private fun SettingsColumn(modifier: Modifier, content: @Composable () -> Unit) =
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) { content() }

/** What belongs together, in one frame under its heading. */
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
        )
        Surface(shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
        }
    }
}

/** One line with a picture of what is chosen; it opens the page to choose from. */
@Composable
private fun LookRow(title: String, chosen: String, tag: String, onClick: () -> Unit, picture: @Composable (Modifier) -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag), shape = MaterialTheme.shapes.small, color = Color.Transparent) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            picture(Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Hint(chosen)
            }
            Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Side by side; with large text below each other, so that no word is cut. */
@Composable
private fun columns(choices: Int): Int = if (LocalDensity.current.fontScale > 1.25f) 1 else choices

/** Every choice in sight and one tap away, under its label. */
@Composable
private fun <T> Choices(label: String, options: List<Pair<T, String>>, selected: T, tag: String, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Grid(options, columns(options.size), Modifier.fillMaxWidth().selectableGroup().testTag(tag).semantics { contentDescription = label }) { (value, text), modifier ->
            Choice(text, value == selected, { onSelect(value) }, modifier.testTag("$tag-$value"), oneLine = true)
        }
    }
}

/** Hear the three big moments without playing up to them. */
@Composable
private fun Listen(sound: SoundPlayer) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.settings_listen), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val moments = listOf<Pair<Int, () -> Unit>>(
            R.string.listen_cut to { sound.playCapture(1f) },
            R.string.listen_home to sound::playHome,
            R.string.listen_win to sound::playWin,
        )
        Grid(moments, columns(moments.size), Modifier.fillMaxWidth()) { (text, play), modifier ->
            Choice(stringResource(text), false, play, modifier.semantics { role = Role.Button }, oneLine = true)
        }
    }
}

@Composable
private fun Toggle(title: Int, hint: Int?, on: Boolean, tag: String, set: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = set).heightIn(min = 48.dp).testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (hint != null) Hint(stringResource(hint))
        }
        Switch(on, onCheckedChange = null)
    }
}
