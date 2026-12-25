package com.ks.ludo

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ks.ludo.engine.Dice
import com.ks.ludo.engine.GameState
import com.ks.ludo.engine.Ludo
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Mode
import com.ks.ludo.engine.Phase
import com.ks.ludo.engine.Position
import com.ks.ludo.engine.Rules
import com.ks.ludo.engine.SavedGame
import com.ks.ludo.ui.BoardBgMode
import com.ks.ludo.ui.BoardThemes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The lifelike board on a device (DEV build only): a tap in the middle of an animation, and pictures of every board. */
@RunWith(AndroidJUnit4::class)
class LifelikeBoardTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as LudoApp
    private val prefs = app.getSharedPreferences(GameController.PREFERENCES, Context.MODE_PRIVATE)
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun devOnly() = check(app.packageName.endsWith(".dev")) { "only on a DEV build, not ${app.packageName}" }

    @After
    fun close() {
        compose.mainClock.autoAdvance = true
        scenario?.close()
        instrumentation.runOnMainSync {
            app.boardTheme.setBoard(BoardThemes.all.first())
            app.boardTheme.setBackground(BoardBgMode.MATCH_BOARD)
        }
        prefs.edit().clear().commit()
    }

    /** A tap skips to the end of the roll, and the choice that follows comes. */
    // issue: LD-005
    @Test
    fun tapDuringARoll() {
        open(state(listOf(3, 20, -1, -1), listOf(0, -1, -1, -1)), 4)
        compose.mainClock.autoAdvance = false
        click("roll")
        tapBoardAfter(100)
        assertSettles("the roll")
        assertEquals(Phase.MOVE, app.game.game?.phase)
        waitFor("a token to choose") { shown("token-0") }
    }

    /** A tap during a move, then the computer still plays. */
    // issue: LD-005
    @Test
    fun tapDuringAMove() {
        open(state(listOf(3, 20, -1, -1), listOf(0, 10, -1, -1), computer = true), 5, 3, 2)
        rollAndWait()
        compose.mainClock.autoAdvance = false
        click("token-0")
        tapBoardAfter(150)
        assertSettles("the move")
        waitFor("the computer's turn to end") { app.game.game?.turn == LudoColor.RED && settled() }
    }

    /** A tap while the token is still on its way, and one while the captured token runs home. */
    // issue: LD-005
    @Test
    fun tapDuringACapture() {
        for (millis in listOf(60L, 420L)) {
            open(state(listOf(1, 20, -1, -1), listOf(29, -1, -1, -1)), 2, 3)
            rollAndWait()
            compose.mainClock.autoAdvance = false
            click("token-0")
            tapBoardAfter(millis)
            assertSettles("the capture, tapped after $millis ms")
            assertEquals(Position.YARD, app.game.game?.player(LudoColor.YELLOW)?.tokens?.first())
            rollAndWait()
        }
    }

    /** Taps all the time while the computer rolls and moves: the turn still comes back. */
    // issue: LD-005
    @Test
    fun tapDuringTheComputersTurn() {
        open(state(listOf(0, -1, -1, -1), listOf(0, 10, -1, -1), computer = true).copy(turn = LudoColor.YELLOW), 3)
        compose.mainClock.autoAdvance = false
        val end = SystemClock.uptimeMillis() + WAIT_MILLIS
        while (app.game.game?.turn != LudoColor.RED || !settled()) {
            check(SystemClock.uptimeMillis() < end) { "the computer stopped: ${app.game.game}" }
            tapBoardAfter(60)
        }
        waitFor("the die") { shown("roll") }
    }

    /** One picture of a real game for each board, and of the three backgrounds, for the owner's sheet. */
    @Test
    fun pictures() {
        val folder = File(app.getExternalFilesDir(null), "aiDevTest").apply { deleteRecursively(); mkdirs() }
        val game = Ludo.newGame(Rules(Mode.FOUR), emptySet()).let { new ->
            val given = mapOf(
                LudoColor.RED to listOf(3, 20, -1, 53), LudoColor.GREEN to listOf(57, 30, 9, -1),
                LudoColor.YELLOW to listOf(-1, -1, 14, 40), LudoColor.BLUE to listOf(57, 57, 2, -1),
            )
            new.copy(players = new.players.map { it.copy(tokens = given.getValue(it.color)) }, places = emptyList(), phase = Phase.MOVE, die = 2)
        }
        open(game)
        fun picture(name: String) {
            compose.waitForIdle()
            // The board is drawn off the main thread.
            Thread.sleep(900)
            compose.waitForIdle()
            File(folder, "$name.png").outputStream().use { instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        BoardThemes.all.forEachIndexed { index, board ->
            instrumentation.runOnMainSync { app.boardTheme.setBoard(board) }
            picture("%02d-%s".format(index + 1, board.id))
        }
        instrumentation.runOnMainSync { app.boardTheme.setBoard(BoardThemes.all[2]) }
        for (ground in BoardBgMode.entries) {
            instrumentation.runOnMainSync { app.boardTheme.setBackground(ground) }
            picture("bg-${ground.id}")
        }
        compose.onNodeWithTag("open-themes").performClick()
        waitFor("the chooser") { shown("theme-chooser") }
        picture("chooser")
    }

    /** The die on its way, every 50 ms, and a capture on its way: to look at by eye. */
    @Test
    fun motionPictures() {
        val folder = File(app.getExternalFilesDir(null), "aiDevTest").apply { deleteRecursively(); mkdirs() }
        fun picture(name: String) =
            File(folder, "$name.png").outputStream().use { instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) }
        open(state(listOf(1, 20, -1, -1), listOf(29, -1, -1, -1)), 2)
        waitFor("the die") { shown("roll") }
        Thread.sleep(900)
        compose.mainClock.autoAdvance = false
        picture("die-000")
        click("roll")
        for (step in 1..10) {
            compose.mainClock.advanceTimeBy(48)
            Thread.sleep(60)
            picture("die-%03d".format(step * 50))
        }
        waitFor("the choice") { shown("token-0") }
        click("token-0")
        for (step in 1..16) {
            compose.mainClock.advanceTimeBy(96)
            Thread.sleep(60)
            picture("move-%04d".format(step * 100))
        }
    }

    private fun state(red: List<Int>, yellow: List<Int>, computer: Boolean = false): GameState =
        Ludo.newGame(Rules(Mode.TWO), if (computer) setOf(LudoColor.YELLOW) else emptySet()).let { new ->
            new.copy(players = new.players.map { it.copy(tokens = if (it.color == LudoColor.RED) red else yellow) })
        }

    private fun open(state: GameState, vararg rolls: Int) {
        compose.mainClock.autoAdvance = true
        scenario?.close()
        val text = SavedGame.write(state)
        prefs.edit().clear().putString(GameController.KEY_GAME, text).putString("setup", text).commit()
        val next = rolls.iterator()
        instrumentation.runOnMainSync { app.game = GameController(prefs, Dice { if (next.hasNext()) next.nextInt() else 1 }) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("the first screen") { shown("resume") }
        runCatching { compose.onNodeWithTag("resume").performScrollTo() }
        compose.onNodeWithTag("resume").performClick()
        waitFor("the board") { shown("board") }
    }

    private fun click(tag: String) {
        waitFor(tag) { shown(tag) }
        compose.onNodeWithTag(tag, useUnmergedTree = true).performClick()
    }

    private fun rollAndWait() {
        waitFor("the die") { settled() && shown("roll") }
        val before = app.game.shown?.id
        click("roll")
        waitFor("the roll") { app.game.shown?.id != before && settled() }
    }

    private fun tapBoardAfter(millis: Long) {
        compose.mainClock.advanceTimeBy(millis)
        compose.onNodeWithTag("board").performTouchInput { click(center) }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun assertSettles(what: String) = waitFor("$what to end after a tap") { settled() }

    private fun settled(): Boolean = app.game.shown.let { it == null || it.id <= app.game.settled }

    private fun shown(tag: String): Boolean = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(what: String, condition: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + WAIT_MILLIS
        while (!runCatching { condition() }.getOrDefault(false)) {
            check(SystemClock.uptimeMillis() < end) { "waited for $what; ${app.game.game}" }
            runCatching { compose.mainClock.advanceTimeBy(100) }
            Thread.sleep(20)
        }
    }

    private companion object {
        const val WAIT_MILLIS = 10_000L
    }
}
