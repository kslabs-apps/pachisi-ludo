package com.ks.ludo

import android.app.Dialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.widget.Button
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
import com.ks.ludo.ui.DiceColor
import com.ks.ludo.ui.DiceLook
import com.ks.ludo.ui.DicePreference
import com.ks.ludo.ui.GameSpeed
import com.ks.ludo.ui.GameSpeedPreference
import com.ks.ludo.ui.bakeBoardBitmap
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
            app.speed.set(GameSpeed.NORMAL)
            app.dice.choose(DiceLook.CLASSIC)
            app.dice.choose(DiceColor.BOARD)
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

    /** The die chosen in the middle of a game is kept, is the one in the game, and every look rolls to its end. */
    @Test
    fun theDieCanBeChosen() {
        open(state(listOf(3, 20, -1, -1), listOf(0, 10, -1, -1)), 4)
        compose.onNodeWithTag("open-themes").performClick()
        waitFor("the boards") { shown("theme-dice") }
        compose.onNodeWithTag("theme-dice").performClick()
        waitFor("the dice") { shown("dice-chooser") && !shown("theme-chooser") }
        assertTrue("the first dice are in sight", wholeInSight("dice-classic"))
        // The classic die has no colour to choose; the dots stay where they are, and nothing moves when another is chosen.
        fun top(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().positionInWindow.y
        compose.onNodeWithTag("dice-color-pink").performScrollTo().assertIsNotEnabled()
        val before = top("dice-color-pink") to top("dice-done")
        instrumentation.runOnMainSync { app.dice.choose(DiceLook.SOLID) }
        compose.onNodeWithTag("dice-color-pink").assertIsEnabled()
        assertEquals("the page jumped", before, top("dice-color-pink") to top("dice-done"))
        instrumentation.runOnMainSync { app.dice.choose(DiceLook.CLASSIC) }
        for (look in DiceLook.entries.reversed()) {
            compose.onNodeWithTag("dice-${look.id}").performScrollTo().performClick()
            assertEquals(look, app.dice.look)
        }
        compose.onNodeWithTag("dice-hindi").performScrollTo().performClick()
        compose.onNodeWithTag("dice-color-pink").performScrollTo().performClick()
        compose.onNodeWithTag("dice-preview").performClick()
        compose.onNodeWithTag("dice-done").performClick()
        waitFor("the game") { !shown("dice-chooser") }
        val kept = DicePreference(app.getSharedPreferences("settings", Context.MODE_PRIVATE))
        assertEquals(DiceLook.HINDI to DiceColor.PINK, kept.look to kept.color)
        rollAndWait()
        assertEquals(Phase.MOVE, app.game.game?.phase)
    }

    /** With a remote only the middle key is needed to roll, to move the first token and to roll again. */
    @Test
    fun theFocusFollowsTheGame() {
        open(state(listOf(3, 20, -1, -1), listOf(0, 10, -1, -1)), 4, 3, 5, 2, 4, 3, 5, 2)
        instrumentation.setInTouchMode(false)
        try {
            waitFor("the die") { settled() && shown("roll") }
            val turns = mutableSetOf<LudoColor?>()
            repeat(8) {
                val before = app.game.game
                Thread.sleep(200)
                press(KeyEvent.KEYCODE_DPAD_CENTER)
                waitFor("press ${it + 1} to do something") { app.game.game != before && settled() }
                turns += app.game.game?.turn
            }
            assertEquals("both players had a turn", setOf<LudoColor?>(LudoColor.RED, LudoColor.YELLOW), turns)
        } finally {
            instrumentation.setInTouchMode(true)
        }
    }

    /** Left and right change the board only on the board's row; down goes on to the background without a change. */
    // issue: LD-006
    @Test
    fun theChooserWithARemote() {
        open(state(listOf(3, 20, -1, -1), listOf(0, 10, -1, -1)))
        compose.onNodeWithTag("open-themes").performClick()
        waitFor("the chooser") { shown("theme-chooser") }
        instrumentation.setInTouchMode(false)
        try {
            Thread.sleep(500)
            fun id() = app.boardTheme.current.id
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            waitFor("the second board") { id() == BoardThemes.all[1].id }
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            waitFor("the first board") { id() == BoardThemes.all[0].id }
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            repeat(2) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
            assertEquals("the board stays while the background is chosen", BoardThemes.all[0].id, id())
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            waitFor("another background") { app.boardTheme.backgroundMode != BoardBgMode.MATCH_BOARD }
        } finally {
            instrumentation.setInTouchMode(true)
        }
    }

    /** The speed button goes 1x, 1.5x, 2x, 1x, is remembered, and a move at 2x takes about half the time. */
    @Test
    fun gameSpeed() {
        fun moveMillis(speed: GameSpeed): Long {
            open(state(listOf(3, 20, -1, -1), listOf(0, 10, -1, -1)), 6)
            while (app.speed.current != speed) { compose.onNodeWithTag("game-speed").performClick(); compose.waitForIdle() }
            rollAndWait()
            compose.mainClock.autoAdvance = false
            val from = compose.mainClock.currentTime
            click("token-0")
            while (!settled()) compose.mainClock.advanceTimeByFrame()
            return compose.mainClock.currentTime - from
        }
        val normal = moveMillis(GameSpeed.NORMAL)
        val fastest = moveMillis(GameSpeed.FASTEST)
        assertTrue("$normal ms at 1x", normal in 1260..1600)
        assertTrue("$fastest ms at 2x", fastest in 630..950)
        val saved = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
        assertEquals(GameSpeed.FASTEST, GameSpeedPreference(saved).current)
    }

    /** The game waits while the board chooser is open. */
    @Test
    fun theComputerWaitsForTheChooser() {
        open(state(listOf(0, -1, -1, -1), listOf(0, 10, -1, -1), computer = true), 1, 3)
        compose.onNodeWithTag("open-themes").performClick()
        waitFor("the chooser") { shown("theme-chooser") }
        instrumentation.runOnMainSync { app.game.roll() }
        Thread.sleep(3_000)
        val before = app.game.game
        Thread.sleep(2_000)
        assertEquals("nobody plays under the chooser", before, app.game.game)
        compose.onNodeWithTag("theme-done").performClick()
        waitFor("the game to go on") { app.game.game != before }
    }

    /** The board, all four pads, the prompt and the die are in sight at once, and pictures of every screen. */
    @Test
    fun everyScreenAtThisSize() {
        val folder = File(app.getExternalFilesDir(null), "aiDevTest").apply { deleteRecursively(); mkdirs() }
        fun picture(name: String) {
            compose.waitForIdle()
            Thread.sleep(900)
            File(folder, "$name.png").outputStream().use { instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val four = Ludo.newGame(Rules(Mode.FOUR), setOf(LudoColor.GREEN, LudoColor.BLUE)).let { new ->
            new.copy(players = new.players.map { it.copy(tokens = listOf(3, 20, -1, 53)) })
        }
        instrumentation.runOnMainSync { app.boardTheme.setBoard(BoardThemes.all.first()) }
        open(four)
        waitFor("the die") { shown("roll") }
        val dark = app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val look = if (dark) "dark" else "light"
        picture("$look-1-game")
        val hidden = (listOf("board", "prompt", "roll") + LudoColor.entries.map { "pad-${it.name}" }).filter { tag ->
            val node = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
            val seen = node.boundsInWindow
            seen.width < node.size.width - 1 || seen.height < node.size.height - 1
        }
        compose.onNodeWithTag("open-themes").performClick()
        waitFor("the chooser") { shown("theme-chooser") }
        picture("$look-2-chooser")
        assertBoardsInSight()
        val config = app.resources.configuration
        if (config.fontScale < 1.3f && config.screenWidthDp > config.screenHeightDp) assertTrue("the backgrounds are cut off", wholeInSight("bg-wood"))
        compose.onNodeWithTag("theme-dice").performClick()
        waitFor("the dice") { shown("dice-chooser") }
        picture("$look-2-dice")
        if (config.fontScale < 1.3f && config.screenHeightDp >= 800) assertTrue("colours are hidden", wholeInSight("dice-color-maroon"))
        scenario?.close()
        open(state(listOf(56, 57, 57, 57), listOf(0, 10, -1, -1)), 1)
        click("roll")
        waitFor("the win") { app.game.game?.phase == Phase.OVER && settled() }
        Thread.sleep(1_500)
        picture("$look-3-win")
        scenario?.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("the first screen") { shown("start") }
        picture("$look-4-setup")
        // Names and rules open together: the board is still there (LD-008). Large text may take its room.
        if (app.resources.configuration.fontScale < 1.3f) {
            for (tag in listOf("names", "rules")) {
                runCatching { compose.onNodeWithTag(tag).performScrollTo() }
                compose.onNodeWithTag(tag).performClick()
            }
            picture("$look-6-setup-open")
            assertTrue("the board left the first screen", shown("setup-board"))
            assertTrue("the save button is not in sight", wholeInSight("names-save"))
            compose.onNodeWithTag("names-save").performClick()
            assertTrue("the start button left the first screen", wholeInSight("start"))
        }
        compose.onNodeWithTag("settings").performClick()
        waitFor("the settings") { shown("speed") }
        picture("$look-5-settings")
        assertEquals("cut off or out of sight", emptyList<String>(), hidden)
    }

    /** Every small board is in sight, or all stand in one row that goes on to the side; none is cut off at the bottom. */
    // issue: LD-008
    private fun assertBoardsInSight() {
        fun top(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().positionInWindow.y
        val all = BoardThemes.all.map { "theme-swatch-${it.id}" }
        val oneRow = top(all.first()) == top(all.last())
        val cut = (if (oneRow) all.take(3) else all).filterNot(::wholeInSight)
        if (app.resources.configuration.fontScale < 1.3f) assertEquals("small boards cut off in the chooser", emptyList<String>(), cut)
    }

    private fun wholeInSight(tag: String): Boolean {
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        return node.boundsInWindow.width >= node.size.width - 1 && node.boundsInWindow.height >= node.size.height - 1
    }

    /** Another window comes over the game and goes: the remote still stands on the next thing to press. */
    // issue: LD-007
    @Test
    fun theFocusComesBackAfterAWindow() {
        open(state(listOf(3, 20, -1, -1), listOf(0, 10, -1, -1)), 4, 3)
        instrumentation.setInTouchMode(false)
        try {
            waitFor("the die") { settled() && shown("roll") }
            repeat(3) {
                var over: Dialog? = null
                scenario?.onActivity { activity -> over = Dialog(activity).apply { setContentView(Button(activity)); show() } }
                waitFor("the window over the game") { over?.window?.decorView?.hasWindowFocus() == true }
                instrumentation.runOnMainSync { over?.dismiss() }
                Thread.sleep(400)
                compose.waitForIdle()
            }
            val before = app.game.game
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            waitFor("one press to roll") { app.game.game != before }
        } finally {
            instrumentation.setInTouchMode(true)
        }
    }

    /** A roll is on the disk long before the 100 ms that `apply` waits: an app closed by force does not give it again. */
    // issue: LD-009
    @Test
    fun aRollIsOnTheDiskAtOnce() {
        val file = File(app.dataDir, "shared_prefs/${GameController.PREFERENCES}.xml")
        val times = List(8) {
            val game = GameController(prefs) { 6 }
            game.start(Setup(Rules(Mode.TWO), emptySet()))
            Thread.sleep(250)
            val before = file.readText()
            val from = SystemClock.uptimeMillis()
            game.roll()
            while (runCatching { file.readText() }.getOrDefault(before).let { it == before || !it.endsWith("</map>\n") }) {
                check(SystemClock.uptimeMillis() - from < WAIT_MILLIS) { "never written" }
                Thread.sleep(1)
            }
            SystemClock.uptimeMillis() - from
        }
        Log.i("KsLudoTimes", "a roll on the disk after ms: $times")
        assertTrue("written after $times ms", times.min() < 80)
    }

    /** Going through all 19 boards in the middle of a game draws only the small preview, not the board behind it. */
    // issue: LD-010
    @Test
    fun allBoardsInAGameStaySmall() {
        fun megabytes() = Debug.MemoryInfo().also(Debug::getMemoryInfo).totalPss / 1024
        open(state(listOf(3, 20, -1, -1), listOf(0, 10, -1, -1)))
        waitFor("the die") { shown("roll") }
        Thread.sleep(800)
        /** Colours on the screen in a net over the board. */
        fun boardColours(): List<Int> {
            val place = compose.onNodeWithTag("board").fetchSemanticsNode().boundsInWindow
            val screen = instrumentation.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false)
            return (1..29).flatMap { x -> (1..29).map { y -> screen.getPixel((place.left + place.width * x / 30).toInt(), (place.top + place.height * y / 30).toInt()) } }
        }
        val old = boardColours()
        compose.onNodeWithTag("open-themes").performClick()
        waitFor("the chooser") { shown("theme-chooser") }
        Thread.sleep(800)
        val start = BoardThemes.all.indexOfFirst { it.id == app.boardTheme.current.id }
        val before = megabytes()
        val along = BoardThemes.all.map {
            compose.onNodeWithTag("theme-next").performClick()
            repeat(4) {
                compose.mainClock.advanceTimeBy(100)
                Thread.sleep(90)
            }
            megabytes()
        }
        Log.i("KsLudoTimes", "memory in MB with the chooser open: $before, then $along")
        // One more step, so that the board behind has something to draw when the chooser closes.
        compose.onNodeWithTag("theme-next").performClick()
        compose.onNodeWithTag("theme-done").performClick()
        waitFor("the game") { !shown("theme-chooser") }
        assertEquals(BoardThemes.all[(start + 1) % BoardThemes.all.size].id, app.boardTheme.current.id)
        waitFor("the new board on the screen") { boardColours().zip(old).count { (a, b) -> a != b } > old.size / 3 }
        // The total goes up and down with the clearing of memory; what one more board costs does not.
        val each = along.zipWithNext { a, b -> b - a }.sorted()[along.size / 2]
        assertTrue("$each MB for each board: $before, then $along", each < MOST_MEGABYTES_A_BOARD)
    }

    /** With three people the pad of the person opposite turns, the computer's never. */
    @Test
    fun thePadOfThePersonOppositeTurns() {
        open(Ludo.newGame(Rules(Mode.FOUR), setOf(LudoColor.GREEN)))
        waitFor("the die") { shown("roll") }
        val upright = app.resources.configuration.let { it.screenWidthDp <= it.screenHeightDp }
        assertEquals("Red sits opposite", upright, shown("turned-RED"))
        for (color in listOf(LudoColor.GREEN, LudoColor.BLUE, LudoColor.YELLOW)) assertTrue("$color stays upright", !shown("turned-$color"))
    }

    private fun press(key: Int) {
        instrumentation.sendKeyDownUpSync(key)
        compose.waitForIdle()
        Thread.sleep(120)
    }

    /** One picture of a real game for each board, and of the three backgrounds, for the owner's sheet. */
    @Test
    fun pictures() {
        val folder = File(app.getExternalFilesDir(null), "aiDevTest").apply { deleteRecursively(); mkdirs() }
        val game = Ludo.newGame(Rules(Mode.FOUR), emptySet()).let { new ->
            val given = mapOf(
                LudoColor.RED to listOf(3, 20, -1, 53), LudoColor.GREEN to listOf(57, 30, 9, -1),
                LudoColor.YELLOW to listOf(-1, -1, 14, 40), LudoColor.BLUE to listOf(57, 57, 57, 2),
            )
            new.copy(players = new.players.map { it.copy(tokens = given.getValue(it.color)) }, places = emptyList(), phase = Phase.MOVE, die = 2)
        }
        open(game)
        fun picture(name: String) {
            compose.waitForIdle()
            // The board is drawn off the main thread, after a short wait on the test's clock.
            repeat(8) {
                compose.waitForIdle()
                compose.mainClock.advanceTimeBy(100)
                Thread.sleep(120)
            }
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
        // Every die, in a game and in its own chooser.
        compose.onNodeWithTag("theme-dice").performClick()
        waitFor("the dice") { shown("dice-chooser") }
        for (look in DiceLook.entries) {
            instrumentation.runOnMainSync { app.dice.choose(look); app.dice.choose(DiceColor.entries[(look.ordinal + 1) % DiceColor.entries.size]) }
            picture("dice-${look.id}")
        }
    }

    /** How long each board takes to draw at the size of a phone; it is drawn once, off the main thread. */
    @Test
    fun drawingTimes() {
        bakeBoardBitmap(BoardThemes.all.first(), 1000).recycle()
        val times = BoardThemes.all.associate { theme ->
            val from = SystemClock.elapsedRealtimeNanos()
            bakeBoardBitmap(theme, 1000).recycle()
            theme.id to (SystemClock.elapsedRealtimeNanos() - from) / 1_000_000
        }
        Log.i("KsLudoTimes", "board drawing in ms: $times")
        assertTrue("slowest: ${times.maxBy { it.value }}", times.values.max() < 1_500)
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
        const val MOST_MEGABYTES_A_BOARD = 6
    }
}
