package com.ks.ludo

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.ks.ludo.ui.GameScreen
import com.ks.ludo.ui.DiceChooserDialog
import com.ks.ludo.ui.LocalCovered
import com.ks.ludo.ui.LocalDice
import com.ks.ludo.ui.LudoTheme
import com.ks.ludo.ui.SettingsScreen
import com.ks.ludo.ui.SetupScreen
import com.ks.ludo.ui.ThemeChooserDialog

private enum class Screen { SETUP, GAME, SETTINGS }

/** AppCompat activity: it applies the per-app language on Android 8 to 12, and the theme choice. */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as LudoApp
        // The volume keys set the game's loudness (media volume), also between sounds.
        volumeControlStream = AudioManager.STREAM_MUSIC
        app.updater.attach(this)
        setContent {
            LudoTheme(app.boardTheme.current) {
                var screen by rememberSaveable { mutableStateOf(Screen.SETUP) }
                var showBoardChooser by rememberSaveable { mutableStateOf(false) }
                var showDiceChooser by rememberSaveable { mutableStateOf(false) }
                val toSetup = {
                    app.game.clear()
                    screen = Screen.SETUP
                }
                BackHandler(enabled = screen != Screen.SETUP, onBack = toSetup)
                val game = app.game.game
                SideEffect { app.playing = screen == Screen.GAME }
                CompositionLocalProvider(LocalCovered provides showBoardChooser, LocalDice provides app.dice) {
                    when {
                        screen == Screen.SETTINGS -> SettingsScreen(
                            theme = app.theme,
                            boardTheme = app.boardTheme,
                            speed = app.speed,
                            sound = app.sound,
                            onOpenBoardChooser = { showBoardChooser = true },
                            onOpenDiceChooser = { showDiceChooser = true },
                            onBack = toSetup,
                            updates = { app.updater.Section() },
                            onDemo = if (BuildConfig.DEV) { demo -> app.game.start(demo.setup, demo.state()); screen = Screen.GAME } else null,
                        )
                        screen == Screen.GAME && game != null -> GameScreen(
                            controller = app.game,
                            state = game,
                            sound = app.sound,
                            boardTheme = app.boardTheme,
                            speed = app.speed,
                            onOpenBoardChooser = { showBoardChooser = true },
                            onBack = toSetup,
                            paused = showBoardChooser || showDiceChooser,
                        )
                        else -> SetupScreen(
                            game = app.game,
                            boardTheme = app.boardTheme,
                            onOpenBoardChooser = { showBoardChooser = true },
                            onPlay = { screen = Screen.GAME },
                            onSettings = { screen = Screen.SETTINGS },
                        )
                    }
                }
                if (showBoardChooser) {
                    ThemeChooserDialog(
                        preference = app.boardTheme,
                        onOpenDice = {
                            showDiceChooser = true
                            showBoardChooser = false
                        },
                        onDismiss = { showBoardChooser = false },
                    )
                }
                if (showDiceChooser) {
                    CompositionLocalProvider(LocalDice provides app.dice) { DiceChooserDialog(app.boardTheme) { showDiceChooser = false } }
                }
                app.updater.Popup()
            }
        }
        // At a new opening, not after a rotation or a change of theme or language.
        if (savedInstanceState == null) window.decorView.post { app.updater.onOpened() }
    }

    override fun onResume() {
        super.onResume()
        (application as LudoApp).updater.onForeground()
    }
}
