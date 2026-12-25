package com.ks.ludo.sound

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SynthTest {
    @Test fun `every sound is short, not silent and never clips`() {
        var total = 0
        for (sound in Sound.entries) {
            val pcm = Synth.render(sound)
            assertTrue("$sound is empty", pcm.isNotEmpty())
            assertTrue("$sound is too long", pcm.size <= Synth.MAX_SECONDS * Synth.RATE)
            val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
            assertTrue("$sound is silent", peak > 8000)
            assertTrue("$sound clips", peak < Short.MAX_VALUE)
            // It ends quietly: no click at the end.
            assertTrue("$sound ends with a click", kotlin.math.abs(pcm.last().toInt()) < 400)
            total += pcm.size
        }
        // All of them together stay small: under 400 KB of samples.
        assertTrue("$total samples", total * 2 < 400_000)
    }

    @Test fun `the same every time`() {
        for (sound in Sound.entries) assertArrayEquals(Synth.render(sound), Synth.render(sound))
    }

    @Test fun `dice roll variants sound distinct`() {
        val rendered = Synth.rollVariants.map { Synth.render(it).toList() }.toSet()
        assertEquals(Synth.rollVariants.size, rendered.size)
    }

    @Test fun `a valid WAV header`() {
        val pcm = Synth.render(Sound.HOP)
        val wav = Synth.wav(pcm)
        assertEquals(44 + pcm.size * 2, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
        val rate = (wav[24].toInt() and 0xFF) or ((wav[25].toInt() and 0xFF) shl 8) or ((wav[26].toInt() and 0xFF) shl 16)
        assertEquals(Synth.RATE, rate)
    }
}
