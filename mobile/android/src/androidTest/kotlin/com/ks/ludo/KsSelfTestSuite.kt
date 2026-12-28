package com.ks.ludo

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ks.ludo.engine.Dice
import com.ks.ludo.engine.GameState
import com.ks.ludo.engine.Ludo
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Mode
import com.ks.ludo.engine.Phase
import com.ks.ludo.engine.PlayerKind
import com.ks.ludo.engine.Position
import com.ks.ludo.engine.Rules
import com.ks.ludo.engine.SavedGame
import com.ks.ludo.ui.GameSpeed
import com.ks.utility.appupdate.ui.UpdateTags
import com.ks.utility.selftest.Box
import com.ks.utility.selftest.LayoutAudit
import com.ks.utility.selftest.SelfTestResult
import com.ks.utility.theme.ThemeMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/**
 * The self-test of the DEV build: the real app on a device, played through its screens, with given rolls.
 * Its result line and the steps it must hold are the suite's contract (selftest-required.json).
 */
@RunWith(AndroidJUnit4::class)
class KsSelfTestSuite {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as LudoApp
    private val prefs = app.getSharedPreferences(GameController.PREFERENCES, Context.MODE_PRIVATE)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val game get() = app.game

    /**
     * A person's own phone, not an emulator: its screen size, density and text size are never touched (the
     * home screen could be rearranged), so `u3.sizes` does not run there, and what the run changes is put back.
     */
    private val ownPhone = Build.HARDWARE !in setOf("ranchu", "goldfish")
    private var animatorScale = ""
    private var stayOn = ""

    private fun log(line: String) {
        Log.i("KsSelfTest", line)
    }

