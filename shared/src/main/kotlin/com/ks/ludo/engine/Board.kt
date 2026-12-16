package com.ks.ludo.engine

/** The four colours in turn order, clockwise from the top left corner of the board. */
enum class LudoColor {
    RED, GREEN, YELLOW, BLUE;

    /** Where a token of this colour enters the track. */
    val startSquare: Int get() = ordinal * 13

    /** The colour in the opposite corner: the partner in a team game. */
    val partner: LudoColor get() = entries[(ordinal + 2) % 4]
}

/** A cell of the 15 x 15 board. */
data class Cell(val column: Int, val row: Int)

/**
 * Where a token is, seen from its own colour:
 * [YARD], then the track from its start square ([FIRST] to [LAP_END]), then the five cells of its home
 * column ([COLUMN] to 56), then [HOME]. A token turns into its home column after [ENTRANCE];
 * only a token that has to go round again (see [Rules.captureToEnter]) ever stands on [LAP_END].
 */
object Position {
    const val YARD = -1
    const val FIRST = 0
    const val ENTRANCE = 50
    const val LAP_END = 51
    const val COLUMN = 52
    const val HOME = 57

    val all: IntRange = YARD..HOME

    fun onTrack(position: Int): Boolean = position in FIRST..LAP_END
    fun inColumn(position: Int): Boolean = position in COLUMN until HOME
}

/** The shape of the board: 52 shared squares, eight of them safe, and a home column for each colour. */
object Board {
    const val SIZE = 15
    const val SQUARES = 52
    const val TOKENS = 4

    /** The four start squares and the four stars, eight squares after each start. */
    val safeSquares: Set<Int> = LudoColor.entries.flatMap { listOf(it.startSquare, it.startSquare + 8) }.toSet()

    /** The track square under a token of [color], or null in the yard, the home column and home. */
    fun square(color: LudoColor, position: Int): Int? =
        if (Position.onTrack(position)) (color.startSquare + position) % SQUARES else null

    /** Where [roll] takes a token, or null when it cannot use that roll. */
    fun destination(position: Int, roll: Int, mayEnterColumn: Boolean): Int? = path(position, roll, mayEnterColumn)?.last()

    /** Every position a token passes with [roll], its own first; null when it cannot use that roll. */
    fun path(position: Int, roll: Int, mayEnterColumn: Boolean): List<Int>? {
        if (position == Position.YARD) return if (roll == 6) listOf(Position.YARD, Position.FIRST) else null
        val path = mutableListOf(position)
        repeat(roll) {
            val here = path.last()
            path += when {
                here == Position.HOME -> return null
                here == Position.ENTRANCE -> if (mayEnterColumn) Position.COLUMN else Position.LAP_END
                here == Position.LAP_END -> Position.FIRST
                else -> here + 1
            }
        }
        return path
    }

    private val redCells: List<Cell> = buildList {
        for (c in 1..5) add(Cell(c, 6))
        for (r in 5 downTo 0) add(Cell(6, r))
        add(Cell(7, 0))
    }

    /** The cell of each track square, in order from Red's start square. */
    val trackCells: List<Cell> = buildList {
        // Twelve cells from one start square and the corner cell before the next: a quarter, turned four times.
        var quarter = redCells + Cell(8, 0)
        repeat(4) {
            addAll(quarter)
            quarter = quarter.map(::turn)
        }
    }

    /** The cell of a token of [color] outside the yard; home is the middle of the board. */
    fun cell(color: LudoColor, position: Int): Cell {
        require(position != Position.YARD) { "a token in the yard has no cell" }
        square(color, position)?.let { return trackCells[it] }
        var cell = Cell(1 + position - Position.COLUMN, 7)
        repeat(color.ordinal) { cell = turn(cell) }
        return if (position == Position.HOME) Cell(7, 7) else cell
    }

    /** A quarter turn clockwise around the middle of the board. */
    private fun turn(cell: Cell): Cell = Cell(SIZE - 1 - cell.row, cell.column)
}
