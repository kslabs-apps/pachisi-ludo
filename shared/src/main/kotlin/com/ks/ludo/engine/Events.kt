package com.ks.ludo.engine

/**
 * What a roll or a move did that the app plays a sound or an effect for. Read from a [Step] the rules have
 * already made: nothing here changes a rule or a result.
 */
sealed interface GameEvent {
    /** The die was thrown. */
    data object Rolled : GameEvent

    /** A token came out of the yard onto its start square. */
    data class Entered(val color: LudoColor) : GameEvent

    /** A token stopped on a safe square (a start square or a star). */
    data class Safe(val color: LudoColor) : GameEvent

    /** A token of [by] sent tokens of [of] back to the yard. */
    data class Capture(val by: LudoColor, val of: List<LudoColor>, val byHuman: Boolean, val ofHuman: Boolean) : GameEvent

    /** A token of [color] reached home. */
    data class Home(val color: LudoColor) : GameEvent

    /** The game is over: one colour or a team won. [human] when a person is among them. */
    data class Won(val winners: List<LudoColor>, val human: Boolean) : GameEvent
}

object GameEvents {
    /**
     * The events of [step], in the order they happen; [before] is the state the step started from (who is
     * a person and who the computer does not change during a game).
     */
    fun of(before: GameState, step: Step): List<GameEvent> {
        val move = step.move ?: return listOf(GameEvent.Rolled)
        val human = { color: LudoColor -> before.player(color).kind == PlayerKind.HUMAN }
        val end = move.path.last()
        return buildList {
            if (move.path.first() == Position.YARD) add(GameEvent.Entered(move.color))
            if (move.captured.isNotEmpty()) {
                val of = move.captured.map { it.color }.distinct()
                // A team mate's move is still the turn of the player who rolled.
                val by = human(move.color) || human(step.player)
                add(GameEvent.Capture(move.color, of, byHuman = by, ofHuman = of.any(human)))
            } else if (Board.square(move.color, end)?.let { it in Board.safeSquares } == true && move.path.first() != Position.YARD) {
                add(GameEvent.Safe(move.color))
            }
            if (move.reachedHome) add(GameEvent.Home(move.color))
            if (step.outcome == Outcome.OVER) {
                val winners = step.state.winners
                add(GameEvent.Won(winners, winners.any(human)))
            }
        }
    }
}
