package com.ks.ludo.engine

import com.ks.ludo.engine.LudoColor.BLUE
import com.ks.ludo.engine.LudoColor.GREEN
import com.ks.ludo.engine.LudoColor.RED
import com.ks.ludo.engine.LudoColor.YELLOW
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private const val Y = Position.YARD
private const val H = Position.HOME

class LudoTest {
    private fun game(
        rules: Rules = Rules(),
        turn: LudoColor = RED,
        captures: Map<LudoColor, Int> = emptyMap(),
        vararg tokens: Pair<LudoColor, List<Int>>,
    ): GameState {
        val given = tokens.toMap()
        val new = Ludo.newGame(rules.copy(tokensOut = 0))
        val players = new.players.map { it.copy(tokens = given[it.color] ?: it.tokens, captures = captures[it.color] ?: 0) }
        return new.copy(rules = rules, players = players, turn = turn, places = players.filter { it.isHome }.map { it.color })
    }

    private fun GameState.tokens(color: LudoColor) = player(color).tokens

    // ---- setup

    @Test fun `seats of every mode`() {
        assertEquals(listOf(RED, YELLOW), Ludo.newGame(Rules(Mode.TWO)).players.map { it.color })
        assertEquals(listOf(RED, GREEN, YELLOW), Ludo.newGame(Rules(Mode.THREE)).players.map { it.color })
        assertEquals(LudoColor.entries, Ludo.newGame(Rules(Mode.FOUR)).players.map { it.color })
        assertEquals(LudoColor.entries, Ludo.newGame(Rules(Mode.TEAMS)).players.map { it.color })
        assertEquals(YELLOW, RED.partner)
        assertEquals(BLUE, GREEN.partner)
    }

    @Test fun `one token is out unless chosen otherwise`() {
        assertEquals(listOf(0, Y, Y, Y), Ludo.newGame(Rules()).tokens(RED))
        for (out in Rules.startChoices) {
            for (p in Ludo.newGame(Rules(tokensOut = out)).players) assertEquals(out, p.tokens.count { it == 0 })
        }
        assertThrows(IllegalArgumentException::class.java) { Rules(tokensOut = 3) }
    }

    @Test fun `computers sit where they are put`() {
        val kinds = Ludo.newGame(Rules(), setOf(GREEN, BLUE)).players.map { it.kind }
        assertEquals(listOf(PlayerKind.HUMAN, PlayerKind.COMPUTER, PlayerKind.HUMAN, PlayerKind.COMPUTER), kinds)
    }

    // ---- rolling and turns

    @Test fun `only a six leaves the yard`() {
        for (die in 1..5) {
            val step = Ludo.roll(game(), die)
            assertEquals(Outcome.NO_MOVE, step.outcome)
            assertEquals(GREEN, step.state.turn)
            assertEquals(Phase.ROLL, step.state.phase)
        }
        val six = Ludo.roll(game(), 6)
        assertEquals(Outcome.CHOOSE, six.outcome)
        assertEquals(listOf(0, 1, 2, 3), Ludo.legalMoves(six.state))
        assertEquals("four alike", listOf(0), Ludo.distinctMoves(six.state))
        val out = Ludo.move(six.state, 2)
        assertEquals(listOf(Y, Y, 0, Y), out.state.tokens(RED))
        assertEquals(Outcome.ROLL_AGAIN, out.outcome)
        assertEquals(RED, out.state.turn)
    }

    @Test fun `turns go round clockwise and skip empty seats`() {
        fun order(mode: Mode): List<LudoColor> {
            var state = game(Rules(mode))
            return List(5) { state.turn.also { state = Ludo.roll(state, 1).state } }
        }
        assertEquals(listOf(RED, YELLOW, RED, YELLOW, RED), order(Mode.TWO))
        assertEquals(listOf(RED, GREEN, YELLOW, RED, GREEN), order(Mode.THREE))
        assertEquals(listOf(RED, GREEN, YELLOW, BLUE, RED), order(Mode.FOUR))
        assertEquals(listOf(RED, GREEN, YELLOW, BLUE, RED), order(Mode.TEAMS))
    }

