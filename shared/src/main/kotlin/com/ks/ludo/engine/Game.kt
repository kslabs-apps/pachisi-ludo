package com.ks.ludo.engine

/** Who sits where. Two players and teams sit in opposite corners. */
enum class Mode(val colors: List<LudoColor>) {
    TWO(listOf(LudoColor.RED, LudoColor.YELLOW)),
    THREE(listOf(LudoColor.RED, LudoColor.GREEN, LudoColor.YELLOW)),
    FOUR(LudoColor.entries),
    TEAMS(LudoColor.entries),
}

enum class PlayerKind { HUMAN, COMPUTER }

/** What is agreed before the first roll; it does not change during a game. */
data class Rules(
    val mode: Mode = Mode.FOUR,
    /** Tokens each colour has on its start square when the game begins: 0, 1, 2 or 4. */
    val tokensOut: Int = 1,
    /** A third six in a row is not played and ends the turn. */
    val threeSixes: Boolean = true,
    /** A colour may enter its home column only after it has captured a token; until then its tokens go round again. */
    val captureToEnter: Boolean = false,
    /** In a team game, a player whose own tokens are all home plays for the partner. */
    val partnerCarryOver: Boolean = true,
    /** The app plays a move by itself when there is only one. It changes no outcome. */
    val autoMove: Boolean = true,
) {
    init {
        require(tokensOut in startChoices) { "tokens out: $tokensOut" }
    }

    companion object {
        val startChoices: List<Int> = listOf(1, 0, 2, 4)
    }
}

data class Player(val color: LudoColor, val kind: PlayerKind, val tokens: List<Int>, val captures: Int = 0) {
    init {
        require(tokens.size == Board.TOKENS && tokens.all { it in Position.all }) { "tokens: $tokens" }
        require(captures >= 0) { "captures: $captures" }
    }

    val isHome: Boolean get() = tokens.all { it == Position.HOME }
    val homeCount: Int get() = tokens.count { it == Position.HOME }
}

enum class Phase { ROLL, MOVE, OVER }

/** A whole game at one moment: everything needed to save it and go on later. */
data class GameState(
    val rules: Rules,
    val players: List<Player>,
    val turn: LudoColor,
    val phase: Phase = Phase.ROLL,
    /** The last roll; in [Phase.MOVE] the one to play now. Null before the first. */
    val die: Int? = null,
    /** Sixes rolled in a row in this turn. */
    val sixes: Int = 0,
    /** Colours in the order they came home; at the end everyone's place. */
    val places: List<LudoColor> = emptyList(),
) {
    init {
        require(players.map { it.color } == rules.mode.colors) { "players do not fit ${rules.mode}" }
        require(turn in rules.mode.colors) { "turn: $turn" }
        require(die == null || die in 1..6) { "die: $die" }
        require(phase != Phase.MOVE || die != null) { "a move needs a roll" }
        require(sixes >= 0) { "sixes: $sixes" }
        require(places.toSet().size == places.size && places.all { it in rules.mode.colors }) { "places: $places" }
    }

    fun player(color: LudoColor): Player = players.first { it.color == color }

    fun sameSide(a: LudoColor, b: LudoColor): Boolean = a == b || rules.mode == Mode.TEAMS && a.partner == b

    /** The colour whose tokens this turn moves: the partner's once the player's own are home (carry-over). */
    val movingColor: LudoColor
        get() = if (player(turn).isHome && rules.mode == Mode.TEAMS && rules.partnerCarryOver) turn.partner else turn

    /** The winners once the game is over: one colour, or the two of a team. */
    val winners: List<LudoColor>
        get() = when {
            phase != Phase.OVER -> emptyList()
            rules.mode == Mode.TEAMS -> places.last().let { last -> rules.mode.colors.filter { sameSide(it, last) } }
            else -> places.take(1)
        }
}

data class Captured(val color: LudoColor, val token: Int, val position: Int)

data class Move(
    val color: LudoColor,
    val token: Int,
    /** Every position on the way, the first is where the token stood. */
    val path: List<Int>,
    val captured: List<Captured> = emptyList(),
) {
    val reachedHome: Boolean get() = path.last() == Position.HOME
}

enum class Outcome {
    /** The player has to choose a token. */
    CHOOSE,
    /** The same player rolls again: a six, a capture or a token home. */
    ROLL_AGAIN,
    /** The roll cannot be used; the next player rolls. */
    NO_MOVE,
    /** The third six in a row: not played; the next player rolls. */
    THREE_SIXES,
    /** The move is done; the next player rolls. */
    NEXT,
    OVER,
}

/** What one roll or one move did: the state after it and what to show. */
data class Step(val state: GameState, val player: LudoColor, val die: Int, val outcome: Outcome, val move: Move? = null)

/** The rules. Every function is pure: same state and same roll, same result. */
object Ludo {
    fun newGame(rules: Rules, computers: Set<LudoColor> = emptySet()): GameState {
        val tokens = List(Board.TOKENS) { if (it < rules.tokensOut) Position.FIRST else Position.YARD }
        val players = rules.mode.colors.map {
            Player(it, if (it in computers) PlayerKind.COMPUTER else PlayerKind.HUMAN, tokens)
        }
        return GameState(rules, players, turn = players.first().color)
    }

