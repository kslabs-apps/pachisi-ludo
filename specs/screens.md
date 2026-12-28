---
type: Specification
title: Screens
description: The setup, game, result and settings screens, the artwork and colours, accessibility, languages and theme.
tags: [design, ui, accessibility, hindi, theme]
---

# Screens

The suite's design rules (`DESIGN.md` in KS-Suite) give the colours, spacing and type. The board has its own colours, chosen by the player (see *Boards and dice*); every one keeps red, green, yellow and blue in the same corners.

## Setup (first screen)

One picture, one card, one button (owner, 2026-12-25: the page before it was cluttered). The table is the background of the chosen board, with the app's name and the settings button on it.

- **The picture:** the chosen board with a few tokens, as large as the room allows, and its name under it; a tap on either opens the board chooser. It stays in sight when the names or the rules are open (`LD-008`).
- **The card:** *Players* as 2, 3, 4 or 2 v 2 on one line (a screen reader hears "2 players"), then the seats. A tap switches a seat between a person and the computer; a person's seat wears its colour, a computer's is plain. The seats of four players lie as the yards on the board: Red and Green above, Blue and Yellow below. *Edit names* stands beside the title. *House rules* is one line that says how many tokens start outside; it opens to the starting tokens, the house rules and a short note of the rules that always hold.
- **The button:** **Start game**, always in sight. With a game in progress **Continue game** is the main one, with a line above it that says what is played and whose turn it is; **New game** beside it is quieter and asks first, because it replaces the saved one. With large text the two stand one above the other.
- **Upright** the board stands above the card, which takes at most 72 % of the height; what does not fit scrolls inside the card. **On its side** (from 560 dp wide) the board fills the left and the card floats on the right. While someone types, the keyboard gets the room of the picture and the button.

### Names

- **Edit names** opens the fields under the seats, never a dialog; they are not made before. The seats show the names. Each seat of a person has a field for a name of their own, with the colour as its placeholder. Left empty, the colour stays the name. A computer's seat has no field; a name typed there before waits for the seat to go back to a person.
- A name has at most 8 characters as a person counts them (`NameRule`): a Hindi syllable with its vowel signs and joined letters is one, an emoji is one, and neither is cut in half. What does not fit is left out, typed or pasted. Spaces are trimmed and collapsed; line breaks, control characters and characters that turn the direction of the text are dropped. Two players may have the same name.
- The keyboard starts words with a capital letter; its action key goes to the next name and closes it after the last. While the names are edited, *Save names* stands at the bottom in place of the start and continue buttons, also above the keyboard where 280 dp are left. It, the last Done and a second tap on *Edit names* save at once, close the fields and say "Names saved" (`LD-012`). Saved names count for the game that goes on, the next one and the next opening; what was typed is also kept on the way to the settings.
- The name stands wherever the player is named: prompts and events, pads, places, the result, the card to continue. A screen reader hears name and colour ("Amit, Red"), because only the colour on the screen tells whose it is. Hindi sentences about a player are worded so that they fit a man and a woman.
- A wide name gets smaller on its pad, down to 6 sp, before it would be shortened.

## Game

- The board is as large as the window allows. Each colour has a pad next to its yard, so people around the table find their own: name, seat, tokens home, and on its turn the die. The whole pad rolls. On an upright phone or tablet that two or more people share, the pad of a person in a top seat turns to face them, all its text together; the computer's pads stay upright. With a board of 560 dp or more the pads and the die (72 dp) are larger.
- Under the board: what just happened, and who has to do what.
- In a window wider than high the pads stand left and right of the board, each level with its own yard.
- **Touch** (`ui/QuickTap.kt`): a pen counts the moment it touches, on the die and on a token. A finger counts at once on the die; on a token it counts when it lifts, may slide 24 dp, and means the place it came down on, so a palm or a swipe the system takes back plays nothing. Each finger is followed on its own, so a hand resting on the board blocks nobody. Where the screen has to scroll (large text on a small phone) taps are ordinary ones.
- **Pace** (owner, 2026-12-25): the player chooses the **game speed** in Settings or with the button in the game's top bar: Normal (1x, the default), 1.5x or 2x (`ui/GameSpeed.kt`). It is saved and counts from the next roll or move. Normal follows Ludo King, measured in a film of 60 pictures a second: a roll 450 ms (there about 400), a square 210 ms (there about 210), a token coming out 340 ms, a captured token runs home in 320 to 900 ms, 700 ms to read a roll nobody can use, 550 ms before the computer acts, 400 ms before a person's only move. The other two divide all of these; sounds speed up less, so that they do not turn shrill. A tap on the board skips to the end of what is shown; the turn always goes on (`LD-005`). The game waits while the board chooser is open.
- A token hops from square to square; a captured one runs back along its path when the other arrives. The game's state is saved before anything moves. With Android's animations switched off tokens only fade over in 0.2 s and the die shows its number at once. With a remote or a keyboard the first screen starts on the start (or continue) button and the focus follows the game: the die, the first token to choose, else the board; so the middle key alone plays a game.
- The computer plays only while the app is in front. Back returns to setup; the game is saved.
- **Sound and effects** (`sound/`, `ui/Celebration.kt`): wood and marimba, made by arithmetic in `sound/Synth.kt`: four different die throws, a tap on each square that rises along a move, two notes when a token comes out, a chime on a star; each player's taps have a pitch of their own. The **sound style** (owner, 2026-12-28) sets the big moments: Lively (the default) has a snake's hiss when a token is cut (three that take turns, the first as in 1.2), a run of brass and bells with clapping when a token is home (three) and a fanfare with a clapping crowd for the win; Calm has the wood of 1.3: a knock and quick steps home, a chord, a marimba. The speaker button in the top bar turns sound on and off, the same setting as in Settings. Sound plays as game sound: the media volume sets it, and the phone on silent or vibrate plays none. The events come from the step the rules made (`GameEvents` in `:shared`), so the rules are untouched; the effects run beside the game and never delay a turn.

