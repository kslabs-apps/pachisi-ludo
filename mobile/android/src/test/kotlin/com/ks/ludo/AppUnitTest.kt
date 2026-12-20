package com.ks.ludo

import androidx.compose.ui.geometry.Offset
import com.ks.ludo.engine.Computer
import com.ks.ludo.engine.Ludo
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Mode
import com.ks.ludo.engine.Phase
import com.ks.ludo.engine.Position
import com.ks.ludo.engine.Rules
import com.ks.ludo.ui.spots
import com.ks.ludo.ui.stepsToHome
import com.ks.ludo.ui.tapped
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AppUnitTest {
    @Test fun `the die gives every face about equally often`() {
        val dice = LudoApp.fairDice()
        val counts = List(60_000) { dice.roll() }.groupingBy { it }.eachCount()
        assertEquals((1..6).toSet(), counts.keys)
        // 10,000 each; 5 % off would be more than five standard deviations.
        for ((face, count) in counts) assertTrue("$face: $count", count in 9_500..10_500)
    }

    @Test fun `no token ever hides another or leaves the board`() {
        for (mode in Mode.entries) for (seed in 1..5) {
            val random = Random(seed)
            var state = Ludo.newGame(Rules(mode, tokensOut = 4))
            while (state.phase != Phase.OVER) {
                val places = spots(state.players)
                assertEquals(state.players.size * 4, places.size)
                val all = places.values.toList()
                for (i in all.indices) {
                    val radius = 0.46f * all[i].scale
                    assertTrue(all[i].at.x in radius..15 - radius && all[i].at.y in radius..15 - radius)
                    for (j in 0 until i) {
                        val apart = (all[i].at - all[j].at).getDistance()
                        assertTrue("$apart in $state", apart >= radius + 0.46f * all[j].scale - 0.001f)
                    }
                }
                state = (if (state.phase == Phase.ROLL) Ludo.roll(state, random.nextInt(1, 7)) else Ludo.move(state, Computer.choose(state))).state
            }
        }
    }

    @Test fun `steps to home count the way a token really has`() {
        assertEquals(56, stepsToHome(0))
        assertEquals(6, stepsToHome(Position.ENTRANCE))
        assertEquals(5, stepsToHome(Position.COLUMN))
        assertEquals(1, stepsToHome(56))
    }

    @Test fun `a tap means the nearest token that may move`() {
        val start = Ludo.newGame(Rules(Mode.TWO))
        val tokens = listOf(0, 1, Position.YARD, Position.YARD)
        val places = spots(start.players.map { if (it.color == LudoColor.RED) it.copy(tokens = tokens) else it })
        fun tap(x: Float, y: Float, vararg choices: Int) = tapped(Offset(x, y), LudoColor.RED, tokens, choices.toList(), places)
        // Two neighbours: the side of the line between them decides.
        assertEquals(0, tap(1.9f, 6.5f, 0, 1))
        assertEquals(1, tap(2.1f, 6.5f, 0, 1))
        // Beside the token still counts, far from it does not, and nothing does without a choice.
        assertEquals(1, tap(2.5f, 7.9f, 1))
        assertEquals(null, tap(2.5f, 9f, 1))
        assertEquals(null, tap(1.5f, 6.5f))
        // Anywhere in the yard brings one out, when one may come out.
        assertEquals(2, tap(0.3f, 0.3f, 0, 1, 2))
        assertEquals(null, tap(0.3f, 0.3f, 0, 1))
    }
}