    @Test fun `a plain move ends the turn, a six rolls again`() {
        for (die in 1..6) {
            val step = Ludo.move(Ludo.roll(game(tokens = arrayOf(RED to listOf(10, Y, Y, Y))), die).state, 0)
            assertEquals(10 + die, step.state.tokens(RED)[0])
            assertEquals(if (die == 6) RED else GREEN, step.state.turn)
        }
    }

    // issue: LD-011
    @Test fun `a six nobody can use ends the turn, also after a six that was played`() {
        val step = Ludo.roll(game(tokens = arrayOf(RED to listOf(55, 54, 56, 53))), 6)
        assertEquals(Outcome.NO_MOVE, step.outcome)
        assertEquals(GREEN, step.state.turn)
        assertEquals(Phase.ROLL, step.state.phase)
        assertEquals(0, step.state.sixes)

        val played = Ludo.move(Ludo.roll(game(tokens = arrayOf(RED to listOf(48, 54, 57, 57))), 6).state, 0)
        assertEquals(Outcome.ROLL_AGAIN, played.outcome)
        assertEquals(Outcome.NO_MOVE, Ludo.roll(played.state, 6).outcome)
    }

    @Test fun `the third six in a row is not played`() {
        var state = game(tokens = arrayOf(RED to listOf(0, Y, Y, Y)))
        repeat(2) { state = Ludo.move(Ludo.roll(state, 6).state, 0).state }
        val third = Ludo.roll(state, 6)
        assertEquals(Outcome.THREE_SIXES, third.outcome)
        assertEquals(GREEN, third.state.turn)
        assertEquals("the first two sixes stand", 12, third.state.tokens(RED)[0])
        assertEquals(0, third.state.sixes)
    }

    @Test fun `without that rule sixes go on`() {
        var state = game(Rules(threeSixes = false), tokens = arrayOf(RED to listOf(0, Y, Y, Y)))
        repeat(5) { state = Ludo.move(Ludo.roll(state, 6).state, 0).state }
        assertEquals(30, state.tokens(RED)[0])
        assertEquals(RED, state.turn)
    }

    @Test fun `another number between sixes starts the count again`() {
        // 6, then a capture with 2 (another roll), then 6 and 6: never three in a row.
        var state = game(tokens = arrayOf(RED to listOf(1, Y, Y, Y), GREEN to listOf(48, Y, Y, Y)))
        state = Ludo.move(Ludo.roll(state, 6).state, 0).state
        val capture = Ludo.move(Ludo.roll(state, 2).state, 0)
        assertEquals(Outcome.ROLL_AGAIN, capture.outcome)
        assertEquals(0, capture.state.sixes)
        state = capture.state
        repeat(2) { state = Ludo.roll(state, 6).also { assertEquals(Outcome.CHOOSE, it.outcome) }.state.let { Ludo.move(it, 0).state } }
        assertEquals(Outcome.THREE_SIXES, Ludo.roll(state, 6).outcome)
    }

    @Test fun `rolls and moves out of turn are refused`() {
        val due = Ludo.roll(game(), 6).state
        assertThrows(IllegalStateException::class.java) { Ludo.roll(due, 3) }
        assertThrows(IllegalArgumentException::class.java) { Ludo.move(game(), 0) }
        assertThrows(IllegalArgumentException::class.java) { Ludo.roll(game(), 7) }
        val one = Ludo.roll(game(tokens = arrayOf(RED to listOf(3, Y, Y, Y))), 2).state
        assertThrows(IllegalArgumentException::class.java) { Ludo.move(one, 1) }
    }

    // ---- captures and safe squares

