package com.ks.ludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BoardTest {
    @Test fun `the track is 52 different cells, each beside the next, outside yards and home`() {
        val cells = Board.trackCells
        assertEquals(52, cells.toSet().size)
        assertEquals(52, cells.size)
        for (i in cells.indices) {
            val (a, b) = cells[i] to cells[(i + 1) % 52]
            // Around the corners of the middle the track steps diagonally.
            assertTrue("$a to $b", abs(a.column - b.column) <= 1 && abs(a.row - b.row) <= 1)
        }
        assertTrue(cells.none { it.column in 6..8 && it.row in 6..8 })
        assertTrue(cells.none { (it.column < 6 || it.column > 8) && (it.row < 6 || it.row > 8) })
    }

    @Test fun `each colour starts in front of its own yard`() {
        assertEquals(Cell(1, 6), Board.cell(LudoColor.RED, 0))
        assertEquals(Cell(8, 1), Board.cell(LudoColor.GREEN, 0))
        assertEquals(Cell(13, 8), Board.cell(LudoColor.YELLOW, 0))
        assertEquals(Cell(6, 13), Board.cell(LudoColor.BLUE, 0))
    }

    @Test fun `home columns are five cells off the track that lead to the middle`() {
        val columns = LudoColor.entries.flatMap { c -> (Position.COLUMN until Position.HOME).map { Board.cell(c, it) } }
        assertEquals(20, columns.toSet().size)
        assertTrue(columns.none { it in Board.trackCells })
        assertEquals(Cell(0, 7), Board.cell(LudoColor.RED, Position.ENTRANCE))
        assertEquals(Cell(1, 7), Board.cell(LudoColor.RED, Position.COLUMN))
        assertEquals(Cell(7, 1), Board.cell(LudoColor.GREEN, Position.COLUMN))
        assertEquals(Cell(13, 7), Board.cell(LudoColor.YELLOW, Position.COLUMN))
        assertEquals(Cell(7, 13), Board.cell(LudoColor.BLUE, Position.COLUMN))
        for (c in LudoColor.entries) assertEquals(Cell(7, 7), Board.cell(c, Position.HOME))
    }

    @Test fun `there are eight safe squares`() {
        assertEquals(setOf(0, 8, 13, 21, 26, 34, 39, 47), Board.safeSquares)
    }

    @Test fun `every position with every roll`() {
        for (position in Position.all) for (roll in 1..6) {
            val expected = when {
                position == Position.YARD -> if (roll == 6) Position.FIRST else null
                position == Position.HOME -> null
                position <= Position.ENTRANCE -> (position + roll).let { if (it <= Position.ENTRANCE) it else it + 1 }
                position == Position.LAP_END -> roll - 1
                else -> (position + roll).takeIf { it <= Position.HOME }
            }
            assertEquals("$position with $roll", expected, Board.destination(position, roll, true))
            // Not allowed in: the same on the track, but past the entrance it goes round again.
            val round = if (position in 0..51) (position + roll) % 52 else expected
            assertEquals("$position with $roll, not allowed in", round, Board.destination(position, roll, false))
            val path = Board.path(position, roll, true) ?: continue
            assertEquals(position, path.first())
            assertEquals(if (position == Position.YARD) 2 else roll + 1, path.size)
        }
    }

    @Test fun `home takes the exact roll`() {
        assertEquals(Position.HOME, Board.destination(Position.ENTRANCE, 6, true))
        assertEquals(Position.HOME, Board.destination(56, 1, true))
        assertNull(Board.destination(56, 2, true))
        assertNull(Board.destination(55, 3, true))
    }

    @Test fun `the same square seen by two colours`() {
        assertEquals(13, Board.square(LudoColor.RED, 13))
        assertEquals(13, Board.square(LudoColor.GREEN, 0))
        assertEquals(0, Board.square(LudoColor.BLUE, 13))
        assertNull(Board.square(LudoColor.RED, Position.YARD))
        assertNull(Board.square(LudoColor.RED, Position.COLUMN))
        assertNull(Board.square(LudoColor.RED, Position.HOME))
    }
}
