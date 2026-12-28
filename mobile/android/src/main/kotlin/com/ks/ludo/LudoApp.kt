package com.ks.ludo

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import com.ks.ludo.engine.Dice
import com.ks.ludo.sound.SoundPlayer
import com.ks.ludo.ui.BoardThemePreference
import com.ks.ludo.ui.DicePreference
import com.ks.ludo.ui.GameSpeedPreference
import com.ks.utility.theme.ThemeMode
import com.ks.utility.theme.ThemePreference
import java.security.SecureRandom

class LudoApp : Application() {
    /** The game outlives a rotation or a change of theme or language; its save outlives the process. */
    lateinit var game: GameController
        internal set

    lateinit var theme: ThemePreference
        private set

    lateinit var boardTheme: BoardThemePreference
        private set

    lateinit var dice: DicePreference
        private set

    lateinit var speed: GameSpeedPreference
        private set

    lateinit var sound: SoundPlayer
        private set

    lateinit var updater: Updater
        private set

    /** The game is on the screen: an update never comes over it. */
    @Volatile var playing = false

    override fun onCreate() {
        super.onCreate()
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        theme = ThemePreference(load = { prefs.getString(KEY_THEME, null) }, save = { mode -> prefs.edit { putString(KEY_THEME, mode) } })
        theme.addListener(::applyTheme)
        applyTheme(theme.mode)
        boardTheme = BoardThemePreference(prefs)
        dice = DicePreference(prefs)
        speed = GameSpeedPreference(prefs)
        sound = SoundPlayer(this, prefs)
        game = GameController(getSharedPreferences(GameController.PREFERENCES, Context.MODE_PRIVATE), fairDice())
        updater = Updater(this) { playing }
    }

    /** AppCompat restarts the open screen in the chosen theme; Compose then reads it from the system. */
    private fun applyTheme(mode: ThemeMode) = AppCompatDelegate.setDefaultNightMode(
        when (mode) {
            ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
        },
    )

    companion object {
        private const val KEY_THEME = "theme"

        /** The system's secure random numbers; nextInt gives every face the same chance. */
        fun fairDice(): Dice = SecureRandom().let { random -> Dice { random.nextInt(6) + 1 } }
    }
}