    @Test fun `every colour captures every other on every open square and none on a safe one`() {
        for (hunter in LudoColor.entries) for (prey in LudoColor.entries) for (landing in 1..Position.ENTRANCE) {
            if (hunter == prey) continue
            val square = checkNotNull(Board.square(hunter, landing))
            val preyAt = Math.floorMod(square - prey.startSquare, 52).takeIf { it <= Position.ENTRANCE } ?: continue
            val before = game(turn = hunter, tokens = arrayOf(hunter to listOf(landing - 1, Y, Y, Y), prey to listOf(Y, preyAt, Y, Y)))
            val step = Ludo.move(Ludo.roll(before, 1).state, 0)
            if (square in Board.safeSquares) {
                assertEquals(preyAt, step.state.tokens(prey)[1])
                assertEquals(Outcome.NEXT, step.outcome)
            } else {
                assertEquals(Y, step.state.tokens(prey)[1])
                assertEquals(1, step.state.player(hunter).captures)
                assertEquals(listOf(Captured(prey, 1, preyAt)), step.move?.captured)
                assertEquals("a capture rolls again", Outcome.ROLL_AGAIN, step.outcome)
                assertEquals(hunter, step.state.turn)
            }
        }
    }

    @Test fun `passing over a token captures nothing`() {
        val before = game(tokens = arrayOf(RED to listOf(1, Y, Y, Y), GREEN to listOf(42, Y, Y, Y)))
        assertEquals(3, Board.square(GREEN, 42))
        val step = Ludo.move(Ludo.roll(before, 4).state, 0)
        assertEquals(42, step.state.tokens(GREEN)[0])
        assertEquals(Outcome.NEXT, step.outcome)
    }

    @Test fun `two tokens of one colour together are safe but no wall`() {
        val before = game(tokens = arrayOf(RED to listOf(1, Y, Y, Y), GREEN to listOf(42, 42, Y, Y)))
        val onto = Ludo.move(Ludo.roll(before, 2).state, 0)
        assertEquals(listOf(42, 42, Y, Y), onto.state.tokens(GREEN))
        assertEquals(3, onto.state.tokens(RED)[0])
        assertEquals(Outcome.NEXT, onto.outcome)
        assertEquals(5, Ludo.move(Ludo.roll(before, 4).state, 0).state.tokens(RED)[0])
    }

    @Test fun `two single tokens of different colours on one square are both captured`() {
        val before = game(tokens = arrayOf(RED to listOf(1, Y, Y, Y), GREEN to listOf(42, Y, Y, Y), BLUE to listOf(16, Y, Y, Y)))
        assertEquals(3, Board.square(BLUE, 16))
        val step = Ludo.move(Ludo.roll(before, 2).state, 0)
        assertEquals(2, step.move?.captured?.size)
        assertEquals(2, step.state.player(RED).captures)
    }

    @Test fun `home columns never touch another colour`() {
        val before = game(tokens = arrayOf(RED to listOf(52, Y, Y, Y), GREEN to listOf(53, Y, Y, Y), BLUE to listOf(53, 12, Y, Y)))
        val step = Ludo.move(Ludo.roll(before, 1).state, 0)
        assertTrue(step.move!!.captured.isEmpty())
    }

    @Test fun `team partners never capture each other`() {
        val tokens = arrayOf(RED to listOf(1, Y, Y, Y), YELLOW to listOf(29, Y, Y, Y))
        assertEquals(3, Board.square(YELLOW, 29))
        val team = Ludo.move(Ludo.roll(game(Rules(Mode.TEAMS), tokens = tokens), 2).state, 0)
        assertEquals(29, team.state.tokens(YELLOW)[0])
        val alone = Ludo.move(Ludo.roll(game(Rules(Mode.FOUR), tokens = tokens), 2).state, 0)
        assertEquals(Y, alone.state.tokens(YELLOW)[0])
    }

