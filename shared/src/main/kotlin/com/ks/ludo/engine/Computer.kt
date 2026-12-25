package com.ks.ludo.engine

/**
 * The computer player. It tries every legal move with the real rules and keeps the one that leaves its
 * side best off. It sees only the board and the roll it has, never the next one.
 */
object Computer {
    /** The token to move; always one of [Ludo.legalMoves]. */
    fun choose(state: GameState): Int {
        val side = state.movingColor
        return Ludo.distinctMoves(state).maxBy { token ->
            val step = Ludo.move(state, token)
            value(step.state, side) + if (step.outcome == Outcome.ROLL_AGAIN) ANOTHER_ROLL else 0.0
        }
    }

    private fun value(state: GameState, side: LudoColor): Double = state.players.sumOf { player ->
        val own = state.sameSide(player.color, side)
        val worth = player.tokens.sumOf { worth(it) + if (own) -risk(state, player.color, it) + shelter(player.color, it) else 0.0 }
        val mayEnter = if (state.rules.captureToEnter && player.captures > 0) FIRST_CAPTURE else 0.0
        if (own) worth + mayEnter else -worth
    }

    /** How far a token has come. */
    private fun worth(position: Int): Double = when {
        position == Position.YARD -> 0.0
        position == Position.HOME -> 95.0
        Position.inColumn(position) -> 75.0 + (position - Position.COLUMN)
        else -> 12.0 + position
    }

    private fun shelter(color: LudoColor, position: Int): Double =
        if (Board.square(color, position) in Board.safeSquares) 6.0 else 0.0

    /** What a token can lose before its next turn: its way so far, for each way an opponent can reach it. */
    private fun risk(state: GameState, color: LudoColor, position: Int): Double {
        val square = Board.square(color, position) ?: return 0.0
        if (square in Board.safeSquares) return 0.0
        val here = state.players.flatMap { p -> p.tokens.filter { Board.square(p.color, it) == square }.map { p.color } }
        val (mates, others) = here.partition { state.sameSide(it, color) }
        // Two together are safe; in a team game only until one of the other team stands there and waits for its second.
        if (mates.size > 1 && (state.rules.mode != Mode.TEAMS || others.isEmpty())) return 0.0
        val hits = state.players.filterNot { state.sameSide(it.color, color) }.sumOf { enemy ->
            enemy.tokens.filter(Position::onTrack).sumOf { from ->
                (1..6).count { roll ->
                    val to = Board.destination(from, roll, !state.rules.captureToEnter || enemy.captures > 0)
                    to != null && Board.square(enemy.color, to) == square
                }
            }
        }
        return worth(position) * minOf(hits, 6) / 6.0
    }

    private const val ANOTHER_ROLL = 8.0
    private const val FIRST_CAPTURE = 25.0
}