- **Board and theme:** the button in the top bar (also on the first screen and in Settings) opens the chooser with a live preview; it can be changed in the middle of a game. The screen behind it takes over the new board when the chooser closes (`LD-010`). With a TV remote or keyboard, left and right change the board while its row has the focus; up and down go on to the background and the small pictures (`LD-006`). Upright all small pictures are in sight at once; where there is no room they stand in one row that goes on to the side (`LD-008`).
- **Boards and dice** (owner, 2026-12-28): the boards were too much alike, so a board now has a *structure* (`BoardLayout`): the homes, the path, the middle and the outline are its own; the squares stay where the rules need them. **Classic**, the Ludo everybody knows, is the default. With a structure of their own: Old Pachisi (a cloth cross with cushions), Garden stones, Metro map, Chakra (round), Four forts, Night sky, Notebook and Holi. The 19 older ones, Diwali among them, share the framed structure and stay. A board chosen before stays chosen; who never chose gets Classic. The small pictures in the chooser are the boards themselves. Colours are dots in whole rows, dimmed but in place while the classic die is chosen. All four finished tokens stand at the outer edge of their part of the middle, so a board's own ornament there keeps within 0.85 squares of the centre.
- **The die** has a look and a colour (`ui/DiceStyle.kt`), chosen in Settings or from the board chooser, also in the middle of a game. Flat: Classic (the default, always white with black dots), Colour, Numbers, Hindi numbers, Flower, Outline. 3D: Solid, Glass, Neon. The colour is the board's, the player's whose turn it is, or one of eleven. A gold light behind the die says that it can be thrown. The roll is the same for every look.
- On a low screen on its side both choosers stand in two halves, the small pictures first: the board or die on the left, what to choose on the right.
- **Whose turn:** the home of the player whose turn it is glows softly for 6 seconds and then stays lit without moving; the die lies on that player's pad with an arrow.

## Result

The winner or winning team, everyone's place, **Play again** (same seats and rules) and **New game**. It opens with the win's sound and 5 s of celebration (`ui/Cup3D.kt`, `ui/PartyMotion.kt`): a gold cup, a real solid of about 2,900 triangles with light on it and a band and star in the winner's colour, drops in, turns and comes to rest; light beams behind it, tumbling confetti in the winners' colours and gold in front and behind, three fireworks. Then everything stands still. With the system's animations off the cup is at rest at once. The words come first and the cup takes the height they leave (88 to 260 dp); on a low, wide screen it stands beside them. The winners' rows are tinted in their colour, and **You won!** stands there when the one person at the table won.

## Settings

Groups under headings, every choice in sight and one tap away (owner, 2026-12-28): **Board and look** (board and theme, theme, language), **Game** (speed, vibration, on at first), **Sound** (on or off, the style, three buttons to listen to a cut, a token home and the win, a soft tone on one's own turn, off at first), **Updates** (the shared section of ks-utility, in the GitHub build only: the version, the switch that is off at first, **Check for updates** and its answer), the version and the privacy note. From 720 dp of width (more with large text) the groups stand in two columns; with large text the choices stand below each other. The update window comes over the setup or the settings, never over a game. A DEV build also has two demo games that start where a capture, a token home and the win come within a few rolls (`Demo.kt`); the released app has none.

## Artwork

Drawn in `ui/Drawing.kt`, `ui/Board.kt`, `ui/BoardArtwork.kt` (the board, baked once into one picture), `ui/TokenArtwork.kt` and `ui/DieArtwork.kt`. The 3D dice are a real cube turned in space with our own arithmetic; a 3D engine was looked at and left out, because it is larger than the whole app. 28 boards and 3 backgrounds are entries in `ui/BoardThemes.kt`; the boards with a structure of their own are drawn in `ui/ShapedBoards.kt`. Safe squares carry an eight-pointed star made of two squares, yards a stitched border. Tokens share a square side by side and never cover each other (`AppUnitTest`). The launcher icon is the cross of the board with the star; a DEV build has stripes behind it.

## Accessibility

- Each colour has its own shape on every token: Red a circle, Green a triangle, Yellow a square, Blue a diamond.
- Tokens have a dark rim and a light ring, so they stand out on any square in both themes.
- Tokens that can move are ringed. A tap counts for the nearest one; anywhere in the yard brings one out. For a screen reader and a keyboard each is a button that says how far it is from home.
- The line under the board is announced when it changes. Pads say name, colour, seat, and tokens in the yard and home.
- Targets are at least 48 dp. Text grows with the system's text size and the screens scroll.

## Languages and theme

English and Hindi in `mobile/android/src/main/lang`, checked in every build. The language setting is Android's own per-app language. Theme: system default, light or dark; both apply at once.
