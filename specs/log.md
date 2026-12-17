# 2026-12-17

* **Own names**: people can give names of up to 8 characters ([Screens](screens.md), "Names"); how they are kept is in [Overview](overview.md), the new step `game.names` in [Testing](testing.md).

# 2026-12-16

* **Self-test and Settings**: [Testing](testing.md) says how the device self-test runs on a shared emulator (build first, one capped `am instrument` under the device lock) and how it keeps its 240 s; its cut-off measure is its own (`LD-001`); Settings puts its labels above the drop-downs (`LD-002`, [Screens](screens.md)).

* **Version 1 built**: added the specs [Overview](overview.md), [Rules of the game](rules.md), [Constraints](constraints.md), [Screens](screens.md) and [Testing](testing.md).
* **Initialization**: Scaffolded `ks-ludo` with OKF v0.2 specs, 5 platform folders, and suite conformance stubs.
