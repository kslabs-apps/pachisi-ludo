package com.ks.ludo.sound

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** The game's sounds. Synthesized deterministically at start: zero shipped audio files. */
enum class Sound { ROLL, ROLL_2, ROLL_3, ROLL_4, HOP, ENTER, SAFE, HISS, HISS_2, HISS_3, KNOCK, HOME, HOME_2, HOME_3, CHIME, WIN, WIN_WOOD, YOUR_TURN }

/** How a capture, a token home and the win sound (owner, 2026-12-28): with a snake's hiss and fanfares, or calm wood. */
enum class SoundStyle(val capture: List<Sound>, val home: List<Sound>, val win: Sound) {
    LIVELY(listOf(Sound.HISS, Sound.HISS_2, Sound.HISS_3), listOf(Sound.HOME, Sound.HOME_2, Sound.HOME_3), Sound.WIN),
    WOOD(listOf(Sound.KNOCK), listOf(Sound.CHIME), Sound.WIN_WOOD),
}

/**
 * Generates crisp 16-bit mono PCM at [RATE]. Pure arithmetic, fixed seeds, and compact enough
 * that every sound together stays under 1.2 MB of samples.
 */
object Synth {
    const val RATE = 32_000

    /** The longest sound, in seconds; nothing is ever longer. */
    const val MAX_SECONDS = 4.2

    val rollVariants: List<Sound> = listOf(Sound.ROLL, Sound.ROLL_2, Sound.ROLL_3, Sound.ROLL_4)

