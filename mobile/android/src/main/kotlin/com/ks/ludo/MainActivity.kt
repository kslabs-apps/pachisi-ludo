package com.ks.ludo

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.ks.ludo.ui.GameScreen
import com.ks.ludo.ui.LudoTheme
import com.ks.ludo.ui.SettingsScreen
import com.ks.ludo.ui.SetupScreen

private enum class Screen { SETUP, GAME, SETTINGS }

/** AppCompat activity: it applies the per-app language on Android 8 to 12, and the theme choice. */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as LudoApp
        // The volume keys set the game's loudness (media volume), also between sounds.
        volumeControlStream = AudioManager.STREAM_MUSIC
        setContent {
            LudoTheme {
                var screen by rememberSaveable { mutableStateOf(Screen.SETUP) }
                val toSetup = {
                    app.game.clear()
                    screen = Screen.SETUP
                }
                BackHandler(enabled = screen != Screen.SETUP, onBack = toSetup)
                val game = app.game.game
                when {
                    screen == Screen.SETTINGS -> SettingsScreen(
                        app.theme, app.sound, onBack = toSetup,
                        onDemo = if (BuildConfig.DEV) { demo -> app.game.start(demo.setup, demo.state()); screen = Screen.GAME } else null,
                    )
                    screen == Screen.GAME && game != null -> GameScreen(app.game, game, app.sound, onBack = toSetup)
                    else -> SetupScreen(
                        game = app.game,
                        onPlay = { screen = Screen.GAME },
                        onSettings = { screen = Screen.SETTINGS },
                    )
                }
            }
        }
    }
}
