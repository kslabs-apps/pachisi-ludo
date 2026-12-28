package com.ks.ludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Whole games with every combination of rules, checked after every roll and move. */
class WholeGamesTest {
    private val everyRules = buildList {
        val both = listOf(true, false)
        for (mode in Mode.entries) for (out in Rules.startChoices) for (sixes in both) for (capture in both) for (carry in both) {
            add(Rules(mode, out, sixes, capture, carry))
        }
    }

    private fun check(before: GameState, step: Step) {
        val state = step.state
        assertEquals("the save gives the same game", state, SavedGame.read(SavedGame.write(state)))
        assertEquals(state.phase == Phase.MOVE, Ludo.legalMoves(state).isNotEmpty())
        assertEquals(state.phase == Phase.OVER, step.outcome == Outcome.OVER)
        assertEquals(step.move == null, before.players == state.players)
        if (step.outcome == Outcome.ROLL_AGAIN) {
            val move = checkNotNull(step.move) { "another roll without a move: $before" }
            assertTrue("another roll for nothing: $move", step.die == 6 || move.captured.isNotEmpty() || move.reachedHome)
        }
        if (step.outcome in listOf(Outcome.NEXT, Outcome.NO_MOVE, Outcome.THREE_SIXES)) {
            assertTrue("the turn did not pass: $before", state.turn != before.turn)
        }
        if (state.rules.threeSixes) assertTrue(state.sixes < 3)
        if (state.phase != Phase.OVER) {
            assertTrue(Ludo.stillPlays(state, state.turn))
            assertEquals(state.players.filter { it.isHome }.map { it.color }.toSet(), state.places.toSet())
        }
        if (state.rules.mode == Mode.TEAMS) return checkTeamSquare(state, step)
        // Never two opponents alone on one open square.
        val single = state.players.flatMap { p ->
            p.tokens.mapNotNull { Board.square(p.color, it) }.filter { it !in Board.safeSquares }
                .groupingBy { it }.eachCount().filterValues { it == 1 }.keys.map { it to p.color }
        }
        for ((square, colors) in single.groupBy({ it.first }, { it.second })) {
            val moved = step.move?.let { Board.square(it.color, it.path.last()) }
            if (square == moved) assertTrue("$square: $colors", colors.all { a -> colors.all { state.sameSide(a, it) } })
        }
    }

    /** Whoever comes to an open square stands there alone, or came as the first to two or more of the other team. */
    private fun checkTeamSquare(state: GameState, step: Step) {
        val move = step.move ?: return
        val square = Board.square(move.color, move.path.last())?.takeIf { it !in Board.safeSquares } ?: return
        val here = state.players.flatMap { p -> p.tokens.filter { Board.square(p.color, it) == square }.map { p.color } }
        val (own, others) = here.partition { state.sameSide(it, move.color) }
        assertTrue("$square: $here", others.isEmpty() || others.size >= 2 && own.size == 1)
    }

    private fun play(rules: Rules, seed: Int, choose: (GameState, Random) -> Int): GameState {
        val random = Random(seed)
        var state = Ludo.newGame(rules, rules.mode.colors.toSet())
        repeat(200_000) {
            val step = when (state.phase) {
                Phase.ROLL -> Ludo.roll(state, random.nextInt(1, 7))
                Phase.MOVE -> Ludo.move(state, choose(state, random))
                Phase.OVER -> return state
            }
            check(state, step)
            state = step.state
        }
        throw AssertionError("no end with $rules, seed $seed")
    }

    private fun assertOver(state: GameState) {
        assertEquals(Phase.OVER, state.phase)
        for (c in state.winners) assertTrue(state.player(c).isHome)
        assertEquals(if (state.rules.mode == Mode.TEAMS) 2 else 1, state.winners.size)
        if (state.rules.mode != Mode.TEAMS) assertEquals(state.rules.mode.colors.toSet(), state.places.toSet())
    }

