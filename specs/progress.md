# Progress

- Initialized 2026-12-16 via `new-app.mjs` (`kotlin`, platforms: `android`).
- 2026-12-16: version 1 written: rules engine, all screens, English and Hindi, saved game, device self-test.
- 2026-12-18: sound (made in code) and celebrations: hiss on captures, sparks and a chime for a token home, fanfare and confetti for the win, sound on/off; branch `feat/sound-and-celebrations`, proposed as 1.1.0.
- 2026-12-19: the shared updater of ks-utility 0.33.0 in the GitHub build (D67), branch `feat/d67-updater`, released in 1.2.0. The device self-test passes all 16 steps on the headless `ks-phone-36` (126 s); the Google Play build has no permission and no updater code. The shrunk production variant, as version 1.0.0 with a throwaway key on the emulator, found 1.1.0 in the real list, asked for the permission and went on after it; the download then ended with "HTTP 404", as it must: 1.1.0 has no `SHA256SUMS.sig`.
- 2026-12-20: pen, touch and the tablet (`LD-003`, `LD-004`, [Screens](screens.md)) together with the updater on the branch `feat/tablet-and-updater`, released in 1.2.0. Looked at on an Android tablet, upright and on its side, in English and Hindi, light and dark, at normal and 1.3 times text. The updater's section and its pop-up there too, with a pen, both ways up, in both languages: a trial build that called itself 1.0.0 found 1.1.0 in the real list; nothing was installed from it.
- 2026-12-20: 1.2.0 released. The first update from inside the app is the one after it: not proven yet.
- 2026-12-25: the lifelike board (Spec 18) on the branch `feat/spec18-lifelike-board`: 19 boards, tokens in theme shapes, the rolling die, new sounds, the game speed; meant for 1.3.0. Waits for the round on the real Pixel and the owner's yes.
- 2026-12-26: 1.3.0 reviewed three times by a second reviewer (last answer: OK) and tested on a phone (Android 17) and a 12.7-inch tablet (Android 16); approved by the owner for Android. Not proven before the release: the update from inside the app, sounds by ear.
- 2026-12-28: 1.4.0 on the branch `fix/extra-roll`: a six that cannot be played ends the turn, nine new boards, nine dice in thirteen colours, a cup for the win, the hiss is back, clearer settings, a Save button for names; ks-utility 0.39.0. Reviewed by a second reviewer, repaired, looked at and accepted by the owner on the tablet. Not proven before the release: the update from 1.3.0 inside the app.
- 2026-12-17: people can use their own names ([Screens](screens.md), "Names"), on the branch `feat/player-names`.

## What works

- ks-utility is pinned to `v0.33.1` (`da64a29`); the workflows are `ci.yml`, `ks-utility-bump.yml` and `release.yml` as in `ks-zipextractor` (no self-test on GitHub since 2026-12-18, no macOS job because the app is Android only). `suite-check` is clean.
- `./gradlew check` passes (37 tests of the rules, 16 of the app, lint, language files, no-permission check), and so do `assembleDebug`, `assembleDebugAndroidTest` and the minified DEV build (`assembleRelease -PksVariant=dev`).
- The device self-test passed all 15 steps of 1.1.0 on the headless `ks-phone-36` in about 125 s, twice that on a busy Mac (the whole game is 45 s of it; its rolls are those of a short game); `run-selftest.mjs` accepts its result line. `TextCutOffTest` (3 tests) passes.
- The minified DEV build, signed with a throwaway key, started on the emulator, played 8 turns, was stopped by force in a game, and "Continue game" brought back the same board; no crash in the log.
- Setup, game, settings and result were looked at in English and Hindi, light and dark, upright and on the side, by the self-test's component-tree audit and by screenshot. Nothing was wrong beyond `LD-002`.

## About the hang

The self-test never hung because of the app. The runs that "hung" were a Mac that idle-slept in the middle of a headless emulator round: the host's `timeout 240` stands still while it sleeps, and the emulator's clock jumps on wake, so a one-second test took a quarter of an hour of wall time and the suite's own deadline fired at "waiting for the roll". Changed: a round holds the Mac awake (`caffeinate -i -w $$`), and the suite measures its time with the uptime clock (see [Testing](testing.md)). Also changed, as the cause of other stalls or as hardening: the self-test's own "cut off" measure called every short Hindi text cut off (`LD-001`); `waitFor` and the whole-game loop are bounded by a 225 s suite deadline and a watchdog that writes the stacks of the test process; the screen is kept on, because the computer players stop when the app is not in front; and running `connectedDebugAndroidTest` inside the emulator lock while it waits for the build lock can block two workers on each other (build first, then one capped `am instrument`). One earlier stall in the whole-game step (before the screen was kept on) was not explained. No Compose animation without an end exists in the app.

## Next step

1. Push and merge are the orchestrator's: `feat/player-names` is ready for it.
2. When the repository is on GitHub: run CI by hand once, then a release rehearsal (`Release`, manual, DEV build) to see the self-test pass on a runner.
3. Not checked: Android versions older than 16 (the emulator is API 36), TalkBack speech.
