---
type: Policy
title: Constraints
description: Pachisi Ludo works offline, asks for no permission, collects nothing and shows no ads; how the build enforces it.
tags: [offline, privacy, permissions]
---

# Constraints

- **No permission at all**, so no network. `checkNoInternet<Variant>` reads each merged manifest and fails `assemble`, `bundle` and `check` when a library adds any permission. The only entry it accepts is AndroidX's own signature permission for receivers that are not exported, which grants nothing. The device self-test checks the installed app again.
- **No ads, analytics, crash reporting or accounts.** `ks-suite-check` refuses the known libraries.
- **No updater.** Without a network there is nothing to check (`ks-suite-check.json`); Settings shows the installed version.
- **Nothing leaves the phone.** The game and the settings are in app-private storage and left out of cloud backup and device transfer.
- **Original artwork.** Board, tokens, die and icons are drawn in code or as vector shapes for this app. No bitmap, font or sound files: the sounds are made from plain waves and noise when the app starts (`sound/Synth.kt`, about 4 s in all) and kept as small WAV files in the app's cache.
- **Dependencies:** AndroidX (activity, AppCompat, lifecycle), Compose and Material 3, and `ks-utility`; JUnit and AndroidX Test only for tests. A new one needs a decision first.
