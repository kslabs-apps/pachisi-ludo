---
type: Specification
title: Screens
description: The setup, game, result and settings screens, the artwork and colours, accessibility, languages and theme.
tags: [design, ui, accessibility, hindi, theme]
---

# Screens

The suite's design rules (`DESIGN.md` in KS-Suite) give the colours, spacing and type. The board has its own colours, chosen by the player: Cloth (default), Wood or one of 17 themes; every one keeps red, green, yellow and blue in the same corners.

## Setup (first screen)

The crest (the star of a safe square with the four tokens, drawn in code) beside the app's name. A card to continue the game in progress, when there is one, with how many tokens each player has home. Then players, seats (a tap switches between a person and the computer; a person's seat wears its colour, a computer's is plain), own names, starting tokens, house rules, a short note of the rules that always hold, and **Start game**, always in sight.

- **From 760 dp wide** (a tablet both ways) it starts at the top, at most 1040 dp wide: crest, name and settings over the whole width, with a narrow woven edge in the four dyes under them; the card to continue as one flat row, its edge in the colour whose turn it is and its button on the right; then two columns, who plays on the left, how they play and the start button on the right. The columns start and end on one line (the seats take up the difference), and the note of the rules that always hold stands below both. Nothing has to be scrolled on an 11 inch tablet. With less than 720 dp of height, or large text, the start button keeps its place under what scrolls. Four choices stand side by side on one line each when a column has 440 dp and the text is below 1.3 times its size, else two by two.
- The seats of four players lie as the yards on the board: Red and Green above, Blue and Yellow below.
- **On a phone** one column, with the house rules folded into one line that says how many are on. With a game in progress that button is the quieter **New game** and asks first, because it replaces the saved one.

### Names

- **Edit names** under the seats opens the fields, never a dialog; they are not made before. The seats show the names. Each seat of a person has a field for a name of their own, with the colour as its placeholder. Left empty, the colour stays the name. A computer's seat has no field; a name typed there before waits for the seat to go back to a person.
- A name has at most 8 characters as a person counts them (`NameRule`): a Hindi syllable with its vowel signs and joined letters is one, an emoji is one, and neither is cut in half. What does not fit is left out, typed or pasted. Spaces are trimmed and collapsed; line breaks, control characters and characters that turn the direction of the text are dropped. Two players may have the same name.
- The keyboard starts words with a capital letter; its action key goes to the next name and closes it after the last. While it is open the start button makes room for the field.
- The name stands wherever the player is named: prompts and events, pads, places, the result, the card to continue. A screen reader hears name and colour ("Amit, Red"), because only the colour on the screen tells whose it is. Hindi sentences about a player are worded so that they fit a man and a woman.
- A wide name gets smaller on its pad, down to 6 sp, before it would be shortened.

## Game

