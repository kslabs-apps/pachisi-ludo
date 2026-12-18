package com.ks.ludo

import com.ks.ludo.engine.GameState
import com.ks.ludo.engine.Ludo
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Mode
import com.ks.ludo.engine.Rules

/**
 * DEV builds only (Settings): games that start where the effects come within a few rolls. Red is the person,
 * Yellow the computer. Ordinary positions under the ordinary rules: nothing here changes how a game is played.
 */
enum class Demo(private val red: List<Int>, private val yellow: List<Int>) {
    /** Red at 40 can cut Yellow at 42 (a 2) or 44 (a 4); Yellow can cut Red at 45 (a 3 or a 1). */
    CAPTURES(listOf(57, 54, 40, 45), listOf(16, 18, -1, -1)),

    /** Red needs a 2 and a 3 to bring the last two home and win. */
    ENDGAME(listOf(57, 57, 55, 54), listOf(0, -1, -1, -1)),
    ;

    fun state(): GameState {
        val start = Ludo.newGame(Rules(Mode.TWO), computers = setOf(LudoColor.YELLOW))
        return start.copy(players = start.players.map { it.copy(tokens = if (it.color == LudoColor.RED) red else yellow) })
    }

    val setup: Setup get() = Setup(Rules(Mode.TWO), setOf(LudoColor.GREEN, LudoColor.YELLOW, LudoColor.BLUE))
}
