package com.sv.shiftxo.presentation.state

import com.sv.shiftxo.domain.model.Player

sealed interface GameFeedbackEvent {
    data object PieceSelected : GameFeedbackEvent
    data class PiecePlaced(val moveStep: Int) : GameFeedbackEvent
    data class PieceMoved(val moveStep: Int) : GameFeedbackEvent
    data object InvalidAction : GameFeedbackEvent
    data class RoundWon(val winner: Player) : GameFeedbackEvent
    data object RoundLost : GameFeedbackEvent
    data object RoundDrawn : GameFeedbackEvent
    data object BlitzWarningTick : GameFeedbackEvent
}