    fun render(sound: Sound): ShortArray = toPcm(
        when (sound) {
            Sound.ROLL -> roll(seed = 7)
            Sound.ROLL_2 -> roll(seed = 19)
            Sound.ROLL_3 -> roll(seed = 31)
            Sound.ROLL_4 -> roll(seed = 47)
            Sound.HOP -> hop()
            Sound.ENTER -> enter()
            Sound.SAFE -> safe()
            Sound.HISS -> hiss(seconds = 0.85, flutter = 23.0, seed = 3)
            Sound.HISS_2 -> hiss(seconds = 1.0, flutter = 17.0, seed = 29)
            Sound.HISS_3 -> hiss(seconds = 0.75, flutter = 31.0, seed = 41, again = 0.3)
            Sound.KNOCK -> knock()
            Sound.HOME -> hurray(listOf(3, 7, 10, 15), seed = 51)
            Sound.HOME_2 -> hurray(listOf(10, 7, 10, 15), seed = 53)
            Sound.HOME_3 -> hurray(listOf(3, 10, 7, 19), seed = 57)
            Sound.CHIME -> chime()
            Sound.WIN -> fanfare()
            Sound.WIN_WOOD -> marimbaWin()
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
            val head = min(1f, i / 12f)
            (wave[i] / peak * level * tail * head * Short.MAX_VALUE).roundToInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun freq(semitonesFromA4: Int) = 440.0 * 2.0.pow(semitonesFromA4 / 12.0)

    /** One vibration of a struck thing: a sine that starts at zero and dies away. */
    private fun mode(into: FloatArray, start: Double, hz: Double, decay: Double, amp: Double, attack: Double = 0.0008) {
        val first = (start * RATE).toInt()
        val n = min((6.0 / decay * RATE).toInt(), into.size - first)
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            into[first + i] += (amp * min(1.0, t / attack) * exp(-decay * t) * sin(2 * PI * hz * t)).toFloat()
        }
    }

    /** The soft noise of the contact: white noise through a low-pass, with a short swell. */
    private fun touch(into: FloatArray, start: Double, seconds: Double, cutoff: Double, amp: Double, random: Random) {
        val first = (start * RATE).toInt()
        val k = 1 - exp(-2 * PI * cutoff / RATE)
        val n = min((seconds * RATE).toInt(), into.size - first)
        var low = 0.0
        for (i in 0 until n) {
            low += k * (random.nextDouble() * 2 - 1 - low)
            val left = 1 - i.toDouble() / n
            into[first + i] += (amp * min(1.0, i / 12.0) * left * left * low).toFloat()
        }
    }

    /** A small wooden thing hits a wooden board: the contact, its own vibrations, and the board under it. */
    private fun wood(into: FloatArray, at: Double, hz: Double, amp: Double, random: Random, board: Double = 1.0, ring: Double = 1.0) {
        touch(into, at, 0.006, 3500.0, 0.9 * amp, random)
        for ((ratio, strength, decay) in DIE_MODES) mode(into, at, hz * ratio * (0.97 + 0.06 * random.nextDouble()), decay / ring, amp * strength)
        mode(into, at, 185 + 30 * random.nextDouble(), 55.0, 0.8 * amp * board, 0.0015)
        mode(into, at, 410 + 40 * random.nextDouble(), 80.0, 0.35 * amp * board)
    }

    private val DIE_MODES = listOf(Triple(1.0, 1.0, 150.0), Triple(1.59, 0.7, 190.0), Triple(2.41, 0.45, 240.0), Triple(3.87, 0.25, 330.0))

    /** A bar of a marimba under a soft mallet: high vibrations that vanish fast over a warm note. */
    private fun note(into: FloatArray, at: Double, hz: Double, amp: Double, random: Random, decay: Double) {
        touch(into, at, 0.008, 1500.0, 0.35 * amp, random)
        mode(into, at, hz, decay, amp, 0.003)
        mode(into, at, hz * 3.93, decay * 4.5, 0.28 * amp, 0.002)
        mode(into, at, hz * 9.2, decay * 11, 0.08 * amp)
    }

    /** A thrown die: it bounces lower and quicker, then rocks to rest. */
    private fun roll(seed: Int): FloatArray {
        val out = buffer(0.45)
        val random = Random(seed)
        var at = 0.004
        var gap = 0.115 + 0.02 * random.nextDouble()
        var amp = 1.0
        while (gap > 0.022 && at < 0.34) {
            wood(out, at, 720 + 260 * random.nextDouble(), amp, random)
            at += gap
            gap *= 0.68 + 0.08 * random.nextDouble()
            amp *= 0.72
        }
        wood(out, at + 0.015, 900.0, 0.16, random, 0.6)
        wood(out, at + 0.045, 860.0, 0.09, random, 0.6)
        return out
    }

    /** One square further: a light tap; [SoundPlayer] plays it a little higher along a move. */
    private fun hop(): FloatArray = buffer(0.09).also { wood(it, 0.0, 620.0, 0.8, Random(3), 0.9) }

    /** A token comes out: set down, then two rising notes. */
    private fun enter(): FloatArray {
        val out = buffer(0.36)
        val random = Random(5)
        wood(out, 0.0, 560.0, 0.5, random)
        note(out, 0.03, freq(-2), 0.7, random, 14.0)
        note(out, 0.12, freq(5), 1.0, random, 13.0)
        return out
    }

    /** Safe on a star. */
    private fun safe(): FloatArray {
        val out = buffer(0.5)
        val random = Random(9)
        note(out, 0.0, freq(10), 0.8, random, 9.0)
        note(out, 0.085, freq(17), 1.0, random, 8.0)
        return out
    }

    /** A capture: a hard knock, then the token runs home, quicker and lower, and lands in its yard. */
    private fun knock(): FloatArray {
        val run = 0.72
        val out = buffer(0.1 + run + 0.12)
        val random = Random(13)
        wood(out, 0.0, 430.0, 1.3, random, 1.5, 1.4)
        wood(out, 0.012, 1150.0, 0.6, random, 0.0)
        var at = 0.11
        var gap = run * 0.15
        var step = 0
        while (at < 0.1 + run - 0.03) {
            wood(out, at, 900 * 0.92.pow(step++), 0.42, random, 0.3, 0.8)
            at += gap
            gap = max(0.032, gap * 0.87)
        }
        wood(out, 0.1 + run, 300.0, 0.7, random, 1.2)
        return out
    }

    /** A token is home: a rising chord. */
    private fun chime(): FloatArray {
        val out = buffer(0.8)
        val random = Random(17)
        listOf(-2, 2, 5, 10).forEachIndexed { k, tone -> note(out, k * 0.085, freq(tone), 0.8 + 0.07 * k, random, 7.0) }
        note(out, 0.34, freq(17), 0.5, random, 7.0)
        return out
    }

    /** The win: a call, a roll with two mallets, and the full chord. */
    private fun marimbaWin(): FloatArray {
        val out = buffer(2.1)
        val random = Random(21)
        for ((at, tone) in listOf(0.0 to -2, 0.14 to 2, 0.28 to 5, 0.42 to 10, 0.62 to 5, 0.76 to 10)) note(out, at, freq(tone), 0.9, random, 9.0)
        val chord = listOf(-2, 10, 5, 14)
        for (k in 0 until 12) note(out, 0.98 + k * 0.055, freq(chord[k % 4]), 0.42, random, 8.0)
        for (tone in listOf(-14, -2, 2, 5, 10)) note(out, 1.64, freq(tone), 0.6, random, 6.0)
        return out
    }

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

    /**
     * A snake's hiss, as in version 1.2 (the owner asked for it back): noise with its body high up (4 to 9 kHz),
     * swelling in, a slight flutter, then dying away. [again]: a second, shorter breath after this part of it.
     */
    private fun hiss(seconds: Double, flutter: Double, seed: Int, again: Double = 0.0): FloatArray {
        val out = buffer(seconds)
        val random = Random(seed)
        // Two first-order filters: a high-pass leaves the "s", a gentle low-pass takes the harshness off.
        var lastIn = 0.0
        var high = 0.0
        var low = 0.0
        for (i in out.indices) {
            val t = i.toDouble() / RATE
            val x = random.nextDouble() * 2 - 1
            high = 0.82 * (high + x - lastIn)
            lastIn = x
            low += 0.55 * (high - low)
            val split = seconds * again
            val swell = if (t < split) min(1.0, t / 0.05) * min(1.0, (split - t) / 0.06) else min(1.0, (t - split) / 0.09)
            val fade = min(1.0, (seconds - t) / 0.35)
            out[i] = (low * swell * fade * (0.82 + 0.18 * sin(2 * PI * flutter * t))).toFloat()
        }
        return out
    }

    /** Hands that clap at random moments between [from] and [to]: thick at first, then thinner. */
    private fun applause(into: FloatArray, from: Double, to: Double, claps: Int, amp: Double, random: Random) {
        repeat(claps) {
            val at = from + (to - from) * random.nextDouble().pow(1.4)
            val loud = amp * (0.35 + 0.65 * random.nextDouble()) * min(1.0, (at - from) / 0.15 + 0.3)
            touch(into, at, 0.018 + 0.012 * random.nextDouble(), 2200 + 2600 * random.nextDouble(), loud, random)
        }
    }

    /** A token is home, with cheer: a run of brass and bells up to a held chord, sparkle and a few hands clapping. */
    private fun hurray(call: List<Int>, seed: Int): FloatArray {
        val out = buffer(1.5)
        val random = Random(seed)
        call.dropLast(1).forEachIndexed { k, tone ->
            brass(out, k * 0.09, freq(tone), 0.085, 0.42f)
            bell(out, k * 0.09, freq(tone + 12), 0.4, 0.4f)
        }
        for (tone in listOf(3, 7, 10, call.last())) brass(out, 0.27, freq(tone), 0.6, 0.24f)
        listOf(27, 31, 34, 39, 43).forEachIndexed { k, tone -> bell(out, 0.3 + k * 0.06, freq(tone), 0.5, 0.16f, decay = 7.0) }
        applause(out, 0.3, 1.45, 70, 0.75, random)
        return out
    }

    /** The winner: the brass call of version 1.2, a second one higher, the full chord, bells over it and a crowd that claps. */
    private fun fanfare(): FloatArray {
        val out = buffer(MAX_SECONDS)
        val random = Random(61)
        for ((at, tone) in listOf(0.0 to -2, 0.12 to -2, 0.24 to -2, 0.36 to 3)) brass(out, at, freq(tone), 0.11, 0.5f)
        brass(out, 0.5, freq(7), 0.2, 0.5f)
        brass(out, 0.72, freq(10), 0.2, 0.5f)
        for (tone in listOf(3, 7, 10)) brass(out, 0.94, freq(tone), 0.42, 0.34f)
        for (tone in listOf(5, 9, 12)) brass(out, 1.4, freq(tone), 0.3, 0.34f)
        for (tone in listOf(-9, 3, 7, 10, 15)) brass(out, 1.74, freq(tone), 1.7, 0.3f)
        listOf(22, 27, 31, 34, 39, 34, 39, 43, 39, 43, 46, 51).forEachIndexed { k, tone -> bell(out, 1.74 + k * 0.11, freq(tone), 0.6, 0.12f, decay = 7.0) }
        applause(out, 0.95, 4.15, 420, 0.8, random)
        return out
    }

    /** One's own turn (off by default in Settings). */
    private fun yourTurn(): FloatArray = buffer(0.3).also { note(it, 0.0, freq(5), 0.6, Random(23), 13.0) }
}
