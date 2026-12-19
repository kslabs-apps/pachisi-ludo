---
type: Specification
title: Overview
description: What Pachisi Ludo is, its two modules, where a game is saved and what version 1 holds.
tags: [overview, architecture, android]
---

# Overview

Pachisi Ludo is a Ludo board for one Android phone or tablet: two to four colours, each played by a person at the table or by the computer. The game needs no internet and no account, and shows no ads; the GitHub build can look for updates if the person wants it ([Constraints](constraints.md)).

## Parts

| Part | What it holds |
|---|---|
| `shared/` (`:shared`) | The [rules](rules.md) in plain Kotlin, package `com.ks.ludo.engine`: no Android and no `java.*`, so it could become a common source set. `Ludo.roll` and `Ludo.move` are pure functions from one `GameState` to the next. `Computer` is the computer player, `SavedGame` the text a game is saved as. |
| `mobile/android/` (`:mobile:android`) | The app, package `com.ks.ludo`: Compose and Material 3. `GameController` holds the game, saves it and gets the rolls; `ui/` draws it. |
| `ks-utility/` | The suite's helpers (submodule): theme setting, language files, the updater (GitHub build only), self-test helpers. |

## The dice

Rolls come from Android's `SecureRandom`, evenly from 1 to 6, for people and the computer alike. The roll is made when the die is tapped and saved before it is shown. The computer player never sees a coming roll.

## Saving

Every roll and every move is saved at once in the app's private settings (`SharedPreferences`), as the text of `SavedGame`: a first line with the format's version, then `key=value` lines. Closing the app in the middle of a turn keeps the roll that is on the table. A finished game is removed. Text that is damaged, from a newer format or not a possible game is ignored, and the app starts without a game. A change to the format needs a new version number, reading of the old one, and keeps the version 1 sample in the tests.

The seats, names and rules of the last game are the starting point of the next setup. Names are kept beside the game (the key `names`, one `COLOUR=name` for each), not in its text: the rules know only colours, the format stays version 1, and a save from before there were names opens as it was.

## Version 1

- 2, 3 or 4 players, or two teams of two; every seat a person, with a name of their own if they like, or the computer.
- Starting tokens: 1 out (the normal start), classic with none, 2, or all 4.
- House rules: three sixes end the turn, capture before going home, play on for the partner, play the only move.
- Continue after closing, play again with the same seats, places for everyone.
- English and Hindi; system, light and dark theme.

Not in version 1: sound, online play, statistics, undo.
