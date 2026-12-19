---
type: Specification
title: Screens
description: The setup, game, result and settings screens, the artwork and colours, accessibility, languages and theme.
tags: [design, ui, accessibility, hindi, theme]
---

# Screens

The suite's design rules (`DESIGN.md` in KS-Suite) give the colours, spacing and type. The board has its own colours: cloth dyed red, green, yellow and blue on an ivory ground, or on a dark one.

## Setup (first screen)

A card to continue the game in progress, when there is one. Then players, seats (a tap switches between a person and the computer), own names, starting tokens, house rules, a short note of the rules that always hold, and **Start game** fixed at the bottom. With a game in progress that button is the quieter **New game** and asks first, because it replaces the saved one.

### Names

- Under the seats an invitation, never a dialog: each seat of a person has a field for a name of their own, with the colour as its placeholder. Left empty, the colour stays the name. A computer's seat has no field; a name typed there before waits for the seat to go back to a person.
- A name has at most 8 characters as a person counts them (`NameRule`): a Hindi syllable with its vowel signs and joined letters is one, an emoji is one, and neither is cut in half. What does not fit is left out, typed or pasted. Spaces are trimmed and collapsed; line breaks, control characters and characters that turn the direction of the text are dropped. Two players may have the same name.
- The keyboard starts words with a capital letter; its action key goes to the next name and closes it after the last. While it is open the start button makes room for the field.
- The name stands wherever the player is named: prompts and events, pads, places, the result, the card to continue. A screen reader hears name and colour ("Amit, Red"), because only the colour on the screen tells whose it is. Hindi sentences about a player are worded so that they fit a man and a woman.
- A wide name gets smaller on its pad, down to 6 sp, before it would be shortened.

## Game

- The board is as large as the window allows. Each colour has a pad next to its yard, so people around the table find their own: name, seat, tokens home, and on its turn the die under the name. The whole pad rolls.
- Under the board: what just happened, and who has to do what.
- In a window wider than high the pads stand left and right of the board.
- A token walks its squares; a captured one goes back when the other arrives. With Android's animations switched off it all happens at once.
- The computer plays only while the app is in front. Back returns to setup; the game is saved.
- **Sound and effects** (`sound/`, `ui/Celebration.kt`): a die rattle on each roll, a soft step on each square, a rising note when a token comes out and a bell on a star; a **snake's hiss** whenever a token cuts another (the person's or the computer's); a chime and a short burst of sparks on the home triangle when a token reaches home. The speaker button in the top bar turns sound on and off, the same setting as in Settings. Sound plays as game sound: the media volume sets it, and the phone on silent or vibrate plays none. The events come from the step the rules made (`GameEvents` in `:shared`), so the rules are untouched; the effects run beside the game and never delay a turn.

## Result

The winner or winning team, everyone's place, **Play again** (same seats and rules) and **New game**. It opens with a fanfare, confetti in the winners' colours and gold falling once over the screen (under 4 s), a gold trophy with a glow in the winner's colour, the winners' rows tinted in their colour, and **You won!** when the one person at the table won.

## Settings

Language, theme and sound (drop-downs, each with its label above the field), **Updates** (the shared section of ks-utility, in the GitHub build only: the version, the switch that is off at first, **Check for updates** and its answer), the version and the privacy note. The update window comes over the setup or the settings, never over a game. A DEV build also has two demo games that start where a capture, a token home and the win come within a few rolls (`Demo.kt`); the released app has none.

## Artwork

Drawn in `ui/Drawing.kt` and `ui/Board.kt`. Safe squares carry an eight-pointed star made of two squares, yards a stitched border. Tokens share a square side by side and never cover each other (`AppUnitTest`). The launcher icon is the cross of the board with the star; a DEV build has stripes behind it.

## Accessibility

- Each colour has its own shape on every token: Red a circle, Green a triangle, Yellow a square, Blue a diamond.
- Tokens have a dark rim and a light ring, so they stand out on any square in both themes.
- Tokens that can move are ringed. A tap counts for the nearest one; anywhere in the yard brings one out. For a screen reader and a keyboard each is a button that says how far it is from home.
- The line under the board is announced when it changes. Pads say name, colour, seat, and tokens in the yard and home.
- Targets are at least 48 dp. Text grows with the system's text size and the screens scroll.

## Languages and theme

English and Hindi in `mobile/android/src/main/lang`, checked in every build. The language setting is Android's own per-app language. Theme: system default, light or dark; both apply at once.
