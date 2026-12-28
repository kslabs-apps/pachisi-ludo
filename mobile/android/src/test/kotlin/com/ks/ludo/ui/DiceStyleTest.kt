package com.ks.ludo.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ks.ludo.engine.LudoColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiceStyleTest {
    @Test fun `Classic is the first die, and what is not known falls back to it`() {
        assertEquals(DiceLook.CLASSIC, DiceLook.entries.first())
        for (id in listOf(null, "", "cube")) assertEquals(DiceLook.CLASSIC, DiceLook.fromId(id))
        for (id in listOf(null, "", "mauve")) assertEquals(DiceColor.BOARD, DiceColor.fromId(id))
        for (look in DiceLook.entries) assertEquals(look, DiceLook.fromId(look.id))
        for (color in DiceColor.entries) assertEquals(color, DiceColor.fromId(color.id))
    }

    @Test fun `a flat die shows other numbers on its way and ends on the roll`() {
        for (pips in 1..6) {
            val seen = (0..100).map { flatFace(pips, it / 100f) }
            assertTrue(seen.all { it in 1..6 })
            assertTrue("numbers go by", seen.toSet().size >= 4)
            for (progress in listOf(0.8f, 0.9f, 1f)) assertEquals("lies still on the roll", pips, flatFace(pips, progress))
        }
    }

    @Test fun `the dots are seen on every die in every colour on every board`() {
        for (board in BoardThemes.all) for (color in DiceColor.entries) for (turn in LudoColor.entries) {
            val dye = color.on(board, turn)
            assertTrue("$color on ${board.id}", contrast(dye, dieInk(dye)) >= 2.8f)
            assertTrue("$color on paper, ${board.id}", contrast(onPaper(dye), Color.White) >= 3.6f)
            assertTrue("$color glowing, ${board.id}", contrast(glowing(dye), Color(0xFF14141C)) >= 4f)
        }
    }

    @Test fun `the player's colour follows the turn, a colour of its own does not`() {
        val board = BoardThemes.CLASSIC
        assertEquals(LudoColor.entries.map { board.colors[it].fill }, LudoColor.entries.map { DiceColor.PLAYER.on(board, it) })
        assertEquals(1, LudoColor.entries.map { DiceColor.PINK.on(board, it) }.toSet().size)
    }

    private fun contrast(a: Color, b: Color): Float {
        val (x, y) = a.luminance() to b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
}
