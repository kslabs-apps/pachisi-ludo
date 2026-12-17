package com.ks.ludo.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ks.ludo.R
import com.ks.ludo.engine.GameState
import com.ks.ludo.engine.LudoColor
import com.ks.ludo.engine.Mode
import com.ks.ludo.engine.Outcome
import com.ks.ludo.engine.Phase
import com.ks.ludo.engine.PlayerKind
import com.ks.ludo.engine.Position
import com.ks.ludo.engine.Step

// What the game says, in the app's language.

@Composable
fun colorName(color: LudoColor): String = stringResource(
    when (color) {
        LudoColor.RED -> R.string.color_red
        LudoColor.GREEN -> R.string.color_green
        LudoColor.YELLOW -> R.string.color_yellow
        LudoColor.BLUE -> R.string.color_blue
    },
)

/** A player by the name they gave, else by their colour. */
@Composable
fun playerName(color: LudoColor, names: Map<LudoColor, String>): String = names[color] ?: colorName(color)

/** The same for a screen reader, which does not see whose colour it is: "Amit, Red". */
@Composable
fun spokenName(color: LudoColor, names: Map<LudoColor, String>): String =
    names[color]?.let { stringResource(R.string.player_spoken, it, colorName(color)) } ?: colorName(color)

@Composable
fun modeName(mode: Mode): String = stringResource(
    when (mode) {
        Mode.TWO -> R.string.mode_two
        Mode.THREE -> R.string.mode_three
        Mode.FOUR -> R.string.mode_four
        Mode.TEAMS -> R.string.mode_teams
    },
)

/** "Computer", or in a team game "Team 1, computer". */
@Composable
fun seatName(mode: Mode, color: LudoColor, kind: PlayerKind): String {
    val name = stringResource(if (kind == PlayerKind.HUMAN) R.string.seat_person else R.string.seat_computer)
    return if (mode == Mode.TEAMS) stringResource(R.string.seat_team_line, (color.ordinal % 2 + 1).toString(), name) else name
}

/** What the last roll or move did; [name] is how to call a player. */
@Composable
fun eventText(step: Step, name: @Composable (LudoColor) -> String): String {
    val player = name(step.player)
    val die = step.die.toString()
    val move = step.move
    return when {
        move != null && move.captured.isNotEmpty() -> {
            val others = move.captured.map { name(it.color) }
            stringResource(R.string.event_captured, player, others.joinToString(", "))
        }
        move != null && move.reachedHome -> stringResource(R.string.event_home, name(move.color))
        move != null && move.path.first() == Position.YARD -> stringResource(R.string.event_out, name(move.color))
        move != null -> stringResource(R.string.event_moved, player, die)
        step.outcome == Outcome.THREE_SIXES -> stringResource(R.string.event_three_sixes, player)
        step.outcome == Outcome.NO_MOVE -> stringResource(R.string.event_no_move, player, die)
        step.outcome == Outcome.ROLL_AGAIN -> stringResource(R.string.event_six_no_move, player)
        else -> ""
    }
}

/** Who has to do what now; [name] is how to call a player. */
@Composable
fun promptText(state: GameState, name: @Composable (LudoColor) -> String): String {
    val player = name(state.turn)
    val partner = state.movingColor.takeIf { it != state.turn }?.let { name(it) }
    val die = state.die.toString()
    return when {
        state.phase == Phase.OVER -> stringResource(R.string.game_over)
        state.player(state.turn).kind == PlayerKind.COMPUTER -> stringResource(R.string.game_computer, player)
        state.phase == Phase.ROLL && partner != null -> stringResource(R.string.game_roll_partner, player, partner)
        state.phase == Phase.ROLL -> stringResource(R.string.game_roll, player)
        partner != null -> stringResource(R.string.game_choose_partner, player, partner, die)
        else -> stringResource(R.string.game_choose, player, die)
    }
}

/** A token's way to go, the same for tokens that went round again. */
fun stepsToHome(position: Int): Int =
    if (position <= Position.ENTRANCE) Position.HOME - 1 - position else Position.HOME - position
