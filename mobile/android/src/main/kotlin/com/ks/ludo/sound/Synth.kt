package com.ks.ludo.sound

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** The game's sounds. Synthesized deterministically at start: zero shipped audio files. */
enum class Sound { ROLL, ROLL_2, ROLL_3, ROLL_4, HOP, ENTER, SAFE, HISS, HOME, WIN, YOUR_TURN }

/**
 * Generates crisp 16-bit mono PCM at [RATE]. Pure arithmetic, fixed seeds, and compact enough
 * that every sound together stays comfortably under 400 KB of samples (Spec 18 §1b C).
 */
object Synth {
    const val RATE = 24_000

    /** The longest sound, in seconds; nothing is ever longer. */
    const val MAX_SECONDS = 2.1

    val rollVariants: List<Sound> = listOf(Sound.ROLL, Sound.ROLL_2, Sound.ROLL_3, Sound.ROLL_4)

    fun render(sound: Sound): ShortArray = toPcm(
        when (sound) {
            Sound.ROLL -> roll(seed = 7, rhythm = listOf(0.0, 0.068, 0.125, 0.195, 0.25, 0.30))
            Sound.ROLL_2 -> roll(seed = 19, rhythm = listOf(0.0, 0.058, 0.118, 0.172, 0.235, 0.295))
            Sound.ROLL_3 -> roll(seed = 31, rhythm = listOf(0.0, 0.075, 0.140, 0.210, 0.275))
            Sound.ROLL_4 -> roll(seed = 47, rhythm = listOf(0.0, 0.062, 0.112, 0.178, 0.230, 0.285))
            Sound.HOP -> hop()
            Sound.ENTER -> enter()
            Sound.SAFE -> safe()
            Sound.HISS -> captureKnockAndRun()
            Sound.HOME -> home()
            Sound.WIN -> win()
            Sound.YOUR_TURN -> yourTurn()
        },
    )

    /** A RIFF/WAVE file of [pcm], which SoundPool reads. */
    fun wav(pcm: ShortArray): ByteArray {
        val data = pcm.size * 2
        val out = ByteArray(44 + data)
        fun text(at: Int, s: String) = s.forEachIndexed { i, c -> out[at + i] = c.code.toByte() }
        fun int(at: Int, v: Int, bytes: Int) = repeat(bytes) { out[at + it] = (v shr (8 * it)).toByte() }
        text(0, "RIFF"); int(4, 36 + data, 4); text(8, "WAVE")
        text(12, "fmt "); int(16, 16, 4); int(20, 1, 2); int(22, 1, 2)
        int(24, RATE, 4); int(28, RATE * 2, 4); int(32, 2, 2); int(34, 16, 2)
        text(36, "data"); int(40, data, 4)
        pcm.forEachIndexed { i, s -> int(44 + i * 2, s.toInt(), 2) }
        return out
    }

    private fun buffer(seconds: Double) = FloatArray((seconds * RATE).roundToInt())

    /** Scales peak to [level] and fades the tail cleanly so no sound clicks at the end. */
    private fun toPcm(wave: FloatArray, level: Float = 0.8f): ShortArray {
        val peak = wave.maxOf { kotlin.math.abs(it) }.takeIf { it > 0f } ?: 1f
        val fade = min(wave.size, RATE / 160)
        return ShortArray(wave.size) { i ->
            val tail = if (i >= wave.size - fade) (wave.size - i).toFloat() / fade else 1f
            (wave[i] / peak * level * tail * Short.MAX_VALUE).roundToInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun freq(semitonesFromA4: Int) = 440.0 * 2.0.pow(semitonesFromA4 / 12.0)

    private fun bell(into: FloatArray, start: Double, hz: Double, seconds: Double, amp: Float, decay: Double = 6.5) {
        val from = (start * RATE).toInt()
        val n = min((seconds * RATE).toInt(), into.size - from)
        if (n <= 0) return
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val attack = min(1.0, t / 0.004)
            val env = attack * exp(-decay * t)
            val w = sin(2 * PI * hz * t) + 0.35 * sin(2 * PI * hz * 2.01 * t) * exp(-4 * t) + 0.14 * sin(2 * PI * hz * 3.98 * t) * exp(-9 * t)
            into[from + i] += (amp * env * w).toFloat()
        }
    }

    private val harmonics = DoubleArray(6) { 1 / (it + 1.0).pow(1.3) }

    private fun brass(into: FloatArray, start: Double, hz: Double, seconds: Double, amp: Float) {
        val from = (start * RATE).toInt()
        val n = min((seconds * RATE).toInt(), into.size - from)
        if (n <= 0) return
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val attack = min(1.0, t / 0.022)
            val release = min(1.0, (seconds - t) / 0.07)
            val env = attack * release * (0.86 + 0.14 * exp(-8 * t))
            phase += 2 * PI * hz * (1 + 0.004 * sin(2 * PI * 5.5 * t) * min(1.0, t / 0.2)) / RATE
            var w = 0.0
            for (h in 1..6) w += sin(phase * h) * harmonics[h - 1]
            into[from + i] += (amp * env * w).toFloat()
        }
    }