    @Test fun `games between computers end, and the computer only makes legal moves`() {
        for (rules in everyRules) for (seed in 1..3) {
            assertOver(play(rules, seed) { state, _ ->
                Computer.choose(state).also { assertTrue("$it in $state", it in Ludo.legalMoves(state)) }
            })
        }
    }

    @Test fun `games with any legal moves end`() {
        for (rules in everyRules) for (seed in 1..3) {
            assertOver(play(rules, seed) { state, random -> Ludo.legalMoves(state).random(random) })
        }
    }

    @Test fun `the same seed plays the same game`() {
        val choose = { state: GameState, _: Random -> Computer.choose(state) }
        assertEquals(play(Rules(), 7, choose), play(Rules(), 7, choose))
    }

    @Test fun `the computer beats random moves clearly`() {
        val wins = (1..200).count { seed ->
            val end = play(Rules(Mode.TWO), seed) { state, random ->
                if (state.turn == LudoColor.YELLOW) Computer.choose(state) else Ludo.legalMoves(state).random(random)
            }
            end.winners == listOf(LudoColor.YELLOW)
        }
        assertTrue("$wins of 200", wins > 130)
    }

    @Test fun `a damaged or impossible save is refused`() {
        val good = SavedGame.write(Ludo.newGame(Rules()))
        assertNotNull(SavedGame.read(good))
        assertNull(SavedGame.read(null))
        assertNull(SavedGame.read(""))
        assertNull(SavedGame.read(good.replace("pachisi-ludo 1", "pachisi-ludo 2")))
        for (i in good.lines().indices.filter { good.lines()[it].isNotBlank() }) {
            assertNull("without line $i", SavedGame.read(good.lines().filterIndexed { at, _ -> at != i }.joinToString("\n")))
        }
        val bad = listOf(
            "mode=FOUR" to "mode=FIVE", "out=1" to "out=3", "threeSixes=true" to "threeSixes=1",
            "RED=HUMAN,0,0,-1" to "RED=HUMAN,0,99,-1", "RED=HUMAN,0,0,-1" to "RED=HUMAN,0,0",
            "RED=HUMAN,0" to "RED=ROBOT,0", "RED=HUMAN,0" to "RED=HUMAN,-1", "turn=RED" to "turn=PINK",
            "phase=ROLL" to "phase=MOVE", "phase=ROLL" to "phase=OVER", "die=0" to "die=9", "die=0" to "die=x",
            "sixes=0" to "sixes=3", "sixes=0" to "sixes=-1", "places=" to "places=RED", "places=" to "places=RED,RED",
        )
        for ((from, to) in bad) {
            assertTrue(from, from in good)
            assertNull(to, SavedGame.read(good.replace(from, to)))
        }
        // All its tokens home, so it has no turn.
        assertNull(SavedGame.read(good.replace("RED=HUMAN,0,0,-1,-1,-1", "RED=HUMAN,0,57,57,57,57").replace("places=", "places=RED")))
    }

    /** The text of version 1, kept as it was: a later version must still read it. */
    @Test fun `a game saved by version 1 still opens`() {
        val text = """
            pachisi-ludo 1
            mode=TEAMS
            out=1
            threeSixes=true
            captureToEnter=false
            carryOver=true
            autoMove=false
            RED=HUMAN,2,57,57,57,57
            GREEN=COMPUTER,0,14,-1,-1,-1
            YELLOW=HUMAN,1,50,53,-1,0
            BLUE=COMPUTER,0,0,0,9,-1
            turn=RED
            phase=MOVE
            die=6
            sixes=1
            places=RED
        """.trimIndent()
        val state = checkNotNull(SavedGame.read(text))
        assertEquals(LudoColor.YELLOW, state.movingColor)
        assertEquals(listOf(0, 2, 3), Ludo.legalMoves(state))
        assertEquals(text, SavedGame.write(state).trim())
    }
}
