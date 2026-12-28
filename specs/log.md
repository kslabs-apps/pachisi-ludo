# 2026-12-28

* **1.4.0 prepared**: ks-utility 0.39.0; accepted by the owner on the tablet ([Progress](progress.md)).
* **Review of boards, dice and settings**: colours as dots that stay in place for the classic die, choosers that fade where they go on and fit a low screen, big safe stations on Metro, four finished tokens side by side at the outer edge of the middle, *Updates* in a frame ([Screens](screens.md)); `theDieCanBeChosen`, `everyScreenAtThisSize`.
* **The win and a token home (owner)**: a 3D cup drawn with our own arithmetic, fireworks and tumbling confetti; rings and a fountain of stars for a token home ([Screens](screens.md)).
* **Sounds and settings (owner)**: the hiss of 1.2 is back, livelier sounds for a token home and the win, a sound style; the settings in groups, two columns on a wide screen ([Screens](screens.md)).
* **Boards and dice (owner)**: Classic as the default board and die, eight more boards with a structure of their own, nine dice in thirteen colours ([Screens](screens.md)); `BoardThemesTest`, `DiceStyleTest`.
* **Names (owner)**: a Save button; saved names count at once, also in the game that goes on; `LD-012` ([Screens](screens.md)).
* **Rule (owner)**: a six that cannot be played ends the turn ([Rules](rules.md)); a second quick touch on the die no longer rolls for the next player; `LD-011`, `LudoTest`, `WholeGamesTest`, `GameControllerTest`.

# 2026-12-26

* **CI**: the last job of `ci.yml`, `ci-pass`, succeeds only when every other job succeeded, so that `main` can require it; needed before releases run without an approval click (solo mode, D82).
* **Review of 1.3.0**: the pad of a person opposite turns as a whole, the computer's never; all boards in sight in the chooser; the board stays on the first screen; the focus comes back after a floating window; `LD-007`, `LD-008` ([Screens](screens.md)).
* **Second review of 1.3.0**: what the board chooser covers draws no new board until the chooser is closed; `LD-010`, `allBoardsInAGameStaySmall` ([Testing](testing.md)).

# 2026-12-25

* **Team rule (owner)**: two tokens of one team on a square are captured only by the second token of the other team; a token home still always gives another roll ([Rules](rules.md)); `LudoTest`, `WholeGamesTest`.
* **Game speed, rolling die, new sounds**: the player chooses 1x (Ludo King's pace), 1.5x or 2x; the die is a real cube that rolls; sounds of wood and marimba; vibration can be switched off; everything fits on small phones, foldables and split screens; the focus of a remote follows the game; `LD-005`, `LD-006` ([Screens](screens.md), [Testing](testing.md)).
* **Lifelike board (Spec 18) & `ks-core v0.36.0` (Spec 19)**: both boards (Cloth, Wood), all 17 original procedural themes, 3 background options (`Matches the board`, `Cloth`, `Wood`), live theme chooser with TV D-pad support, cached size-matched board bitmaps (up to 2048 px), upright/themed shaded tokens and 3D dice with corner arrow, simultaneous capture run-back animation (`<= 0.9 s`, tap-to-skip, Reduce Motion), 6 s resting turn light, 4 synthesized wooden dice roll variants + rising hop pitch + optional turn chime (off by default), continuous responsive scaling across phone / 12.1-inch tablet / split screen / Google TV, EN/HI strings, `ks-utility` bumped to `v0.36.0`, and `test-suite/` added.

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
