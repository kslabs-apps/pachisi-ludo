package com.ks.ludo.sound

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.ks.ludo.ui.LifelikeMotion
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Plays synthesized game sounds via SoundPool using media volume while respecting silent/vibrate mode.
 * Cached WAV files are generated once off the main thread at startup.
 */
class SoundPlayer(context: Context, private val prefs: SharedPreferences) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val folder = File(context.cacheDir, "sounds")
    private val ready = ConcurrentHashMap<Sound, Int>()
    private var rollCount = 0
    private var captureCount = 0
    private var homeCount = 0
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(5)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        )
        .build()

    /** Sound on or off; saved, on by default. */
    var on: Boolean by mutableStateOf(prefs.getBoolean(KEY_SOUND, true))
        private set

    /** With a hiss and fanfares, or calm wood; saved, lively by default. */
    var style: SoundStyle by mutableStateOf(SoundStyle.entries.firstOrNull { it.name == prefs.getString(KEY_STYLE, null) } ?: SoundStyle.LIVELY)
        private set

    /** Plays the new style's capture at once, so that the choice can be heard. */
    fun chooseStyle(style: SoundStyle) {
        this.style = style
        prefs.edit { putString(KEY_STYLE, style.name) }
        playCapture(1f)
    }

    /** Gentle turn chime; saved, off by default (Spec 18 §1b C). */
    var turnChimeOn: Boolean by mutableStateOf(prefs.getBoolean(KEY_TURN_CHIME, false))
        private set

    /** The phone's short vibration on a roll of one's own and on a capture; saved, on by default. */
    var vibrationOn: Boolean by mutableStateOf(prefs.getBoolean(KEY_VIBRATION, true))
        private set

    fun setVibration(on: Boolean) {
        vibrationOn = on
        prefs.edit { putBoolean(KEY_VIBRATION, on) }
    }

    fun set(on: Boolean) {
        this.on = on
        prefs.edit { putBoolean(KEY_SOUND, on) }
    }

    fun setTurnChime(on: Boolean) {
        this.turnChimeOn = on
        prefs.edit { putBoolean(KEY_TURN_CHIME, on) }
    }

    init {
        Thread({
            runCatching {
                folder.mkdirs()
                for (sound in Sound.entries) {
                    val file = File(folder, "v$VERSION-${sound.name.lowercase()}.wav")
                    if (!file.isFile) {
                        val part = File(folder, "${file.name}.part")
                        part.writeBytes(Synth.wav(Synth.render(sound)))
                        part.renameTo(file)
                    }
                    ready[sound] = pool.load(file.path, 1)
                }
                folder.listFiles()?.filterNot { it.name.startsWith("v$VERSION-") && it.name.endsWith(".wav") }?.forEach { it.delete() }
            }
        }, "sounds").apply { priority = Thread.MIN_PRIORITY }.start()
    }

    fun play(sound: Sound, rate: Float = 1f) {
        if (!on || audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val chosen = if (sound == Sound.ROLL) {
            Synth.rollVariants[LifelikeMotion.rollSoundVariant(rollCount++, Synth.rollVariants.size)]
        } else sound
        val id = ready[chosen] ?: return
        val volume = if (chosen == Sound.YOUR_TURN) 0.5f else 1f
        pool.play(id, volume, volume, if (chosen in LOUD) 1 else 0, 0, rate.coerceIn(0.75f, 1.5f))
    }

    /** Each player's token has a pitch of its own, so that a long game does not sound the same all the time. */
    fun playHop(hopIndex: Int, seat: Int) = play(Sound.HOP, LifelikeMotion.hopPlaybackRate(hopIndex) * SEAT_PITCH[seat % SEAT_PITCH.size])

    /** The three hisses take turns. Only wood keeps up with the game's [rate]: a faster hiss would be shrill. */
    fun playCapture(rate: Float) = play(style.capture[captureCount++ % style.capture.size], if (style == SoundStyle.WOOD) rate else 1f)

    fun playHome() = play(style.home[homeCount++ % style.home.size])

    fun playWin() = play(style.win)

    fun playYourTurn() {
        if (turnChimeOn) play(Sound.YOUR_TURN)
    }

    companion object {
        private const val KEY_SOUND = "sound"
        private const val KEY_STYLE = "sound_style"
        private const val KEY_VIBRATION = "vibration"
        private const val KEY_TURN_CHIME = "turn_chime"

        /** A token's steps must not cut these off. */
        private val LOUD = SoundStyle.entries.flatMap { it.capture + it.home + it.win }.toSet()
        private val SEAT_PITCH = floatArrayOf(1f, 1.12f, 0.9f, 1.06f)

        /** Raised when [Synth] changes so cached WAV files are rebuilt. */
        private const val VERSION = 4
    }
}