    @Test
    fun selfTest() {
        check(app.packageName.endsWith(".dev")) { "only on a DEV build, not ${app.packageName}" }
        val result = SelfTestResult("ks-ludo", "android", BuildConfig.VERSION_NAME, heartbeat = ::log, stdout = ::log)
        val out = File(app.cacheDir, "selftest/result.txt")
        var current = ""
        // `-e only u3.sizes` runs one step while something is being repaired; such a run is never a pass, for its steps are missing.
        val only = InstrumentationRegistry.getArguments().getString("only")
        fun step(id: String, body: () -> Unit) {
            if (only != null && id != only) return
            current = id
            result.progress(id)
            val from = SystemClock.uptimeMillis()
            body()
            log("step $id took ${SystemClock.uptimeMillis() - from} ms")
            result.step(id)
        }
        // The computer plays only while the app is in front: a screen that goes off in the middle of a run stops it.
        animatorScale = shellText("settings get global animator_duration_scale").trim()
        stayOn = shellText("settings get global stay_on_while_plugged_in").trim()
        shell("svc power stayon true")
        shell("input keyevent KEYCODE_WAKEUP")
        startedAt = SystemClock.uptimeMillis()
        // Twice as fast: the pace itself is checked by LifelikeBoardTest, and this run has 240 s for everything.
        instrumentation.runOnMainSync { app.speed.set(GameSpeed.FASTEST) }
        val watchdog = watchdog { current }
        try {
            step("permissions.updates-only", ::permissions)
            step("setup.modes", ::setupModes)
            step("game.capture", ::capture)
            step("game.safe-star", ::safeStar)
            step("game.three-sixes", ::threeSixes)
            step("game.team", ::team)
            step("game.computer", ::computer)
            step("game.save-resume", ::saveResume)
            step("game.win-rematch", ::winRematch)
            step("game.names", ::names)
            step("game.whole", ::wholeGame)
            step("updates.off", ::updatesOff)
            step("u1.language", ::language)
            step("u2.theme", ::theme)
            if (ownPhone) log("u3.sizes not run: a person's own phone") else step("u3.sizes", ::sizes)
            step("u4.upgrade", ::upgrade)
            result.pass(out)
        } catch (e: Throwable) {
            val shot = File(app.cacheDir, "selftest/$current.png").also { it.parentFile?.mkdirs() }
            runCatching { shot.outputStream().use { instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) } }
            result.fail(current, e.message ?: e.toString(), out, shot.path)
            throw e
        } finally {
            watchdog.interrupt()
        }
    }

    /**
     * The whole run must end inside the 240 s that `am instrument` is given. A wait that never returns
     * (the test clock never idle, a lock never given back) must show where it stands, not hang: the
     * watchdog writes every stack of the test process to the log and interrupts the test.
     */
    private fun watchdog(step: () -> String): Thread {
        val test = Thread.currentThread()
        return Thread {
            try {
                Thread.sleep(SUITE_MILLIS + 5_000)
            } catch (_: InterruptedException) {
                return@Thread
            }
            log("HANG in step ${step()} after ${SUITE_MILLIS + 5_000} ms; stacks follow")
            for ((thread, stack) in Thread.getAllStackTraces()) {
                if (thread.name == "main" || thread === test || thread.name.startsWith("Instr") || thread.name.contains("Test")) {
                    log("thread ${thread.name}: ${stack.take(25).joinToString(" <- ")}")
                }
            }
            test.interrupt()
        }.apply {
            isDaemon = true
            name = "selftest-watchdog"
            start()
        }
    }

    /** Uptime, not the clock of the day: a host that sleeps, or a clock that is set, must not use up the suite's time. */
    private var startedAt = 0L

    /** Fails with the place instead of running into the time `am instrument` is given. */
    private fun withinTime(what: String) {
        check(SystemClock.uptimeMillis() - startedAt < SUITE_MILLIS) { "the self-test passed its $SUITE_MILLIS ms at: $what" }
    }

    @After
    fun putBack() {
        scenario?.close()
        if (!ownPhone) {
            shell("wm size reset")
            shell("wm density reset")
        }
        putAnimatorBack()
        shell("settings put global stay_on_while_plugged_in ${stayOn.toIntOrNull() ?: 0}")
        instrumentation.runOnMainSync {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
            app.theme.set(ThemeMode.SYSTEM)
        }
        prefs.edit().clear().commit()
    }

    // ---- the steps

    /** The updater's two and no other; the Google Play build's "none" is checked by checkNoInternetPlay. */
    private fun permissions() {
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        val asked = info.requestedPermissions.orEmpty().filterNot { it.startsWith(app.packageName) }
        assertEquals(setOf("android.permission.INTERNET", "android.permission.REQUEST_INSTALL_PACKAGES"), asked.toSet())
    }

    /** Looking for updates is off in a new app, can be turned on and off, and a DEV build asks nobody. */
    private fun updatesOff() {
        val saved = app.getSharedPreferences("updates", Context.MODE_PRIVATE)
        launch()
        assertNull("nothing was asked", saved.getString("update.lastAttempt", null))
        openSettings()
        compose.onNodeWithTag(UpdateTags.AUTOMATIC).performScrollTo().assertIsOff()
        tap(UpdateTags.AUTOMATIC)
        compose.onNodeWithTag(UpdateTags.AUTOMATIC).assertIsOn()
        tap(UpdateTags.AUTOMATIC)
        compose.onNodeWithTag(UpdateTags.AUTOMATIC).assertIsOff()
        tap(UpdateTags.CHECK)
        waitFor("the answer") { shown(UpdateTags.STATUS) }
        assertNull("a DEV build asks nobody", saved.getString("update.lastAttempt", null))
    }

    /** Every mode and start, through the setup screen. */
    private fun setupModes() {
        for ((mode, out) in Mode.entries.zip(Rules.startChoices)) {
            launch()
            tap("mode-${mode.name}")
            if (!shown("out-$out")) tap("rules")
            tap("out-$out")
            compose.onNodeWithTag("mode-${mode.name}").assertIsSelected()
            tap("start")
            waitFor("the game") { game.game != null && shown("board") }
            val state = checkNotNull(game.game)
            assertEquals(mode, state.rules.mode)
            for (p in state.players) {
                assertEquals(out, p.tokens.count { it == Position.FIRST })
                assertEquals(p.color != LudoColor.RED, p.kind == PlayerKind.COMPUTER)
            }
            for (color in LudoColor.entries) assertEquals(color in mode.colors, shown("pad-${color.name}"))
        }
        // The same choices are there next time.
        launch(keep = true)
        compose.onNodeWithTag("mode-${Mode.entries.last().name}").assertIsSelected()
    }

    private fun capture() {
        open(state(Mode.TWO, RED to listOf(1, 20, -1, -1), YELLOW to listOf(29, -1, -1, -1)), 2)
        roll()
        token(0)
        assertEquals(Position.YARD, tokens(YELLOW)[0])
        assertEquals("a capture rolls again", RED, game.game?.turn)
        assertText(app.getString(R.string.event_captured, app.getString(R.string.color_red), app.getString(R.string.color_yellow)))
    }

    private fun safeStar() {
        // Red lands on the star where Yellow stands.
        open(state(Mode.TWO, RED to listOf(6, 20, -1, -1), YELLOW to listOf(34, -1, -1, -1)), 2)
        roll()
        token(0)
        assertEquals(8, tokens(RED)[0])
        assertEquals(34, tokens(YELLOW)[0])
        assertEquals(YELLOW, game.game?.turn)
    }

    private fun threeSixes() {
        open(state(Mode.TWO, RED to listOf(0, 20, -1, -1), YELLOW to listOf(0, -1, -1, -1)), 6, 6, 6)
        repeat(2) {
            roll()
            token(0)
        }
        roll()
        assertEquals(listOf(12, 20, -1, -1), tokens(RED))
        assertEquals(YELLOW, game.game?.turn)
        assertText(app.getString(R.string.event_three_sixes, app.getString(R.string.color_red)))
    }

    /** Partners do not capture each other; a player who is home plays for the partner. */
    private fun team() {
        open(state(Mode.TEAMS, RED to listOf(1, 20, -1, -1), YELLOW to listOf(29, -1, -1, -1)), 2)
        roll()
        token(0)
        assertEquals(29, tokens(YELLOW)[0])
        assertEquals(GREEN, game.game?.turn)

        open(state(Mode.TEAMS, RED to listOf(57, 57, 57, 56), YELLOW to listOf(5, 10, -1, -1)), 1, 4)
        roll()
        waitFor("the token home") { game.game?.player(RED)?.isHome == true && settled() }
        roll()
        token(1)
        assertEquals(listOf(5, 14, -1, -1), tokens(YELLOW))
        assertEquals(GREEN, game.game?.turn)
    }

    private fun computer() {
        val before = state(Mode.TWO, RED to listOf(0, -1, -1, -1), YELLOW to listOf(0, 10, -1, -1), computers = setOf(YELLOW))
        open(before.copy(turn = YELLOW), 3)
        waitFor("the computer's move") { game.game?.turn == RED && settled() }
        assertEquals("one token went 3", 0 + 10 + 3 - 1 - 1, tokens(YELLOW).sum())
    }

    /** A new controller reads the save from the disk, as a new process does; the roll on the table stays the roll. */
    private fun saveResume() {
        open(state(Mode.TWO, RED to listOf(3, 20, -1, -1), YELLOW to listOf(0, -1, -1, -1)), 4)
        roll()
        val before = game.game
        assertEquals(Phase.MOVE, before?.phase)
        prefs.edit().commit()
        launch(keep = true)
        assertEquals(before, game.game)
        tap("resume")
        token(0)
        assertEquals(7, tokens(RED)[0])
        // A rotation keeps the game too.
        scenario?.recreate()
        waitFor("the board") { shown("board") }
        assertEquals(7, tokens(RED)[0])
    }

    private fun winRematch() {
        open(state(Mode.TWO, RED to listOf(57, 57, 57, 55), YELLOW to listOf(0, -1, -1, -1)), 2)
        roll()
        val won = app.getString(R.string.over_winner, app.getString(R.string.color_red))
        waitFor("the result") { compose.onAllNodesWithText(won).fetchSemanticsNodes().isNotEmpty() }
        assertNull("a finished game is not offered again", prefs.getString(GameController.KEY_GAME, null))
        compose.onNodeWithText(app.getString(R.string.over_again)).performClick()
        waitFor("the rematch") { game.game?.phase == Phase.ROLL && settled() }
        assertEquals(listOf(0, -1, -1, -1), tokens(RED))
        assertEquals(Mode.TWO, game.game?.rules?.mode)
    }

    /** Own names: typed on the setup screen, then in play, after save and continue, and in the rematch. */
    private fun names() {
        // Counted with the phone's own data, which the unit tests do not have.
        val family = "👨‍👩‍👧"
        assertEquals(family.repeat(8), NameRule().clean(family.repeat(9)))
        assertEquals("कि".repeat(8), NameRule().clean("कि".repeat(9)))

        launch()
        tap("mode-${Mode.FOUR.name}")
        tap("seat-GREEN")
        tap("seat-YELLOW")
        tap("seat-BLUE")
        tap("names")
        type("RED", "Alexandria")
        assertTrue("extra letters are left out", field("RED") == "Alexandr")
        compose.onNodeWithTag("name-RED").performImeAction()
        waitFor("the next name") { compose.onNodeWithTag("name-GREEN").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true }
        type("GREEN", "प्रिया")
        type("BLUE", "Ravi")
        compose.onNodeWithTag("name-BLUE").performImeAction()
        // The fields follow the seats, so Yellow's is the last and closes the keyboard.
        waitFor("the last name") { compose.onNodeWithTag("name-YELLOW").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true }
        // The computer takes Blue's seat and gives it back: the name waited.
        tap("seat-BLUE")
        waitFor("no field for the computer") { !shown("name-BLUE") }
        tap("seat-BLUE")
        waitFor("the field again") { shown("name-BLUE") }
        assertEquals("Ravi", field("BLUE"))
        tap("seat-BLUE")
        // Start waits until the names are saved, and the screen says that they are.
        assertFalse("start beside unsaved names", shown("start"))
        tap("names-save")
        waitFor("names saved") { shown("names-saved") && !shown("name-RED") }
        tap("start")
        waitFor("the board") { shown("board") }

        fun inPlay() {
            assertPad("RED", "Alexandr", "Alexandr, Red")
            assertPad("GREEN", "प्रिया", "प्रिया, Green")
            assertPad("YELLOW", "Yellow", "Yellow")
            assertPad("BLUE", "Blue", "Blue")
            assertText(app.getString(R.string.game_roll, "Alexandr"))
        }
        inPlay()
        prefs.edit().commit()
        launch(keep = true)
        assertText("Alexandr")
        tap("names")
        assertEquals(listOf("Alexandr", "प्रिया", ""), listOf("RED", "GREEN", "YELLOW").map(::field))
        // New names count for the game that goes on, also after the app was closed (LD-012); Done saves as well.
        type("YELLOW", "Asha")
        compose.onNodeWithTag("name-YELLOW").performImeAction()
        waitFor("names saved") { shown("names-saved") }
        launch(keep = true)
        tap("resume")
        waitFor("the board") { shown("board") }
        assertPad("YELLOW", "Asha", "Asha, Yellow")
        launch(keep = true)
        tap("names")
        compose.onNodeWithTag("name-YELLOW").performTextClearance()
        tap("names-save")
        waitFor("names saved") { shown("names-saved") }
        tap("resume")
        waitFor("the board") { shown("board") }
        inPlay()

        // The same people near the end of a game; the names stay as they were saved.
        val end = state(Mode.TWO, RED to listOf(57, 57, 57, 55), YELLOW to listOf(0, -1, -1, -1))
        prefs.edit().putString(GameController.KEY_GAME, SavedGame.write(end)).commit()
        launch(keep = true, dice = given(2))
        tap("resume")
        roll()
        assertText(app.getString(R.string.over_winner, "Alexandr"))
        compose.onNodeWithText(app.getString(R.string.over_again)).performClick()
        waitFor("the rematch") { game.game?.phase == Phase.ROLL && settled() }
        assertPad("RED", "Alexandr", "Alexandr, Red")
        assertPad("YELLOW", "Yellow", "Yellow")
    }

    private fun type(color: String, text: String) {
        val node = compose.onNodeWithTag("name-$color")
        node.performScrollTo()
        node.performTextInput(text)
        compose.waitForIdle()
    }

    private fun field(color: String): String? =
        compose.onNodeWithTag("name-$color").fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    /** A pad shows [name], and a screen reader hears [spoken]. */
    private fun assertPad(color: String, name: String, spoken: String) {
        val pad = compose.onNodeWithTag("pad-$color", useUnmergedTree = true).fetchSemanticsNode()
        val nodes = generateSequence(listOf(pad)) { level -> level.flatMap { it.children }.ifEmpty { null } }.flatten().toList()
        assertTrue("$color shows $name", nodes.any { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == name } == true })
        assertTrue("$color is said as $spoken", nodes.any { n -> n.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith("$spoken, ") } == true })
    }

    /** A person (the test) against three computers, every roll and move on the screen, to the end. */
    private fun wholeGame() {
        // Rolls of a short game: 280 in all until the last place is known, where others need over 500.
        val random = Random(1805)
        prefs.edit().clear().commit()
        launch(keep = true, dice = { random.nextInt(1, 7) })
        if (!shown("out-4")) tap("rules")
        tap("out-4")
        tap("start")
        waitFor("the game") { shown("board") }
        shell("settings put global animator_duration_scale 0")
        val end = SystemClock.uptimeMillis() + WHOLE_GAME_MILLIS
        var mine = 0
        var seen = game.game
        var since = SystemClock.uptimeMillis()
        while (game.game?.phase != Phase.OVER) {
            if (game.game != seen) {
                seen = game.game
                since = SystemClock.uptimeMillis()
            } else if (SystemClock.uptimeMillis() - since > STALL_MILLIS) {
                // Nobody moved for a while: say what the screen and the activity are doing.
                since = SystemClock.uptimeMillis()
                var lifecycle = "no activity"
                scenario?.onActivity { lifecycle = it.lifecycle.currentState.name }
                log("STALL at ${game.game?.turn} ${game.game?.phase}: activity $lifecycle, settled=${settled()}, ${shellText("dumpsys power").lines().filter { 'W' in it && "mWakefulness=" in it || "mHoldingDisplay" in it }.joinToString("; ")}")
            }
            check(SystemClock.uptimeMillis() < end) { "no end in time: ${game.game}" }
            withinTime("the whole game, ${game.game?.phase}")
            val state = checkNotNull(game.game)
            if (state.turn != RED || !settled()) {
                runCatching { compose.waitForIdle() }
                runCatching { compose.mainClock.advanceTimeBy(200) }
                Thread.sleep(5)
                continue
            }
            if (state.phase == Phase.ROLL && shown("roll")) {
                compose.onNodeWithTag("roll", useUnmergedTree = true).performClick()
                mine++
            } else {
                Ludo.distinctMoves(state).takeIf { it.size > 1 }?.maxBy { state.player(RED).tokens[it] }?.let {
                    if (shown("token-$it")) compose.onNodeWithTag("token-$it").performClick()
                }
            }
            compose.waitForIdle()
            runCatching { compose.mainClock.advanceTimeBy(200) }
        }
        waitFor("the result") { compose.onAllNodesWithText(app.getString(R.string.over_again)).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("rolled $mine times", mine > 10)
        log("a whole game: $mine rolls by hand, places ${game.game?.places}")
        // The screens after it are looked at with the animations the owner has.
        putAnimatorBack()
    }

    /** U1: Hindi everywhere, nothing left in English, nothing cut off; then English again. */
    private fun language() {
        for ((tag, name) in listOf("hi" to "पचीसी लूडो", "en" to "Pachisi Ludo")) {
            launch()
            openSettings()
            tap("language-$tag")
            val wanted = if (tag == "hi") "सेटिंग्स" else "Settings"
            waitFor(wanted) { compose.onAllNodesWithText(wanted).fetchSemanticsNodes().isNotEmpty() }
            everyScreen("$tag ") { texts ->
                val english = LayoutAudit.englishInHindi(texts, allowed = listOf("English"))
                if (tag == "hi") assertEquals(emptyList<String>(), english) else assertTrue(texts.none { t -> t.any { it in 'ऀ'..'ॿ' } && t != "हिंदी" })
            }
            launch(keep = true)
            compose.onNodeWithText(name).assertExists()
        }
    }

    /** U2: light and dark from the setting, at once and after a restart. */
    private fun theme() {
        for (mode in listOf(ThemeMode.DARK, ThemeMode.LIGHT)) {
            launch()
            openSettings()
            tap("theme-$mode")
            waitFor("$mode") { night() == (mode == ThemeMode.DARK) }
            launch()
            assertEquals(mode == ThemeMode.DARK, night())
            everyScreen("$mode ")
        }
    }

    private fun putAnimatorBack() {
        if (animatorScale.toFloatOrNull() == null) shell("settings delete global animator_duration_scale")
        else shell("settings put global animator_duration_scale $animatorScale")
    }

    /**
     * U3: a small phone, a small phone on its side, a tablet both ways, and large text, also on the small phone;
     * with the widest names.
     * At large text the settings fields' own labels reached out of the field.
     */
    // issue: LD-002
    private fun sizes() {
        for ((size, density) in listOf("720x1280" to 360, "1280x720" to 320, "1600x2560" to 320, "2560x1600" to 320)) {
            scenario?.close()
            scenario = null
            shell("wm size $size")
            shell("wm density $density")
            Thread.sleep(1_500)
            everyScreen("$size ", names = WIDE_NAMES)
        }
        shell("wm size reset")
        shell("wm density reset")
        shell("settings put system font_scale 1.5")
        try {
            Thread.sleep(1_500)
            everyScreen("large text ", names = WIDE_NAMES)
            shell("wm size 720x1280")
            shell("wm density 360")
            Thread.sleep(1_500)
            everyScreen("720x1280 with large text ", names = WIDE_NAMES)
        } finally {
            shell("wm size reset")
            shell("wm density reset")
            shell("settings put system font_scale 1.0")
        }
    }

    /** U4: what version 1 left on the phone (the first release) opens unchanged; a damaged save is no crash. */
    private fun upgrade() {
        val text = instrumentation.context.assets.open("save-v1.txt").bufferedReader().readText()
        prefs.edit().clear().putString("game", text).putString("setup", text).putStringSet("computers", setOf("GREEN", "BLUE")).commit()
        launch(keep = true)
        val state = checkNotNull(game.inProgress)
        assertEquals(text.trim(), SavedGame.write(state).trim())
        assertEquals(Mode.TEAMS, game.setup.rules.mode)
        assertEquals(setOf(GREEN, BLUE), game.setup.computers)
        assertEquals("no names before there were any", emptyMap<LudoColor, String>(), game.setup.names)
        tap("resume")
        waitFor("the board") { shown("board") }
        prefs.edit().clear().putString("game", "pachisi-ludo 99\n???").putString("setup", "x").commit()
        launch(keep = true)
        assertNull(game.game)
        assertEquals(Setup(), game.setup)
    }

    // ---- helpers

    private fun state(mode: Mode, vararg tokens: Pair<LudoColor, List<Int>>, computers: Set<LudoColor> = emptySet()): GameState {
        val new = Ludo.newGame(Rules(mode), computers)
        val given = tokens.toMap()
        val players = new.players.map { p -> given[p.color]?.let { p.copy(tokens = it) } ?: p }
        return new.copy(players = players, places = players.filter { it.isHome }.map { it.color })
    }

    /** Starts the app on [state], from the setup screen, with these rolls to come. */
    private fun open(state: GameState, vararg rolls: Int, names: Set<String> = emptySet()) {
        val text = SavedGame.write(state)
        prefs.edit().clear().putString(GameController.KEY_GAME, text).putString("setup", text).putStringSet("names", names).commit()
        launch(keep = true, dice = given(*rolls))
        tap("resume")
        waitFor("the board") { shown("board") }
    }

    private fun given(vararg rolls: Int): Dice = rolls.iterator().let { next -> Dice { if (next.hasNext()) next.nextInt() else 1 } }

    /** Starts the app again; unless [keep], as if just installed. A new controller reads what is saved. */
    private fun launch(keep: Boolean = false, dice: Dice? = null) {
        scenario?.close()
        if (!keep) prefs.edit().clear().commit()
        instrumentation.runOnMainSync { app.game = GameController(prefs, dice ?: given()) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("the first screen") { shown("start") }
    }

    private fun openSettings() {
        compose.onNodeWithTag("settings").performClick()
        waitFor("the settings") { shown("theme") }
    }

    private fun tokens(color: LudoColor): List<Int> = checkNotNull(game.game).player(color).tokens
    private fun settled(): Boolean = game.shown.let { it == null || it.id <= game.settled }
    private fun night(): Boolean {
        var night = false
        scenario?.onActivity { night = it.resources.configuration.isNightModeActiveCompat }
        return night
    }

    private val android.content.res.Configuration.isNightModeActiveCompat
        get() = uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES

    private fun shown(tag: String): Boolean = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(what: String, condition: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + WAIT_MILLIS
        while (true) {
            // Between two activities there is no screen to ask for a moment.
            if (runCatching { condition() }.getOrDefault(false)) return
            check(SystemClock.uptimeMillis() < end) { "waited for $what; ${game.game}" }
            withinTime("waiting for $what")
            runCatching { compose.waitForIdle() }
            runCatching { compose.mainClock.advanceTimeBy(100) }
            Thread.sleep(20)
        }
    }

    private fun tap(tag: String) {
        waitFor(tag) { shown(tag) }
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true)
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
    }

    private fun roll() {
        waitFor("the die") { settled() && shown("roll") }
        val before = game.shown?.id
        compose.onNodeWithTag("roll", useUnmergedTree = true).performClick()
        waitFor("the roll") { game.shown?.id != before && settled() }
    }

    private fun token(index: Int) {
        waitFor("token $index") { shown("token-$index") }
        val before = game.shown?.id
        compose.onNodeWithTag("token-$index").performClick()
        waitFor("the move") { game.shown?.id != before && settled() }
    }

    private fun assertText(text: String) = waitFor(text) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    /** Setup with a game to continue, the board with a choice to make, the result and the settings: checks each. */
    private fun everyScreen(where: String, names: Set<String> = emptySet(), check: (List<String>) -> Unit = {}) {
        val choice = state(Mode.TEAMS, RED to listOf(3, 20, -1, 53), GREEN to listOf(57, 30, 30, -1), BLUE to listOf(57, 57, 2, 8)).copy(phase = Phase.MOVE, die = 2)
        prefs.edit().clear().putString(GameController.KEY_GAME, SavedGame.write(choice)).putString("setup", SavedGame.write(choice))
            .putStringSet("computers", setOf("BLUE")).putStringSet("names", names).commit()
        launch(keep = true)
        audit(where + "setup", check)
        val tablet = where.startsWith("2560x1600") || where.startsWith("1600x2560")
        if (tablet) lobbyOnATablet(where)
        // Also with the names and, where they are folded, the house rules open.
        tap("names")
        if (shown("rules")) tap("rules")
        audit(where + "setup, all open", check)
        tap("names-save")
        audit(where + "setup, names saved", check)
        tap("resume")
        waitFor("the choice") { shown("token-0") }
        audit(where + "game", check)
        if (tablet) onATablet(where)
        open(state(Mode.TWO, RED to listOf(57, 57, 57, 56), YELLOW to listOf(0, -1, -1, -1)), 1, names = names)
        roll()
        waitFor("the result") { compose.onAllNodes(isRoot()).fetchSemanticsNodes().size > 1 }
        audit(where + "result", check)
        launch()
        openSettings()
        audit(where + "settings", check)
    }

    private fun place(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** On a tablet: the seats lie as the yards do, the board is a real picture beside or above them, and the start button is in sight. */
    private fun lobbyOnATablet(where: String) {
        val (red, green, blue, yellow) = listOf(RED, GREEN, BLUE, YELLOW).map { place("seat-${it.name}") }
        assertTrue("$where: the seats do not lie as the yards", red.top == green.top && blue.top == yellow.top && red.left == blue.left && green.left == yellow.left && blue.top > red.top)
        val window = compose.onAllNodes(isRoot()).fetchSemanticsNodes().first().boundsInRoot
        val board = place("setup-board")
        assertTrue("$where: the board is not beside the seats", if (window.width > window.height) board.right < red.left else board.bottom < red.top)
        assertTrue("$where: the board is only ${board.width} wide", board.width > minOf(window.width, window.height) * 0.4f)
        assertTrue("$where: the settings button is at ${place("settings").top}", place("settings").top < window.height * 0.1f)
        assertTrue("$where: no start button in sight", place("start").let { it.height > 0f && it.bottom <= window.bottom })
    }

    /** On a tablet the board takes the room there is, and each pad is level with its own yard. */
    // issue: LD-004
    private fun onATablet(where: String) {
        val board = place("board")
        for (color in LudoColor.entries) {
            val pad = place("pad-${color.name}")
            val low = color == LudoColor.YELLOW || color == BLUE
            assertTrue("$where: the pad of $color is not beside its yard", if (low) pad.bottom > board.center.y else pad.top < board.center.y)
        }
        val window = compose.onAllNodes(isRoot()).fetchSemanticsNodes().first().boundsInRoot
        if (window.height > window.width) assertTrue("$where: the board is ${board.width} of ${window.width}", board.width > window.width * 0.9f)
    }

    /** Nothing outside the window, squeezed, or cut off, on every window of the screen; then [check] on all texts. */
    private fun audit(where: String, check: (List<String>) -> Unit) {
        compose.waitForIdle()
        val texts = mutableListOf<String>()
        for (root in compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()) {
            val window = root.boundsInRoot.let { Box("window", it.left, it.top, it.right, it.bottom) }
            fun box(node: SemanticsNode): Box = node.boundsInRoot.let { b ->
                // Siblings may overlap on purpose (token targets on the board), so only their place is checked.
                Box(node.config.getOrNull(SemanticsProperties.TestTag) ?: node.name(), b.left, b.top, b.right, b.bottom, node.children.filter { it.isVisible() }.map(::box), layered = true)
            }
            val issues = LayoutAudit.audit(window, box(root))
            assertTrue("$where: ${issues.joinToString("; ")}", issues.isEmpty())
            fun visit(node: SemanticsNode) {
                node.config.getOrNull(SemanticsProperties.Text)?.forEach { texts += it.text }
                node.config.getOrNull(SemanticsProperties.ContentDescription)?.let { texts += it }
                node.config.getOrNull(SemanticsProperties.StateDescription)?.let { texts += it }
                val layouts = mutableListOf<TextLayoutResult>()
                node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
                for (layout in layouts) {
                    // A node scrolled out of sight has no bounds at all.
                    val cut = layout.cutOff(node.boundsInRoot.width.takeIf { it > 0f } ?: Float.MAX_VALUE)
                    assertNull("$where: cut off: ${layout.layoutInput.text} (size=${layout.size} lines=${layout.lineCount})", cut)
                    val words = layout.layoutInput.text.split(' ').size
                    assertTrue("$where: broken inside words: ${layout.layoutInput.text}", layout.lineCount <= words)
                }
                node.children.forEach(::visit)
            }
            visit(root)
        }
        check(texts.filter { it.isNotBlank() })
    }

    private fun SemanticsNode.name(): String = config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
        ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: "node $id"

    /** Scrolled out of sight (no bounds) or just a sliver at the edge of the list. */
    private fun SemanticsNode.isVisible(): Boolean = boundsInRoot.let { it.width > 0 && it.height >= size.height * 0.5f }

    private fun shell(command: String) {
        shellText(command)
    }

    private fun shellText(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { String(it.readBytes()) }

    private companion object {
        val RED = LudoColor.RED
        val GREEN = LudoColor.GREEN
        val YELLOW = LudoColor.YELLOW
        val BLUE = LudoColor.BLUE

        /** Eight of the widest letters, and eight emoji. */
        val WIDE_NAMES = setOf("RED=WWWWWWWW", "GREEN=MMMMMMMM", "YELLOW=" + "😀".repeat(8), "BLUE=Priyanka")
        const val WAIT_MILLIS = 15_000L
        const val WHOLE_GAME_MILLIS = 120_000L
        const val STALL_MILLIS = 10_000L

        /** All 16 steps; `am instrument` is given 240 s (the suite's rule), the rest is for the result line. */
        const val SUITE_MILLIS = 225_000L
    }
}