    /** Red and Yellow, or two of Red, stand on square 3; Green comes there from square 1 and Blue from square 2. */
    @Test fun `in teams one token cannot send two back, but the second one of its team does`() {
        val pairs = listOf(
            arrayOf(RED to listOf(3, Y, Y, Y), YELLOW to listOf(29, Y, Y, Y)),
            arrayOf(RED to listOf(3, 3, Y, Y), YELLOW to listOf(Y, Y, Y, Y)),
        )
        for (pair in pairs) {
            val before = game(Rules(Mode.TEAMS), turn = GREEN, tokens = arrayOf(*pair, GREEN to listOf(40, Y, Y, Y), BLUE to listOf(15, Y, Y, Y)))
            val first = Ludo.move(Ludo.roll(before, 2).state, 0)
            assertTrue(first.move!!.captured.isEmpty())
            assertEquals(Outcome.NEXT, first.outcome)
            assertEquals(before.tokens(RED), first.state.tokens(RED))
            val second = Ludo.move(Ludo.roll(first.state.copy(turn = BLUE), 1).state, 0)
            assertEquals(2, second.move?.captured?.size)
            assertEquals(Outcome.ROLL_AGAIN, second.outcome)
            assertEquals(listOf(Y, Y, Y, Y), second.state.tokens(RED))
            assertEquals(listOf(Y, Y, Y, Y), second.state.tokens(YELLOW))
            assertEquals(42, second.state.tokens(GREEN)[0])
        }
    }

    @Test fun `in teams two together send back the single token that came to them when a third one lands there`() {
        val before = game(Rules(Mode.TEAMS), tokens = arrayOf(RED to listOf(3, 1, Y, Y), YELLOW to listOf(29, Y, Y, Y), GREEN to listOf(42, Y, Y, Y)))
        assertEquals(listOf(Captured(GREEN, 0, 42)), Ludo.move(Ludo.roll(before, 2).state, 1).move?.captured)
    }

    @Test fun `without teams two of one colour stay safe from any number of others`() {
        val before = game(tokens = arrayOf(RED to listOf(3, 3, Y, Y), GREEN to listOf(42, Y, Y, Y), BLUE to listOf(15, Y, Y, Y)), turn = BLUE)
        val onto = Ludo.move(Ludo.roll(before, 1).state, 0)
        assertEquals(listOf(3, 3, Y, Y), onto.state.tokens(RED))
        assertEquals("the single green one goes back", listOf(Captured(GREEN, 0, 42)), onto.move?.captured)
    }

    // ---- capture before home

    @Test fun `with the capture rule a token goes round until its colour has captured`() {
        val rules = Rules(captureToEnter = true)
        val before = game(rules, tokens = arrayOf(RED to listOf(48, Y, Y, Y)))
        assertEquals(1, Ludo.move(Ludo.roll(before, 5).state, 0).state.tokens(RED)[0])
        assertEquals(51, Ludo.move(Ludo.roll(before, 3).state, 0).state.tokens(RED)[0])
        val captured = game(rules, captures = mapOf(RED to 1), tokens = arrayOf(RED to listOf(48, Y, Y, Y)))
        assertEquals(54, Ludo.move(Ludo.roll(captured, 5).state, 0).state.tokens(RED)[0])
    }

    // ---- home, places and teams

    @Test fun `a token home rolls again, and needs the exact number`() {
        val before = game(tokens = arrayOf(RED to listOf(54, 10, Y, Y)))
        val home = Ludo.move(Ludo.roll(before, 3).state, 0)
        assertEquals(H, home.state.tokens(RED)[0])
        assertEquals(Outcome.ROLL_AGAIN, home.outcome)
        assertEquals(listOf(1), Ludo.legalMoves(Ludo.roll(before, 4).state))
    }

