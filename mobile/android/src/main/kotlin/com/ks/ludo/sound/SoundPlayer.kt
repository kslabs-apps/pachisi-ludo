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
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Plays the game's sounds through SoundPool, as a game sound: the media volume sets how loud, and the
 * phone on silent or vibrate plays none. The sounds are made once on a background thread at start
 * ([Synth]) and kept as small WAV files in the cache.
 */
class SoundPlayer(context: Context, private val prefs: SharedPreferences) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val folder = File(context.cacheDir, "sounds")
    private val ready = ConcurrentHashMap<Sound, Int>()
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        )
        .build()

    /** Sound on or off; saved, on by default. */
    var on: Boolean by mutableStateOf(prefs.getBoolean(KEY_SOUND, true))
        private set

    fun set(on: Boolean) {
        this.on = on
        prefs.edit { putBoolean(KEY_SOUND, on) }
    }

    init {
        Thread({
            runCatching {
                folder.mkdirs()
                for (sound in Sound.entries) {
                    val file = File(folder, "v$VERSION-${sound.name.lowercase()}.wav")
                    if (!file.isFile) {
                        // Written whole, then named: a file cut short by a closed app is never read.
                        val part = File(folder, "${file.name}.part")
                        part.writeBytes(Synth.wav(Synth.render(sound)))
                        part.renameTo(file)
                    }
                    // Until a sound has loaded, SoundPool plays nothing for it.
                    ready[sound] = pool.load(file.path, 1)
                }
                folder.listFiles()?.filterNot { it.name.startsWith("v$VERSION-") && it.name.endsWith(".wav") }?.forEach { it.delete() }
            }
        }, "sounds").apply { priority = Thread.MIN_PRIORITY }.start()
    }

    fun play(sound: Sound) {
        if (!on || audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val id = ready[sound] ?: return
        pool.play(id, 1f, 1f, if (sound == Sound.WIN || sound == Sound.HISS) 1 else 0, 0, 1f)
    }

    companion object {
        private const val KEY_SOUND = "sound"

        /** Raise when [Synth] changes, so the cached files are made again. */
        private const val VERSION = 1
    }
}