- The board is as large as the window allows. Each colour has a pad next to its yard, so people around the table find their own: name, seat, tokens home, and on its turn the die under the name. The whole pad rolls. With a board of 560 dp or more the pads and the die (72 dp) are larger.
- Under the board: what just happened, and who has to do what.
- In a window wider than high the pads stand left and right of the board, each level with its own yard.
- **Touch** (`ui/QuickTap.kt`): a pen counts the moment it touches, on the die and on a token. A finger counts at once on the die; on a token it counts when it lifts, may slide 24 dp, and means the place it came down on, so a palm or a swipe the system takes back plays nothing. Each finger is followed on its own, so a hand resting on the board blocks nobody. Where the screen has to scroll (large text on a small phone) taps are ordinary ones.
- **Pace** (owner, 2026-12-25): the player chooses the **game speed** in Settings or with the button in the game's top bar: Normal (1x, the default), 1.5x or 2x (`ui/GameSpeed.kt`). It is saved and counts from the next roll or move. Normal follows Ludo King, measured in a film of 60 pictures a second: a roll 450 ms (there about 400), a square 210 ms (there about 210), a token coming out 340 ms, a captured token runs home in 320 to 900 ms, 700 ms to read a roll nobody can use, 550 ms before the computer acts, 400 ms before a person's only move. The other two divide all of these; sounds speed up less, so that they do not turn shrill. A tap on the board skips to the end of what is shown; the turn always goes on (`LD-005`). The game waits while the board chooser is open.
- A token hops from square to square; a captured one runs back along its path when the other arrives. The game's state is saved before anything moves. With Android's animations switched off tokens only fade over in 0.2 s and the die shows its number at once. With a remote or a keyboard the focus follows the game: the die, the first token to choose, else the board.
- The computer plays only while the app is in front. Back returns to setup; the game is saved.
- **Sound and effects** (`sound/`, `ui/Celebration.kt`): wood and marimba, made by arithmetic in `sound/Synth.kt`: four different die throws, a tap on each square that rises along a move, two notes when a token comes out, a chime on a star; a knock and quick steps home when a token is cut; a chord and a short burst of sparks on the home triangle when a token reaches home. The speaker button in the top bar turns sound on and off, the same setting as in Settings. Sound plays as game sound: the media volume sets it, and the phone on silent or vibrate plays none. The events come from the step the rules made (`GameEvents` in `:shared`), so the rules are untouched; the effects run beside the game and never delay a turn.

- **Board and theme:** the button in the top bar (also on the first screen and in Settings) opens the chooser with a live preview; it can be changed in the middle of a game. With a TV remote or keyboard, left and right change the board while its row has the focus; up and down go on to the background and the small pictures (`LD-006`).
- **Whose turn:** the home of the player whose turn it is glows softly for 6 seconds and then stays lit without moving; the die lies on that player's pad with an arrow.

## Result

The winner or winning team, everyone's place, **Play again** (same seats and rules) and **New game**. It opens with a fanfare, confetti in the winners' colours and gold falling once over the screen (under 4 s), a gold trophy with a glow in the winner's colour, the winners' rows tinted in their colour, and **You won!** when the one person at the table won.

## Settings

Board and theme, language, theme, game speed and sound (drop-downs, each with its label above the field), a soft tone on one's own turn (off at first) and vibration (on at first), **Updates** (the shared section of ks-utility, in the GitHub build only: the version, the switch that is off at first, **Check for updates** and its answer), the version and the privacy note. The update window comes over the setup or the settings, never over a game. A DEV build also has two demo games that start where a capture, a token home and the win come within a few rolls (`Demo.kt`); the released app has none.

## Artwork

Drawn in `ui/Drawing.kt`, `ui/Board.kt`, `ui/BoardArtwork.kt` (the board, baked once into one picture), `ui/TokenArtwork.kt` and `ui/DieArtwork.kt`. The die is a real cube turned in space with our own arithmetic; a 3D engine was looked at and left out, because it is larger than the whole app. 19 boards and 3 backgrounds are entries in `ui/BoardThemes.kt`. Safe squares carry an eight-pointed star made of two squares, yards a stitched border. Tokens share a square side by side and never cover each other (`AppUnitTest`). The launcher icon is the cross of the board with the star; a DEV build has stripes behind it.

## Accessibility

- Each colour has its own shape on every token: Red a circle, Green a triangle, Yellow a square, Blue a diamond.
- Tokens have a dark rim and a light ring, so they stand out on any square in both themes.
- Tokens that can move are ringed. A tap counts for the nearest one; anywhere in the yard brings one out. For a screen reader and a keyboard each is a button that says how far it is from home.
- The line under the board is announced when it changes. Pads say name, colour, seat, and tokens in the yard and home.
- Targets are at least 48 dp. Text grows with the system's text size and the screens scroll.

## Languages and theme

English and Hindi in `mobile/android/src/main/lang`, checked in every build. The language setting is Android's own per-app language. Theme: system default, light or dark; both apply at once.
