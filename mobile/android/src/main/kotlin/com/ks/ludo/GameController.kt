package com.ks.ludo

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.ks.ludo.engine.Dice
import com.ks.ludo.engine.GameState
import com.ks.ludo.engine.Ludo
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Outcome
import com.ks.ludo.engine.Phase
import com.ks.ludo.engine.PlayerKind
import com.ks.ludo.engine.Rules
import com.ks.ludo.engine.SavedGame
import com.ks.ludo.engine.Step

/** What was agreed for a game; the setup screen starts from the last one used. */
data class Setup(
    val rules: Rules = Rules(),
    val computers: Set<LudoColor> = setOf(LudoColor.GREEN, LudoColor.YELLOW, LudoColor.BLUE),
)

/** One roll or move to show: what changed, and the board before it. */
class Shown(val id: Int, val before: GameState, val step: Step)

/**
 * The game being played. Every roll and every move is saved before it is shown, so closing the app never
 * loses a turn and never gives another roll.
 */
class GameController(private val prefs: SharedPreferences, private val dice: Dice) {
    var game: GameState? by mutableStateOf(SavedGame.read(prefs.getString(KEY_GAME, null))?.takeIf { it.phase != Phase.OVER })
        private set

    /** The last roll or move, or null when the game was just started or opened. */
    var shown: Shown? by mutableStateOf(null)
        private set

    /** The [Shown.id] whose animation has ended; a rotation does not play it again. */
    var settled: Int = 0

    private var lastId = 0

    /** A game that can be continued. */
    val inProgress: GameState? get() = game?.takeIf { it.phase != Phase.OVER }

    var setup: Setup = readSetup()
        private set

    fun start(setup: Setup) {
        this.setup = setup
        shown = null
        settled = lastId
        val state = Ludo.newGame(setup.rules, setup.computers)
        game = state
        prefs.edit {
            putString(KEY_SETUP, SavedGame.write(state))
            putStringSet(KEY_COMPUTERS, setup.computers.map { it.name }.toSet())
            putString(KEY_GAME, SavedGame.write(state))
        }
    }

    /** The same seats and rules again. */
    fun again() {
        val last = game ?: return
        start(Setup(last.rules, setup.computers - last.rules.mode.colors.toSet() + last.players.filter { it.kind == PlayerKind.COMPUTER }.map { it.color }))
    }

    /** Takes a finished game off the table. */
    fun clear() {
        if (game?.phase == Phase.OVER) {
            game = null
            shown = null
        }
    }

    fun roll() {
        val state = game?.takeIf { it.phase == Phase.ROLL } ?: return
        show(state, Ludo.roll(state, dice.roll()))
    }

    fun move(token: Int) {
        val state = game?.takeIf { token in Ludo.legalMoves(it) } ?: return
        show(state, Ludo.move(state, token))
    }

    private fun show(before: GameState, step: Step) {
        prefs.edit {
            if (step.outcome == Outcome.OVER) remove(KEY_GAME) else putString(KEY_GAME, SavedGame.write(step.state))
        }
        shown = Shown(++lastId, before, step)
        game = step.state
    }

    private fun readSetup(): Setup {
        val default = Setup()
        val rules = SavedGame.read(prefs.getString(KEY_SETUP, null))?.rules ?: return default
        val computers = prefs.getStringSet(KEY_COMPUTERS, null)
            ?.mapNotNull { name -> LudoColor.entries.find { it.name == name } }?.toSet()
        return Setup(rules, computers ?: default.computers)
    }

    companion object {
        const val PREFERENCES = "game"
        const val KEY_GAME = "game"
        private const val KEY_SETUP = "setup"
        private const val KEY_COMPUTERS = "computers"
    }
}
