package com.ks.ludo.sound

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** The game's sounds. Each is made from plain waves and noise once at start: no sound files ship with the app. */
enum class Sound { ROLL, HOP, ENTER, SAFE, HISS, HOME, WIN }

/**
 * Makes the PCM of each [Sound]: 16-bit mono at [RATE]. Pure arithmetic, the same every time (the noise has
 * a fixed seed), and short: all of them together are about 4 seconds.
 */
object Synth {
    const val RATE = 32_000

    /** The longest sound, in seconds; nothing is ever longer. */
    const val MAX_SECONDS = 2.6

    fun render(sound: Sound): ShortArray = toPcm(
        when (sound) {
            Sound.ROLL -> roll()
            Sound.HOP -> hop()
            Sound.ENTER -> enter()
            Sound.SAFE -> safe()
            Sound.HISS -> hiss()
            Sound.HOME -> home()
            Sound.WIN -> win()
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

    /** Never above full scale: the peak is scaled to [level], then a short fade-out ends it without a click. */
    private fun toPcm(wave: FloatArray, level: Float = 0.8f): ShortArray {
        val peak = wave.maxOf { kotlin.math.abs(it) }.takeIf { it > 0f } ?: 1f
        val fade = min(wave.size, RATE / 200)
        return ShortArray(wave.size) { i ->
            val tail = if (i >= wave.size - fade) (wave.size - i).toFloat() / fade else 1f
            (wave[i] / peak * level * tail * Short.MAX_VALUE).roundToInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun freq(semitonesFromA4: Int) = 440.0 * 2.0.pow(semitonesFromA4 / 12.0)

    /** A bell-like note: a sine with a few inharmonic partials and a quick decay. */
    private fun bell(into: FloatArray, start: Double, hz: Double, seconds: Double, amp: Float, decay: Double = 6.0) {
        val from = (start * RATE).toInt()
        val n = min((seconds * RATE).toInt(), into.size - from)
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val attack = min(1.0, t / 0.004)
            val env = attack * exp(-decay * t)
            val w = sin(2 * PI * hz * t) + 0.35 * sin(2 * PI * hz * 2.01 * t) * exp(-4 * t) + 0.15 * sin(2 * PI * hz * 3.98 * t) * exp(-9 * t)
            into[from + i] += (amp * env * w).toFloat()
        }
    }

    private val harmonics = DoubleArray(6) { 1 / (it + 1.0).pow(1.3) }

    /** A bright brass-like note: harmonics falling off, a little vibrato, a firm attack and release. */
    private fun brass(into: FloatArray, start: Double, hz: Double, seconds: Double, amp: Float) {
        val from = (start * RATE).toInt()
        val n = min((seconds * RATE).toInt(), into.size - from)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val attack = min(1.0, t / 0.025)
            val release = min(1.0, (seconds - t) / 0.08)
            val env = attack * release * (0.85 + 0.15 * exp(-8 * t))
            phase += 2 * PI * hz * (1 + 0.004 * sin(2 * PI * 5.5 * t) * min(1.0, t / 0.2)) / RATE
            var w = 0.0
            for (h in 1..6) w += sin(phase * h) * harmonics[h - 1]
            into[from + i] += (amp * env * w).toFloat()
        }
    }

    /** Dice tumbling on a board: a few short knocks, each a click of noise with a woody body. */
    private fun roll(): FloatArray {
        val out = buffer(0.38)
        val random = Random(7)
        val hits = listOf(0.0, 0.07, 0.13, 0.2, 0.26, 0.31)
        hits.forEachIndexed { k, at ->
            val from = (at * RATE).toInt()
            val body = 700.0 + random.nextDouble() * 500
            val amp = 1.0 - k * 0.12
            for (i in 0 until min(RATE / 30, out.size - from)) {
                val t = i.toDouble() / RATE
                val noise = random.nextDouble() * 2 - 1
                out[from + i] += (amp * (noise * exp(-260 * t) + 0.6 * sin(2 * PI * body * t) * exp(-90 * t))).toFloat()
            }
        }
        return out
    }

    /** One step of a token: a soft, short wooden "tok" that falls a little in pitch. */
    private fun hop(): FloatArray {
        val out = buffer(0.06)
        var phase = 0.0
        for (i in out.indices) {
            val t = i.toDouble() / RATE
            phase += 2 * PI * (1100 - 3000 * t) / RATE
            out[i] = (sin(phase) * exp(-70 * t) * min(1.0, t / 0.002)).toFloat()
        }
        return out
    }

    /** A token comes out: two quick rising notes. */
    private fun enter(): FloatArray {
        val out = buffer(0.32)
        bell(out, 0.0, freq(3), 0.2, 0.8f, decay = 14.0)
        bell(out, 0.08, freq(10), 0.24, 1f, decay = 12.0)
        return out
    }

    /** Safe on a star: one clear, soft bell. */
    private fun safe(): FloatArray {
        val out = buffer(0.45)
        bell(out, 0.0, freq(19), 0.45, 1f, decay = 9.0)
        return out
    }

    /** A snake's hiss: noise with its body high up (4 to 9 kHz), swelling in, a slight flutter, then dying away. */
    private fun hiss(): FloatArray {
        val seconds = 0.85
        val out = buffer(seconds)
        val random = Random(3)
        // Two first-order filters: a high-pass leaves the "s", a gentle low-pass takes the harshness off.
        var lastIn = 0.0
        var high = 0.0
        var low = 0.0
        val a = 0.55
        for (i in out.indices) {
            val t = i.toDouble() / RATE
            val x = random.nextDouble() * 2 - 1
            high = 0.82 * (high + x - lastIn)
            lastIn = x
            low += a * (high - low)
            val swell = min(1.0, t / 0.09)
            val fade = min(1.0, (seconds - t) / 0.35)
            val flutter = 0.82 + 0.18 * sin(2 * PI * 23 * t)
            out[i] = (low * swell * fade * flutter).toFloat()
        }
        return out
    }

    /** A token home: a quick rising major arpeggio of bells and a high sparkle. */
    private fun home(): FloatArray {
        val out = buffer(1.0)
        listOf(3, 7, 10, 15).forEachIndexed { k, note -> bell(out, k * 0.075, freq(note + 12), 0.7, 0.7f, decay = 5.0) }
        bell(out, 0.3, freq(34), 0.5, 0.25f, decay = 8.0)
        return out
    }

    /** The winner's fanfare: a brass call, a held major chord, and bells shimmering over it. */
    private fun win(): FloatArray {
        val out = buffer(MAX_SECONDS)
        // G4 G4 G4 C5 ... E5 G5, then the chord.
        val call = listOf(0.0 to -2, 0.12 to -2, 0.24 to -2, 0.36 to 3)
        for ((at, note) in call) brass(out, at, freq(note), 0.11, 0.5f)
        brass(out, 0.5, freq(7), 0.2, 0.5f)
        brass(out, 0.72, freq(10), 0.2, 0.5f)
        for (note in listOf(3, 7, 10, 15)) brass(out, 0.94, freq(note), 1.55, 0.32f)
        listOf(22, 27, 31, 34, 39, 34, 39, 43).forEachIndexed { k, note -> bell(out, 0.94 + k * 0.11, freq(note), 0.6, 0.12f, decay = 7.0) }
        return out
    }
}
