---
type: Playbook
title: Testing
description: The unit tests, the device self-test with its required steps, and the commands to run before a release.
tags: [testing, self-test, android]
---

# Testing

Run every Gradle command through the suite's build lock (`../scripts/quiet-build.sh`), and the emulator only under its device lock (`../scripts/ks-lock.sh --device emulator`).

| What | Command |
|---|---|
| Rules: every position with every roll, each rule, whole games with every combination of rules, damaged saves | `./gradlew :shared:test` |
| Events for sound and effects: capture by and of a person, a token home, the win (`EventsTest`) | `./gradlew :shared:test` |
| App: fair die, tokens never hide each other, the 8 characters of a name, saves with and without names; every sound is short, not silent and never clips, the WAV header (`SynthTest`) | `./gradlew :mobile:android:testDebugUnitTest` |
| Pen and finger: at once or on lifting, a small slide, a cancelled touch, a resting hand (`QuickTapTest`, on a device or the emulator) | `am instrument` as below, with `-e class com.ks.ludo.QuickTapTest` |
| The lifelike board on a device (`LifelikeBoardTest`): a tap in the middle of a roll, a move, a capture and the computer's turn (`LD-005`); a remote in the game and in the board chooser (`LD-006`); the game speeds; the game waits under the chooser; everything in sight at the size of the window (`everyScreenAtThisSize`, run once for each `wm size` and `wm density`); pictures of all boards; the die chosen in a game is kept (`theDieCanBeChosen`) | `am instrument` as below, with `-e class com.ks.ludo.LifelikeBoardTest` |
| Boards and dice: every structure is there, colours stay readable on every board, a flat die ends on its roll (`BoardThemesTest`, `DiceStyleTest`) | `./gradlew :mobile:android:testDebugUnitTest` |
| Die, game speed and layout arithmetic (`DieMotionTest`, `GameSpeedTest`, `LifelikeMotionTest`) | `./gradlew :mobile:android:testDebugUnitTest` |
| Lint (warnings are errors), language files, permission check of every build, the Google Play build compiles, all unit tests | `./gradlew check` |
| Minified DEV build | `./gradlew :mobile:android:assembleRelease -PksVariant=dev` (unsigned without signing values) |
| Device self-test | build both APKs, then run `am instrument` on the emulator (below) |
| Suite rules | `node ks-utility/typescript/tools/suite-check.mjs .` |

## What a review finds becomes a check

A review finding is closed only when a check fails without the repair and passes with it (tried on the old build, 2026-12-26, for the pads, the small boards and the save), or when it is written here why not. The next review looks at the repairs and at what no machine can judge; it does not look for the same kind of fault again.

| Found in the review of 1.3.0 (2026-12-26) | Why no test saw it | The check now |
|---|---|---|
| Only the name of a top pad turned, also the computer's | The test held the rule as it was built and never asked who sits there; the pictures had one person at the top and nobody looked from the other side | `thePadOfThePersonOppositeTurns`, `LifelikeMotionTest` |
| Small boards cut off in the chooser | The test took a picture of the chooser and asserted nothing about it | `assertBoardsInSight` in `everyScreenAtThisSize`, at every screen shape |
| No focus after a floating window (seen in the code only) | The remote test failed once on a phone while a video floated over the game, and passed on the next runs; it was noted, not explained | `theFocusComesBackAfterAWindow`; it passes without the repair too, so the fault itself was never reproduced and the repair is a precaution |
| A forced stop within 100 ms could give a roll again | Written down as not proven, not tried | `aRollIsOnTheDiskAtOnce` |
| No board on the first screen with names and rules open | Each was opened alone, never both | `everyScreenAtThisSize` opens both |
| Another spelling of "version" in Hindi | The language check knows words to avoid, not other spellings of the right one | All texts compared with `hindi-terms.json` by hand; the check itself belongs in ks-utility |
| Boards drawn at full size behind the chooser, over 520 MB on the tablet | Its memory was measured with one board, never after going through all | `allBoardsInAGameStaySmall`: 2 MB more for each board, 14 to 15 MB before the repair (at the size of the tablet) |