    /** The tokens of [GameState.movingColor] that can use the roll. Empty unless a move is due. */
    fun legalMoves(state: GameState): List<Int> {
        if (state.phase != Phase.MOVE) return emptyList()
        val player = state.player(state.movingColor)
        return player.tokens.indices.filter { path(state, player, it) != null }
    }

    /** The legal moves without repeats: tokens on the same position move alike. */
    fun distinctMoves(state: GameState): List<Int> {
        val tokens = state.player(state.movingColor).tokens
        return legalMoves(state).distinctBy { tokens[it] }
    }

    /** Where [token] of the moving colour would go with the current roll. */
    fun path(state: GameState, token: Int): List<Int>? = path(state, state.player(state.movingColor), token)

    private fun path(state: GameState, player: Player, token: Int): List<Int>? =
        state.die?.let { Board.path(player.tokens[token], it, !state.rules.captureToEnter || player.captures > 0) }

    fun roll(state: GameState, die: Int): Step {
        check(state.phase == Phase.ROLL) { "no roll is due" }
        require(die in 1..6) { "die: $die" }
        val player = state.turn
        val sixes = if (die == 6) state.sixes + 1 else 0
        val rolled = state.copy(die = die, sixes = sixes, phase = Phase.MOVE)
        return when {
            state.rules.threeSixes && sixes == 3 -> Step(nextTurn(rolled), player, die, Outcome.THREE_SIXES)
            legalMoves(rolled).isNotEmpty() -> Step(rolled, player, die, Outcome.CHOOSE)
            die == 6 -> Step(rolled.copy(phase = Phase.ROLL), player, die, Outcome.ROLL_AGAIN)
            else -> Step(nextTurn(rolled), player, die, Outcome.NO_MOVE)
        }
    }

    fun move(state: GameState, token: Int): Step {
        require(token in legalMoves(state)) { "token $token cannot move" }
        val player = state.turn
        val die = checkNotNull(state.die)
        val color = state.movingColor
        val path = checkNotNull(path(state, token))
        val captured = capturedAt(state, color, path.last())
        val move = Move(color, token, path, captured)

        val players = state.players.map { p ->
            val tokens = p.tokens.mapIndexed { i, position ->
                when {
                    p.color == color && i == token -> path.last()
                    captured.any { it.color == p.color && it.token == i } -> Position.YARD
                    else -> position
                }
            }
            p.copy(tokens = tokens, captures = p.captures + if (p.color == color) captured.size else 0)
        }
        var after = state.copy(players = players)
        if (after.player(color).isHome) after = after.copy(places = after.places + color)

        return when {
            isOver(after) -> Step(finish(after), player, die, Outcome.OVER, move)
            (die == 6 || captured.isNotEmpty() || move.reachedHome) && stillPlays(after, player) ->
                Step(after.copy(phase = Phase.ROLL), player, die, Outcome.ROLL_AGAIN, move)
            else -> Step(nextTurn(after), player, die, Outcome.NEXT, move)
        }
    }

    /**
     * The tokens a token of [color] sends back by landing on [position]. Nothing on a safe square,
     * never the own side, and never two or more tokens of one colour standing together.
     * In a team game two or more tokens of one team hold a square together, whatever their colours; they are all
     * sent back when a second token of the other team comes to that square.
     */
    private fun capturedAt(state: GameState, color: LudoColor, position: Int): List<Captured> {
        val square = Board.square(color, position)?.takeIf { it !in Board.safeSquares } ?: return emptyList()
        if (state.rules.mode == Mode.TEAMS) {
            val here = state.players.flatMap { p -> p.tokens.indices.filter { Board.square(p.color, p.tokens[it]) == square }.map { Captured(p.color, it, p.tokens[it]) } }
            val (own, others) = here.partition { state.sameSide(it.color, color) }
            return if (others.size < 2 || own.isNotEmpty()) others else emptyList()
        }
        return state.players.filterNot { state.sameSide(it.color, color) }.mapNotNull { p ->
            val here = p.tokens.indices.filter { Board.square(p.color, p.tokens[it]) == square }
            here.singleOrNull()?.let { Captured(p.color, it, p.tokens[it]) }
        }
    }

    /** Whether [color] still gets turns: it has tokens on the way, or carries on for its partner. */
    internal fun stillPlays(state: GameState, color: LudoColor): Boolean =
        !state.player(color).isHome ||
            state.rules.mode == Mode.TEAMS && state.rules.partnerCarryOver && !state.player(color.partner).isHome

    /** A team game ends when one team is home; any other when only one colour is left. */
    internal fun isOver(state: GameState): Boolean =
        if (state.rules.mode == Mode.TEAMS) {
            state.places.any { it.partner in state.places }
        } else {
            state.places.size >= state.players.size - 1
        }

    private fun finish(state: GameState): GameState {
        val places = if (state.rules.mode == Mode.TEAMS) state.places else state.places + (state.rules.mode.colors - state.places.toSet())
        return state.copy(phase = Phase.OVER, places = places)
    }

    private fun nextTurn(state: GameState): GameState {
        val colors = state.rules.mode.colors
        val from = colors.indexOf(state.turn)
        val next = (1..colors.size).map { colors[(from + it) % colors.size] }.first { stillPlays(state, it) }
        return state.copy(turn = next, phase = Phase.ROLL, sixes = 0)
    }
}
