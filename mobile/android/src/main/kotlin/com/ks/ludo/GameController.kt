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
import java.util.concurrent.Executors

/** What was agreed for a game; the setup screen starts from the last one used. */
data class Setup(
    val rules: Rules = Rules(),
    val computers: Set<LudoColor> = setOf(LudoColor.GREEN, LudoColor.YELLOW, LudoColor.BLUE),
    /** The names people gave, as [NameRule.clean] leaves them; also of seats the computer has now, for later. */
    val names: Map<LudoColor, String> = emptyMap(),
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

    private val disk = Executors.newSingleThreadExecutor { Thread(it, "game-save").apply { isDaemon = true } }

    /** A game that can be continued. */
    val inProgress: GameState? get() = game?.takeIf { it.phase != Phase.OVER }

    /** What the setup screen starts from: the last game's, or what was chosen before a look at the settings. */
    var setup: Setup = readSetup()

    /** The names given for the game on the table. */
    private var names: Map<LudoColor, String> by mutableStateOf(setup.names)

    /** The names of the people who play [state]; a colour without one goes by its colour. */
    fun names(state: GameState): Map<LudoColor, String> =
        names.filterKeys { color -> state.players.any { it.color == color && it.kind == PlayerKind.HUMAN } }

    /** Keeps [new] at once: for the game on the table, the next one and the next time the app opens (LD-012). */
    fun saveNames(new: Map<LudoColor, String>) {
        setup = setup.copy(names = new)
        names = new
        prefs.edit { putNames(new) }
        toDisk()
    }

    private fun SharedPreferences.Editor.putNames(names: Map<LudoColor, String>) =
        putStringSet(KEY_NAMES, names.map { (color, name) -> "${color.name}=$name" }.toSet())

    /** Starts [setup]'s game; [from] a given position instead of the first one (DEV demos, [Demo]). */
    fun start(setup: Setup, from: GameState? = null) {
        this.setup = setup
        names = setup.names
        shown = null
        settled = lastId
        val state = from ?: Ludo.newGame(setup.rules, setup.computers)
        game = state
        prefs.edit {
            putString(KEY_SETUP, SavedGame.write(state))
            putStringSet(KEY_COMPUTERS, setup.computers.map { it.name }.toSet())
            putNames(setup.names)
            putString(KEY_GAME, SavedGame.write(state))
        }
        toDisk()
    }

    /** The same seats, names and rules again. */
    fun again() {
        val last = game ?: return
        start(Setup(last.rules, setup.computers - last.rules.mode.colors.toSet() + last.players.filter { it.kind == PlayerKind.COMPUTER }.map { it.color }, names))
    }

    /** Takes a finished game off the table. */
    fun clear() {
        if (game?.phase == Phase.OVER) {
            game = null
            shown = null
        }
    }

    /**
     * Rolls for the turn that [seen] shows. A second touch before the screen has followed the first one still sees
     * the old turn, and must not roll for the next player (LD-011).
     */
    fun roll(seen: GameState? = game) {
        val state = game?.takeIf { it === seen && it.phase == Phase.ROLL } ?: return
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
        toDisk()
        shown = Shown(++lastId, before, step)
        game = step.state
    }

    /**
     * `apply` waits 100 ms before it writes; an app closed by force in that time would give the roll again. An empty
     * `commit` on a thread of its own writes what is waiting at once, and the game never stands still for the disk.
     */
    private fun toDisk() = disk.execute { prefs.edit(commit = true) { } }

    private fun readSetup(): Setup {
        val default = Setup()
        val rules = SavedGame.read(prefs.getString(KEY_SETUP, null))?.rules ?: return default.copy(names = readNames())
        val computers = prefs.getStringSet(KEY_COMPUTERS, null)
            ?.mapNotNull { name -> LudoColor.entries.find { it.name == name } }?.toSet()
        return Setup(rules, computers ?: default.computers, readNames())
    }

    /** A save from before there were names has none. */
    private fun readNames(): Map<LudoColor, String> {
        val saved = prefs.getStringSet(KEY_NAMES, null).orEmpty().associate { it.substringBefore('=') to it.substringAfter('=', "") }
        return LudoColor.entries.associateWith { NameRule().clean(saved[it.name].orEmpty()) }.filterValues { it.isNotEmpty() }
    }

    companion object {
        const val PREFERENCES = "game"
        const val KEY_GAME = "game"
        private const val KEY_SETUP = "setup"
        private const val KEY_COMPUTERS = "computers"
        private const val KEY_NAMES = "names"
    }
}