Three rules follow from it: a picture in a test always comes with an assertion; a test that failed once is explained before the version is called ready; what the hand-over lists as "not proven" is tried before the review, not left to it.

## Device self-test

The self-test runs on real devices (or the headless emulator) before a tag, never on GitHub: `release.yml` builds and signs only (owner, 2026-12-17).

`KsSelfTestSuite` (in the test APK only, never in the app) plays the real DEV build through its screens with given rolls and prints one `KS_SELFTEST` line to the log (tag `KsSelfTest`). `selftest-required.json` lists the steps it must hold: only the updater's two permissions, looking for updates off until it is turned on (`updates.off`), every mode and start, capture, star, three sixes, teams, the computer's turn, save and continue, win and play again, own names (`game.names`: typed on the screen, in play, after save and continue and in the rematch, and the colour for an empty one), a whole game, and the four checks every app has:

- `u1.language`: every screen in Hindi with no English left, and in English; no text cut off or broken inside a word.
- `u2.theme`: light and dark from the setting, also after a restart.
- `u3.sizes`: a small phone upright and on its side, a tablet both ways, and large text, also on the small phone; with the widest names.
- `u4.upgrade`: the save and settings of version 1 (`androidTest/assets/save-v1.txt`) open unchanged, without names; a damaged save is ignored.

### Running it on the emulator

On the suite's Mac the emulator is shared, so the build and the run are two separate steps and the build never happens inside the emulator's lock (a build that waits for the build lock while holding the emulator lock blocks every worker that holds the build lock and waits for the emulator):

1. Outside any emulator lock: `../scripts/quiet-build.sh ./gradlew :mobile:android:assembleDebug :mobile:android:assembleDebugAndroidTest -PksVariant=dev`.
2. In one round under `../scripts/ks-lock.sh --device emulator -- <script>`: start the headless `ks-phone-36`, `adb -s <serial> install -r -t` both APKs, then `timeout 240 adb -s <serial> shell am instrument -w -e class com.ks.ludo.KsSelfTestSuite com.ks.ludo.dev.test/androidx.test.runner.AndroidJUnitRunner`, then stop the emulator. Always pass `-s`: a phone on the same `adb` server is never used.
3. Hold the Mac awake for the whole round (`caffeinate -i -w $$` at the top of the round script). An idle Mac sleeps in the middle of a headless round, the host's timers (`timeout 240`) stand still while it sleeps, and the emulator's clock jumps when it wakes: a one-second test then takes a quarter of an hour of wall time. The suite measures its own time with the uptime clock for that reason.
4. On a busy computer Android's own "System UI isn't responding" window can cover the app: `adb shell settings put global hide_error_dialogs 1` for the run, and `settings delete global hide_error_dialogs` afterwards.

`-e only u3.sizes` runs one step alone, to look at a repair; the whole run comes after it. The suite plays at 2× speed.

Every `am instrument` is capped at 240 s. The suite keeps to it itself: after 225 s a step that waits fails with its name (`withinTime`), and a watchdog thread writes the stacks of the test process to the log (`HANG in step …`) and interrupts the test, so a hang is a failed step with a cause and never a run that has to be killed. Each step logs its time (`step <id> took … ms`).

`TextCutOffTest` runs in seconds and checks the measure the suite uses for "no text cut off" (`TextCutOff.kt`): it finds a text that is too narrow, too low or ellipsized, and leaves a short text with room to spare alone. `TextLayoutResult.hasVisualOverflow` is not used for this: read through semantics it is true for every text that is narrower than its room.

Check a result: `adb logcat -d -v raw -s KsSelfTest | grep '^KS_SELFTEST ' > result.txt`, then `node ks-utility/typescript/tools/run-selftest.mjs --result result.txt --app ks-ludo --required selftest-required.json`.
