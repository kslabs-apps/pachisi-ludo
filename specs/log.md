# 2026-12-20

* **Pen, touch and the tablet**: taps of their own for pen and finger, a quicker pace, larger pads and board on a tablet, and the new first screen in two columns ([Screens](screens.md)); `LD-003`, `LD-004`; `QuickTapTest` in [Testing](testing.md).

# 2026-12-19

* **Updates**: the GitHub build has the shared updater, off by default; the Google Play build has none and no permission ([Constraints](constraints.md), [Screens](screens.md), [Testing](testing.md)).

# 2026-12-18

* **Sound and celebrations**: sounds made in code, a hiss on every capture, sparks for a token home, a celebration for the winner, a sound setting ([Screens](screens.md), [Constraints](constraints.md)); event and sound tests in [Testing](testing.md). The release workflow no longer runs the self-test on GitHub: it runs on real devices before the tag (owner, 2026-12-17).

# 2026-12-17

* **Own names**: people can give names of up to 8 characters ([Screens](screens.md), "Names"); how they are kept is in [Overview](overview.md), the new step `game.names` in [Testing](testing.md).

# 2026-12-16

* **Self-test and Settings**: [Testing](testing.md) says how the device self-test runs on a shared emulator (build first, one capped `am instrument` under the device lock) and how it keeps its 240 s; its cut-off measure is its own (`LD-001`); Settings puts its labels above the drop-downs (`LD-002`, [Screens](screens.md)).

* **Version 1 built**: added the specs [Overview](overview.md), [Rules of the game](rules.md), [Constraints](constraints.md), [Screens](screens.md) and [Testing](testing.md).
* **Initialization**: Scaffolded `ks-ludo` with OKF v0.2 specs, 5 platform folders, and suite conformance stubs.
