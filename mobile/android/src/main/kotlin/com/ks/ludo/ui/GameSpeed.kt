package com.ks.ludo.ui

import android.content.SharedPreferences
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.edit
import kotlin.math.roundToInt

/** How fast the game is shown (owner, 2026-12-25). Normal is Ludo King's pace; the rules know nothing of it. */
enum class GameSpeed(val factor: Float, val label: String) {
    NORMAL(1f, "1×"),
    FAST(1.5f, "1.5×"),
    FASTEST(2f, "2×"),
    ;

    val next: GameSpeed get() = entries[(ordinal + 1) % entries.size]

    /** [millis] at normal speed, at this speed. */
    fun of(millis: Int): Int = (millis / factor).roundToInt()

    /** Sounds keep up without turning shrill: 2x plays them at 1.4 times their speed. */
    val soundRate: Float get() = 1f + (factor - 1f) * 0.4f
}

class GameSpeedPreference(private val prefs: SharedPreferences) {
    var current: GameSpeed by mutableStateOf(GameSpeed.entries.firstOrNull { it.name == prefs.getString(KEY, null) } ?: GameSpeed.NORMAL)
        private set

    fun set(speed: GameSpeed) {
        current = speed
        prefs.edit { putString(KEY, speed.name) }
    }

    private companion object {
        const val KEY = "game_speed"
    }
}

/** The speed in the game's top bar; a tap goes on to the next one, from the next roll or move. */
@Composable
fun SpeedButton(preference: GameSpeedPreference, title: String) {
    val speed = preference.current
    TextButton(
        onClick = { preference.set(speed.next) },
        modifier = Modifier.testTag("game-speed").semantics { contentDescription = "$title, ${speed.label}" },
    ) { Text(speed.label, maxLines = 1, softWrap = false) }
}