    /** Realistic die tumbling on wood: layered hollow wood body + crisp edge clacks. */
    private fun roll(seed: Int, rhythm: List<Double>): FloatArray {
        val out = buffer(0.35)
        val random = Random(seed)
        rhythm.forEachIndexed { k, at ->
            val from = (at * RATE).toInt()
            val bodyLow = 340.0 + random.nextDouble() * 140.0
            val bodyHigh = 780.0 + random.nextDouble() * 420.0
            val amp = 1.0 - k * 0.13
            val len = min(RATE / 26, out.size - from)
            for (i in 0 until len) {
                val t = i.toDouble() / RATE
                val click = (random.nextDouble() * 2 - 1) * exp(-290 * t)
                val wood = 0.55 * sin(2 * PI * bodyLow * t) * exp(-78 * t) + 0.42 * sin(2 * PI * bodyHigh * t) * exp(-120 * t)
                out[from + i] += (amp * (0.72 * click + wood)).toFloat()
            }
        }
        return out
    }

    /** Light tactile wooden tap; playback rate rises slightly along each move in SoundPlayer. */
    private fun hop(): FloatArray {
        val out = buffer(0.06)
        var phase = 0.0
        for (i in out.indices) {
            val t = i.toDouble() / RATE
            phase += 2 * PI * (980 - 2800 * t) / RATE
            val wood = sin(phase) * exp(-68 * t) + 0.35 * sin(2 * PI * 420 * t) * exp(-95 * t)
            out[i] = (wood * min(1.0, t / 0.002)).toFloat()
        }
        return out
    }

    /** A token enters play: two warm rising wooden marimba-like notes. */
    private fun enter(): FloatArray {
        val out = buffer(0.26)
        bell(out, 0.0, freq(3), 0.17, 0.8f, decay = 15.0)
        bell(out, 0.07, freq(10), 0.19, 1f, decay = 13.0)
        return out
    }

    /** Safe on a star: one clean clear chime. */
    private fun safe(): FloatArray {
        val out = buffer(0.36)
        bell(out, 0.0, freq(19), 0.36, 1f, decay = 10.0)
        return out
    }

    /**
     * Capture moment (Spec 18 §1b C): a short solid wooden knock on impact followed by a
     * quick descending run-home brush matching the captured token's sprint back to its yard.
     */
    private fun captureKnockAndRun(): FloatArray {
        val seconds = 0.58
        val out = buffer(seconds)
        val random = Random(13)
        // Impact knock.
        for (i in 0 until min((0.09 * RATE).toInt(), out.size)) {
            val t = i.toDouble() / RATE
            val snap = (random.nextDouble() * 2 - 1) * exp(-210 * t)
            val thump = sin(2 * PI * 210 * t) * exp(-48 * t) + 0.4 * sin(2 * PI * 640 * t) * exp(-95 * t)
            out[i] += (0.85 * snap + 0.9 * thump).toFloat()
        }
        // Quick descending patter matching the fast run home.
        var step = 0
        var at = 0.10
        while (at < seconds - 0.06) {
            val from = (at * RATE).toInt()
            val hz = (920.0 - step * 68.0).coerceAtLeast(310.0)
            val len = min((0.042 * RATE).toInt(), out.size - from)
            for (i in 0 until len) {
                val t = i.toDouble() / RATE
                out[from + i] += (0.48 * sin(2 * PI * hz * t) * exp(-78 * t) * min(1.0, t / 0.002)).toFloat()
            }
            at += 0.055
            step++
        }
        return out
    }

    /** Token reaches home: short bright rising arpeggio + soft sparkle. */
    private fun home(): FloatArray {
        val out = buffer(0.76)
        listOf(3, 7, 10, 15).forEachIndexed { k, note -> bell(out, k * 0.065, freq(note + 12), 0.52, 0.7f, decay = 6.2) }
        bell(out, 0.26, freq(34), 0.42, 0.26f, decay = 9.0)
        return out
    }

    /** Winner fanfare: short, bright, celebratory. */
    private fun win(): FloatArray {
        val out = buffer(MAX_SECONDS)
        val call = listOf(0.0 to -2, 0.11 to -2, 0.22 to -2, 0.33 to 3)
        for ((at, note) in call) brass(out, at, freq(note), 0.10, 0.5f)
        brass(out, 0.46, freq(7), 0.17, 0.5f)
        brass(out, 0.65, freq(10), 0.17, 0.5f)
        for (note in listOf(3, 7, 10, 15)) brass(out, 0.84, freq(note), 1.22, 0.32f)
        listOf(22, 27, 31, 34, 39, 43).forEachIndexed { k, note -> bell(out, 0.84 + k * 0.11, freq(note), 0.52, 0.14f, decay = 8.0) }
        return out
    }

    /** Gentle optional turn tone (off by default in Settings). */
    private fun yourTurn(): FloatArray {
        val out = buffer(0.24)
        bell(out, 0.0, freq(7), 0.24, 0.55f, decay = 13.0)
        return out
    }
}
