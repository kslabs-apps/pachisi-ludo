---
type: Policy
title: Constraints
description: The game is 100% offline, the GitHub build has an optional update check, nothing is collected, no ads; how the build enforces it.
tags: [offline, privacy, permissions]
---

# Constraints

- **100% offline gameplay, optional update check** (decision D67, 2026-12-18). The **GitHub build** has exactly two permissions, `INTERNET` and `REQUEST_INSTALL_PACKAGES`, for ks-utility's shared updater and nothing else. They, the `FileProvider` and the code are in `src/github`. The **Google Play build** (build type `play`, `src/play`) has no updater, does not hold its library, and asks for **no permission at all**.
- `checkNoInternet<Variant>` reads each merged manifest and fails `assemble`, `bundle` and `check` when it asks for anything but its own list: those two, or none for `play`. The only entry it accepts is AndroidX's own signature permission for receivers that are not exported, which grants nothing. The device self-test checks the installed app again.
- **No ads, analytics, crash reporting or accounts.** `ks-suite-check` refuses the known libraries.
- **The updater is off by default**: no request until the person presses **Check for updates** or turns the switch on; never over a game; a DEV build asks nobody (ks-utility `specs/app-update.md`).
- **Nothing about the person or the game leaves the phone.** The game and the settings are in app-private storage and left out of cloud backup and device transfer.
- **Original artwork.** Board, tokens, die and icons are drawn in code or as vector shapes for this app. No bitmap, font or sound files: the sounds are made from plain waves and noise when the app starts (`sound/Synth.kt`, about 4 s in all) and kept as small WAV files in the app's cache.
- **Dependencies:** AndroidX (activity, AppCompat, lifecycle), Compose and Material 3, and `ks-utility` (in the GitHub build its updater brings Compose Multiplatform's resources library and coroutines); JUnit and AndroidX Test only for tests. A new one needs a decision first.
