package com.ks.ludo.engine

/**
 * A game as text, `key=value` lines after a line with the format's version. Reading is strict: text that
 * is damaged, newer or not a possible game gives null, never an exception and never a broken game.
 */
object SavedGame {
    private const val HEADER = "pachisi-ludo 1"

    fun write(state: GameState): String = buildString {
        appendLine(HEADER)
        with(state.rules) {
            appendLine("mode=${mode.name}")
            appendLine("out=$tokensOut")
            appendLine("threeSixes=$threeSixes")
            appendLine("captureToEnter=$captureToEnter")
            appendLine("carryOver=$partnerCarryOver")
            appendLine("autoMove=$autoMove")
        }
        for (p in state.players) appendLine("${p.color.name}=${p.kind.name},${p.captures},${p.tokens.joinToString(",")}")
        appendLine("turn=${state.turn.name}")
        appendLine("phase=${state.phase.name}")
        appendLine("die=${state.die ?: 0}")
        appendLine("sixes=${state.sixes}")
        appendLine("places=${state.places.joinToString(",") { it.name }}")
    }

    fun read(text: String?): GameState? {
        val lines = text?.lines()?.filter { it.isNotBlank() } ?: return null
        if (lines.firstOrNull() != HEADER) return null
        return try {
            parse(lines.drop(1).associate { it.substringBefore('=') to it.substringAfter('=') }).takeIf(::isPossible)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun parse(values: Map<String, String>): GameState {
        fun value(key: String) = requireNotNull(values[key]) { "missing $key" }
        val rules = Rules(
            mode = Mode.valueOf(value("mode")),
            tokensOut = value("out").toInt(),
            threeSixes = value("threeSixes").toBooleanStrict(),
            captureToEnter = value("captureToEnter").toBooleanStrict(),
            partnerCarryOver = value("carryOver").toBooleanStrict(),
            autoMove = value("autoMove").toBooleanStrict(),
        )
        val players = rules.mode.colors.map { color ->
            val fields = value(color.name).split(',')
            require(fields.size == 2 + Board.TOKENS) { "player $color" }
            Player(color, PlayerKind.valueOf(fields[0]), fields.drop(2).map { it.toInt() }, fields[1].toInt())
        }
        return GameState(
            rules = rules,
            players = players,
            turn = LudoColor.valueOf(value("turn")),
            phase = Phase.valueOf(value("phase")),
            die = value("die").toInt().takeIf { it != 0 },
            sixes = value("sixes").toInt(),
            places = value("places").split(',').filter { it.isNotEmpty() }.map { LudoColor.valueOf(it) },
        )
    }

    /** Well-formed is not enough: a game nobody could be in would stop at the first turn. */
    private fun isPossible(state: GameState): Boolean {
        val home = state.players.filter { it.isHome }.map { it.color }.toSet()
        if (state.phase == Phase.OVER) {
            return Ludo.isOver(state) && home.isNotEmpty() && state.places.containsAll(home)
        }
        return state.places.toSet() == home &&
            !Ludo.isOver(state) &&
            Ludo.stillPlays(state, state.turn) &&
            (state.phase != Phase.MOVE || Ludo.legalMoves(state).isNotEmpty()) &&
            (!state.rules.threeSixes || state.sixes < 3)
    }
}