    @Test fun `two players end with the first one home`() {
        val before = game(Rules(Mode.TWO), tokens = arrayOf(RED to listOf(H, H, H, 55)))
        val step = Ludo.move(Ludo.roll(before, 2).state, 3)
        assertEquals(Outcome.OVER, step.outcome)
        assertEquals(listOf(RED, YELLOW), step.state.places)
        assertEquals(listOf(RED), step.state.winners)
        assertTrue(Ludo.legalMoves(step.state).isEmpty())
        assertThrows(IllegalStateException::class.java) { Ludo.roll(step.state, 1) }
    }

    @Test fun `four players play on for the places, and a colour that is home gets no turn`() {
        var state = game(tokens = arrayOf(RED to listOf(H, H, H, 55), GREEN to listOf(H, H, H, 55), YELLOW to listOf(H, H, H, 55)))
        var step = Ludo.move(Ludo.roll(state, 2).state, 3)
        assertEquals("no more rolls for a colour that is home", Outcome.NEXT, step.outcome)
        assertEquals(GREEN, step.state.turn)
        state = Ludo.roll(Ludo.roll(Ludo.roll(step.state, 3).state, 3).state, 3).state
        assertEquals("red is skipped", GREEN, state.turn)
        step = Ludo.move(Ludo.roll(state, 2).state, 3)
        assertEquals(Outcome.NEXT, step.outcome)
        step = Ludo.move(Ludo.roll(step.state, 2).state, 3)
        assertEquals(Outcome.OVER, step.outcome)
        assertEquals(listOf(RED, GREEN, YELLOW, BLUE), step.state.places)
    }

    @Test fun `a player who is home carries on for the partner`() {
        val before = game(Rules(Mode.TEAMS), tokens = arrayOf(RED to listOf(H, H, H, 55), YELLOW to listOf(5, Y, Y, Y)))
        val home = Ludo.move(Ludo.roll(before, 2).state, 3)
        assertEquals(Outcome.ROLL_AGAIN, home.outcome)
        assertEquals(RED, home.state.turn)
        assertEquals(YELLOW, home.state.movingColor)
        val carried = Ludo.move(Ludo.roll(home.state, 4).state, 0)
        assertEquals(9, carried.state.tokens(YELLOW)[0])
        assertEquals(RED, carried.player)
        assertEquals(GREEN, carried.state.turn)
        assertEquals("a six takes the partner's token out", listOf(5, 0, Y, Y), Ludo.move(Ludo.roll(home.state, 6).state, 1).state.tokens(YELLOW))
    }

    @Test fun `without carry-over the turn goes to the next colour`() {
        val rules = Rules(Mode.TEAMS, partnerCarryOver = false)
        val before = game(rules, tokens = arrayOf(RED to listOf(H, H, H, 55), YELLOW to listOf(5, Y, Y, Y)))
        val home = Ludo.move(Ludo.roll(before, 2).state, 3)
        assertEquals(Outcome.NEXT, home.outcome)
        var state = home.state
        repeat(3) { state = Ludo.roll(state, 1).let { if (it.outcome == Outcome.CHOOSE) Ludo.move(it.state, 0) else it }.state }
        assertEquals(GREEN, state.turn)
    }

    @Test fun `a team wins when both colours are home`() {
        val before = game(Rules(Mode.TEAMS), turn = RED, tokens = arrayOf(RED to listOf(H, H, H, H), YELLOW to listOf(H, H, H, 56)))
        val step = Ludo.move(Ludo.roll(before, 1).state, 3)
        assertEquals(Outcome.OVER, step.outcome)
        assertEquals(listOf(RED, YELLOW), step.state.winners)
        // One colour of each team home is not the end.
        val half = game(Rules(Mode.TEAMS), turn = GREEN, tokens = arrayOf(RED to listOf(H, H, H, H), GREEN to listOf(H, H, H, 56)))
        assertEquals(Outcome.ROLL_AGAIN, Ludo.move(Ludo.roll(half, 1).state, 3).outcome)
    }
}
