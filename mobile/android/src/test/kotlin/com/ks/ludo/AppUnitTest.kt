package com.ks.ludo

import com.ks.ludo.engine.Computer
import com.ks.ludo.engine.Ludo
import com.ks.ludo.engine.Mode
import com.ks.ludo.engine.Phase
import com.ks.ludo.engine.Position
import com.ks.ludo.engine.Rules
import com.ks.ludo.ui.spots
import com.ks.ludo.ui.stepsToHome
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
}
