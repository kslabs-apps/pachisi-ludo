package com.ks.ludo

import android.content.SharedPreferences
import com.ks.ludo.engine.Ludo
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Mode
import com.ks.ludo.engine.Phase
import com.ks.ludo.engine.Rules
import com.ks.ludo.engine.SavedGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GameControllerTest {
    private val prefs = MemoryPreferences()

    /** A new controller reads what is saved, as a new process does. */
    private fun open() = GameController(prefs) { 1 }

    @Test fun `a save from before there were names opens unchanged`() {
        val text = File("src/androidTest/assets/save-v1.txt").readText()
        prefs.values += mapOf("game" to text, "setup" to text, "computers" to setOf("GREEN", "BLUE"))
        val game = open()
        val state = checkNotNull(game.inProgress)
        assertEquals(text.trim(), SavedGame.write(state).trim())
        assertEquals(emptyMap<LudoColor, String>(), game.names(state))
        assertEquals(Setup(state.rules, setOf(LudoColor.GREEN, LudoColor.BLUE)), game.setup)
    }

    @Test fun `names stay with the saved game, the rematch and the next setup`() {
        val people = mapOf(LudoColor.RED to "अमित=1", LudoColor.YELLOW to "अमित=1")
        val setup = Setup(Rules(Mode.FOUR), setOf(LudoColor.BLUE), people + (LudoColor.BLUE to "Ravi"))
        open().start(setup)

        val later = open()
        assertEquals(setup, later.setup)
        // The computer has Ravi's seat now; his name waits in the setup.
        assertEquals(people, later.names(checkNotNull(later.game)))

        // A draft of the next game leaves the names of this one alone.
        later.setup = Setup()
        assertEquals(people, later.names(checkNotNull(later.game)))
        later.again()
        assertEquals(setup, later.setup)
        assertEquals(people, later.names(checkNotNull(open().game)))
    }

    // issue: LD-011
    @Test fun `a second touch on the die that still shows the old turn rolls nothing`() {
        val game = open()
        // No token is out, so a 1 ends the turn at once.
        game.start(Setup(Rules(Mode.TWO, tokensOut = 0), computers = emptySet()))
        val seen = checkNotNull(game.game)
        game.roll(seen)
        val after = checkNotNull(game.game)
        assertEquals(LudoColor.YELLOW, after.turn)
        game.roll(seen)
        assertEquals("the next player still has the roll", after, game.game)
        assertEquals(1, game.shown?.id)
    }

    // issue: LD-011
    @Test fun `quick double touches through a whole game never give a turn nobody saw`() {
        val random = java.util.Random(5)
        val game = GameController(prefs) { 1 + random.nextInt(6) }
        game.start(Setup(Rules(Mode.TWO), computers = emptySet()))
        repeat(20_000) {
            val seen = checkNotNull(game.game)
            if (seen.phase == Phase.OVER) return
            val before = game.shown?.id ?: 0
            if (seen.phase == Phase.ROLL) {
                repeat(3) { game.roll(seen) }
                assertEquals("one touch too many rolled", before + 1, game.shown?.id)
            } else {
                game.move(Ludo.legalMoves(seen).first())
            }
            val step = checkNotNull(game.shown).step
            if (game.game?.phase == Phase.ROLL && game.game?.turn == seen.turn) {
                val move = checkNotNull(step.move) { "another turn without a move: $step" }
                assertTrue("$step", step.die == 6 || move.captured.isNotEmpty() || move.reachedHome)
            }
        }
        throw AssertionError("the game never ended")
    }

    // issue: LD-012
    @Test fun `saved names count at once, for the game on the table and before any game`() {
        val first = mapOf(LudoColor.RED to "Amit")
        open().saveNames(first)
        assertEquals("kept before the first game", first, open().setup.names)

        val game = open()
        game.start(Setup(Rules(Mode.TWO), computers = emptySet(), names = first))
        val second = mapOf(LudoColor.RED to "Asha", LudoColor.YELLOW to "Ravi")
        game.saveNames(second)
        assertEquals(second, game.names(checkNotNull(game.game)))
        val later = open()
        assertEquals(second, later.names(checkNotNull(later.game)))
        assertEquals(second, later.setup.names)
    }

    @Test fun `damaged names are cleaned or ignored`() {
        open().start(Setup(computers = emptySet()))
        prefs.values["names"] = setOf("RED=  Maximiliana\n", "GREEN=‮", "PINK=Eve", "", "YELLOW")
        val game = open()
        assertNotNull(game.game)
        assertEquals(mapOf(LudoColor.RED to "Maximili"), game.setup.names)
    }
}

private class MemoryPreferences : SharedPreferences {
    val values = mutableMapOf<String, Any?>()

    override fun getAll() = values
    override fun contains(key: String) = key in values
    override fun getString(key: String, default: String?) = values[key] as String? ?: default

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, default: Set<String>?) = values[key] as Set<String>? ?: default
    override fun getInt(key: String, default: Int) = values[key] as Int? ?: default
    override fun getLong(key: String, default: Long) = values[key] as Long? ?: default
    override fun getFloat(key: String, default: Float) = values[key] as Float? ?: default
    override fun getBoolean(key: String, default: Boolean) = values[key] as Boolean? ?: default
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit

    override fun edit() = object : SharedPreferences.Editor {
        private fun put(key: String, value: Any?) = apply { values[key] = value }
        override fun putString(key: String, value: String?) = put(key, value)
        override fun putStringSet(key: String, value: Set<String>?) = put(key, value)
        override fun putInt(key: String, value: Int) = put(key, value)
        override fun putLong(key: String, value: Long) = put(key, value)
        override fun putFloat(key: String, value: Float) = put(key, value)
        override fun putBoolean(key: String, value: Boolean) = put(key, value)
        override fun remove(key: String) = apply { values -= key }
        override fun clear() = apply { values.clear() }
        override fun commit() = true
        override fun apply() = Unit
    }
}
