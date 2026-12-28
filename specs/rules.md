---
type: Specification
title: Rules of the game
description: The exact rules of Pachisi Ludo as the engine plays them, the choices before a game, and the computer player.
tags: [rules, engine, ludo]
---

# Rules of the game

The code is `shared/src/main/kotlin/com/ks/ludo/engine`; `LudoTest` has a test for each rule here.

## Board

- 52 squares around the board, clockwise. Red, Green, Yellow and Blue start 13 squares apart; a start square is the second one after the colour's home column.
- A token goes 50 squares from its start, then into its five home squares, then home: 56 steps in all.
- Eight squares are safe and carry a star: the four start squares and the squares eight after them.
- Two players sit opposite each other (Red and Yellow), three are Red, Green and Yellow. In a team game Red and Yellow play against Green and Blue.

## A turn

1. Red begins; turns go clockwise.
2. The player rolls and moves one token by the whole number. Only a six brings a token out of the yard, onto its start square.
3. Playing a six, a capture or a token reaching home gives another roll, without exception as long as the player has a token to move (one, also when several happen at once).
4. A roll that cannot be played ends the turn, a six too. (Owner, 2026-12-28; until 1.3.0 such a six gave another roll.)
5. Home needs the exact number.

## Captures

- Landing on a single token of an opponent on an open square sends it back to its yard. Single tokens of two opponents on one square both go back.
- Nothing is captured on a star. Two or more tokens of **one colour** on a square are safe too. They are no wall: others may pass them, or stand there with them.
- Partners never capture each other.
- **In a team game** two or more tokens of one team on a square hold it together, whatever their colours (Red with Red, or Red with Yellow). One token of the other team that lands there captures nothing and stays there with them. When a second token of the other team lands there, all of the first team's tokens on that square go back. (Owner, 2026-12-25.) Without teams two of one colour stay safe.

## Choices before a game

| Choice | Normal | What it does |
|---|---|---|
| Tokens out | 1 | 0 (classic), 1, 2 or 4 tokens of each colour begin on the start square |
| Three sixes end the turn | on | The third six in a row is not played and the turn ends. The first two moves stand. Off: sixes go on without limit |
| Capture before going home | off | A colour enters its home column only after its own first capture. Until then its tokens pass the column and go round again, so a game cannot get stuck |
| Play on for the partner | on (teams) | A player whose four tokens are home rolls for the partner's tokens on their own turns. Off: the turn is skipped |
| Play the only move | on | The app makes a move by itself when there is only one; tokens on the same square count as one move |

## The end

- Two players: the first with four tokens home wins.
- Three and four players: the others play on for the places until one is left.
- Teams: the first team with all eight tokens home wins.

## The computer player

`Computer.choose` tries each legal move with the real rules and scores the board that follows: how far the side's tokens are, how far the opponents' are (so a capture counts for as much as it costs them), stars, tokens an opponent could hit with one roll, and another roll earned. It has no chance element and one level. It knows the board and its present roll, nothing else.
