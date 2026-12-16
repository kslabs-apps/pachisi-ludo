---
type: Specification
title: Screens
description: The setup, game, result and settings screens, the artwork and colours, accessibility, languages and theme.
tags: [design, ui, accessibility, hindi, theme]
---

# Screens

The suite's design rules (`DESIGN.md` in KS-Suite) give the colours, spacing and type. The board has its own colours: cloth dyed red, green, yellow and blue on an ivory ground, or on a dark one.

## Setup (first screen)

A card to continue the game in progress, when there is one. Then players, seats (a tap switches between a person and the computer), starting tokens, house rules, a short note of the rules that always hold, and **Start game** fixed at the bottom. With a game in progress that button is the quieter **New game** and asks first, because it replaces the saved one.

## Game

- The board is as large as the window allows. Each colour has a pad next to its yard, so people around the table find their own: name, seat, tokens home, and on its turn the die. The whole pad rolls.
- Under the board: what just happened, and who has to do what.
- In a window wider than high the pads stand left and right of the board.
- A token walks its squares; a captured one goes back when the other arrives. With Android's animations switched off it all happens at once.
- The computer plays only while the app is in front. Back returns to setup; the game is saved.

## Result

The winner or winning team, everyone's place, **Play again** (same seats and rules) and **New game**.

## Settings

Language and theme (drop-downs, each with its label above the field), the version and the privacy note.

## Artwork

Drawn in `ui/Drawing.kt` and `ui/Board.kt`. Safe squares carry an eight-pointed star made of two squares, yards a stitched border. Tokens share a square side by side and never cover each other (`AppUnitTest`). The launcher icon is the cross of the board with the star; a DEV build has stripes behind it.

## Accessibility

- Each colour has its own shape on every token: Red a circle, Green a triangle, Yellow a square, Blue a diamond.
- Tokens have a dark rim and a light ring, so they stand out on any square in both themes.
- Tokens that can move are ringed. A tap counts for the nearest one; anywhere in the yard brings one out. For a screen reader and a keyboard each is a button that says how far it is from home.
- The line under the board is announced when it changes. Pads say name, seat, and tokens in the yard and home.
- Targets are at least 48 dp. Text grows with the system's text size and the screens scroll.

## Languages and theme

English and Hindi in `mobile/android/src/main/lang`, checked in every build. The language setting is Android's own per-app language. Theme: system default, light or dark; both apply at once.
