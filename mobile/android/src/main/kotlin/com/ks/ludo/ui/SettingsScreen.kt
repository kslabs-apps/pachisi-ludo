package com.ks.ludo.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.ks.ludo.BuildConfig
import com.ks.ludo.Demo
import com.ks.ludo.R
import com.ks.ludo.sound.SoundPlayer
import com.ks.utility.theme.ThemeMode
import com.ks.utility.theme.ThemePreference

@Composable
fun SettingsScreen(
    theme: ThemePreference,
    sound: SoundPlayer,
    onBack: () -> Unit,
    /** "Updates"; nothing in the Google Play build. */
    updates: @Composable () -> Unit,
    onDemo: ((Demo) -> Unit)? = null,
) {
    // Both choices restart the screen, which then reads them again.
    val language = AppCompatDelegate.getApplicationLocales()[0]?.language.orEmpty()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            TopBar(stringResource(R.string.common_settings), onBack)
            Column(
                Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                DropDown(
                    label = stringResource(R.string.common_language),
                    options = listOf(
                        "" to stringResource(R.string.common_language_system),
                        "en" to stringResource(R.string.common_language_english),
                        "hi" to stringResource(R.string.common_language_hindi),
                    ),
                    selected = language,
                    tag = "language",
                ) { tag ->
                    AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
                }
                DropDown(
                    label = stringResource(R.string.common_theme_title),
                    options = listOf(
                        ThemeMode.SYSTEM to stringResource(R.string.common_theme_system),
                        ThemeMode.LIGHT to stringResource(R.string.common_theme_light),
                        ThemeMode.DARK to stringResource(R.string.common_theme_dark),
                    ),
                    selected = theme.mode,
                    tag = "theme",
                    onSelect = theme::set,
                )
                DropDown(
                    label = stringResource(R.string.settings_sound),
                    options = listOf(true to stringResource(R.string.sound_on), false to stringResource(R.string.sound_off)),
                    selected = sound.on,
                    tag = "sound",
                    onSelect = sound::set,
                )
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
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> DropDown(label: String, options: List<Pair<T, String>>, selected: T, tag: String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var chosen by remember(selected) { mutableStateOf(selected) }
    // The label stands above the field. An outlined field's own label sits on its top border and, with large
    // text, reaches out of the field (the self-test's layout audit found it at font scale 1.5).
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ExposedDropdownMenuBox(open, onExpandedChange = { open = it }, modifier = Modifier.testTag(tag)) {
            OutlinedTextField(
                value = options.firstOrNull { it.first == chosen }?.second ?: options.first().second,
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
                modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).semantics { contentDescription = label },
            )
            ExposedDropdownMenu(open, onDismissRequest = { open = false }) {
                for ((value, text) in options) {
                    DropdownMenuItem(
                        text = { Text(text) },
                        onClick = {
                            open = false
                            chosen = value
                            onSelect(value)
                        },
                        modifier = Modifier.testTag("$tag-$value"),
                    )
                }
            }
        }
    }
}
