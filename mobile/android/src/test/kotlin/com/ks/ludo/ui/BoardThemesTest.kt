package com.ks.ludo.ui

import com.ks.ludo.engine.LudoColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardThemesTest {
    @Test fun `Classic, the shaped boards and the 19 older ones are registered with unique ids`() {
        assertEquals(28, BoardThemes.all.size)
        assertEquals("each new structure once, the frame for the older ones", 19, BoardThemes.all.count { it.layout == BoardLayout.FRAME })
        assertEquals(BoardLayout.entries.toSet(), BoardThemes.all.map { it.layout }.toSet())
        assertTrue("Diwali stays (owner)", BoardThemes.all.any { it.id == "diwali" })
        val ids = BoardThemes.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(BoardThemes.CLASSIC, BoardThemes.all.first())
    }

    @Test fun `missing or broken theme id safely falls back to Classic`() {
        assertEquals(BoardThemes.CLASSIC, BoardThemes.byId(null))
        assertEquals(BoardThemes.CLASSIC, BoardThemes.byId(""))
        assertEquals(BoardThemes.CLASSIC, BoardThemes.byId("does_not_exist"))
        assertEquals(BoardThemes.WOOD, BoardThemes.byId("wood"))
        assertEquals(BoardThemes.byId("diwali").id, "diwali")
    }

    @Test fun `every board paired with every background resolves cleanly`() {
        for (board in BoardThemes.all) {
            for (bgMode in BoardBgMode.entries) {
                val resolved = BoardThemes.resolveBackground(board, bgMode)
                assertTrue("${board.id} + ${bgMode.id}", resolved.id.isNotBlank())
                assertTrue("${board.id} has non-transparent cell", board.colors.cell.alpha == 1f)
                assertNotEquals("${board.id} rim differs from cell", board.boardRim, board.colors.cell)
                // All 4 player colours remain distinct in every theme.
                val playerColors = LudoColor.entries.map { board.colors[it].fill }.toSet()
                assertEquals("${board.id} keeps 4 distinct colours", 4, playerColors.size)
            }
        }
    }

    @Test fun `stepping wraps cleanly across all entries`() {
        assertEquals(BoardThemes.all.last(), BoardThemes.step(BoardThemes.CLASSIC, -1))
        assertEquals(BoardThemes.CLASSIC, BoardThemes.step(BoardThemes.all.last(), +1))
        var cursor = BoardThemes.CLASSIC
        repeat(BoardThemes.all.size) { cursor = BoardThemes.step(cursor, +1) }
        assertEquals(BoardThemes.CLASSIC, cursor)
    }

    @Test fun `background mode parsing falls back to match board`() {
        assertEquals(BoardBgMode.MATCH_BOARD, BoardBgMode.fromId(null))
        assertEquals(BoardBgMode.MATCH_BOARD, BoardBgMode.fromId("unknown"))
        assertEquals(BoardBgMode.CLOTH, BoardBgMode.fromId("cloth"))
        assertEquals(BoardBgMode.WOOD, BoardBgMode.fromId("wood"))
    }

    @Test fun `every board has its own motif, and the background follows the choice`() {
        val framed = BoardThemes.all.filter { it.layout == BoardLayout.FRAME }
        assertEquals(framed.size, framed.map { it.motif }.toSet().size)
        for (board in BoardThemes.all) {
            assertEquals(board.backgroundMotif, BoardThemes.resolveBackground(board, BoardBgMode.MATCH_BOARD).pattern)
            assertEquals(BoardThemes.CLOTH.motif, BoardThemes.resolveBackground(board, BoardBgMode.CLOTH).pattern)
            assertEquals(BoardThemes.WOOD.motif, BoardThemes.resolveBackground(board, BoardBgMode.WOOD).pattern)
        }
    }
}
