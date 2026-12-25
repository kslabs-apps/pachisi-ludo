package com.ks.ludo.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSpeedTest {
    @Test fun `twice as fast takes half the time`() {
        assertEquals(210, GameSpeed.NORMAL.of(210))
        assertEquals(140, GameSpeed.FAST.of(210))
        assertEquals(105, GameSpeed.FASTEST.of(210))
    }

    @Test fun `the button goes through all speeds and back to normal`() {
        assertEquals(GameSpeed.entries, generateSequence(GameSpeed.NORMAL) { it.next }.take(3).toList())
        assertEquals(GameSpeed.NORMAL, GameSpeed.FASTEST.next)
    }

    /** [com.ks.ludo.sound.SoundPlayer] plays nothing faster than 1.5 times. */
    @Test fun `sounds can keep up`() = assertTrue(GameSpeed.entries.all { it.soundRate in 1f..1.5f })
}
