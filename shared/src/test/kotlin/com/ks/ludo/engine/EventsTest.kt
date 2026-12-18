package com.ks.ludo.engine

import com.ks.ludo.engine.LudoColor.RED
import com.ks.ludo.engine.LudoColor.YELLOW
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sounds and effects follow what the rules did; these are read from steps, never made up. */
class EventsTest {
    /** Red is the person, Yellow the computer, unless [computers] says otherwise. */
    private fun game(turn: LudoColor, red: List<Int>, yellow: List<Int>, computers: Set<LudoColor> = setOf(YELLOW)): GameState {
        val new = Ludo.newGame(Rules(Mode.TWO), computers)
        val players = new.players.map { it.copy(tokens = if (it.color == RED) red else yellow) }
        return new.copy(players = players, turn = turn, places = players.filter { it.isHome }.map { it.color })
    }

    /** Rolls [die] and moves [token]; the events of the move. */
    private fun play(state: GameState, die: Int, token: Int): List<GameEvent> {
        val rolled = Ludo.roll(state, die)
        assertEquals(Outcome.CHOOSE, rolled.outcome)
        return GameEvents.of(rolled.state, Ludo.move(rolled.state, token))
    }

    @Test fun `a roll is a roll`() {
        val state = game(RED, listOf(10, -1, -1, -1), listOf(-1, -1, -1, -1))
        assertEquals(listOf(GameEvent.Rolled), GameEvents.of(state, Ludo.roll(state, 3)))
    }

    @Test fun `the person cuts the computer`() {
        // Red on square 40, Yellow 16 steps from its start (square 42).
        val events = play(game(RED, listOf(40, -1, -1, -1), listOf(16, -1, -1, -1)), 2, 0)
        assertEquals(listOf(GameEvent.Capture(RED, listOf(YELLOW), byHuman = true, ofHuman = false)), events)
    }

    @Test fun `the computer cuts the person`() {
        // Yellow on square 42, Red on square 45.
        val events = play(game(YELLOW, listOf(45, -1, -1, -1), listOf(16, -1, -1, -1)), 3, 0)
        assertEquals(listOf(GameEvent.Capture(YELLOW, listOf(RED), byHuman = false, ofHuman = true)), events)
    }

    @Test fun `two people, by and of a person`() {
        val events = play(game(RED, listOf(40, -1, -1, -1), listOf(16, -1, -1, -1), computers = emptySet()), 2, 0)
        assertEquals(listOf(GameEvent.Capture(RED, listOf(YELLOW), byHuman = true, ofHuman = true)), events)
    }

    @Test fun `no capture on a star and none without a token there`() {
        val star = play(game(RED, listOf(3, -1, -1, -1), listOf(-1, -1, -1, -1)), 5, 0)
        assertEquals(listOf(GameEvent.Safe(RED)), star)
        val plain = play(game(RED, listOf(40, -1, -1, -1), listOf(16, -1, -1, -1)), 1, 0)
        assertEquals(emptyList<GameEvent>(), plain)
    }

    @Test fun `a token comes out`() {
        val events = play(game(RED, listOf(-1, -1, -1, -1), listOf(-1, -1, -1, -1)), 6, 0)
        assertEquals(listOf(GameEvent.Entered(RED)), events)
    }

    @Test fun `a token home, the game goes on`() {
        val events = play(game(RED, listOf(54, -1, -1, -1), listOf(-1, -1, -1, -1)), 3, 0)
        assertEquals(listOf(GameEvent.Home(RED)), events)
    }

    @Test fun `the last token home wins`() {
        val events = play(game(RED, listOf(57, 57, 57, 55), listOf(0, -1, -1, -1)), 2, 3)
        assertEquals(listOf(GameEvent.Home(RED), GameEvent.Won(listOf(RED), human = true)), events)
    }

    @Test fun `the computer wins`() {
        val events = play(game(YELLOW, listOf(0, -1, -1, -1), listOf(57, 57, 57, 56)), 1, 3)
        assertTrue(events.last() == GameEvent.Won(listOf(YELLOW), human = false))
    }
}
