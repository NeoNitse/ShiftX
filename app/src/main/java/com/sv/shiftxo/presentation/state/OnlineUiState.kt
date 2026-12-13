package com.sv.shiftxo.presentation.state

import com.sv.shiftxo.data.remote.OnlineGameMode
import com.sv.shiftxo.data.remote.OnlineRoomStatus
import com.sv.shiftxo.data.remote.OnlineSeat
import com.sv.shiftxo.domain.model.Player

data class OnlineUiState(
    val isOnlineMode: Boolean = false,
    val selectedLobbyMode: OnlineGameMode = OnlineGameMode.INFINITO,
    val isLoading: Boolean = false,
    val isSubmittingMove: Boolean = false,
    val isRequestingRematch: Boolean = false,
    val errorMessage: String? = null,
    val currentUid: String = "",
    val roomCode: String = "",
    val mySeat: OnlineSeat? = null,
    val onlineMode: OnlineGameMode = OnlineGameMode.INFINITO,
    val roomStatus: String = "",
    val playerXName: String = "Jugador X",
    val playerOName: String = "Jugador O",
    val isOpponentJoined: Boolean = false,
    val isMyConnected: Boolean = false,
    val isOpponentConnected: Boolean = false,
    val myWantsRematch: Boolean = false,
    val opponentWantsRematch: Boolean = false,
    val lastSequence: Int = 0,
    val fadingCellX: Int? = null,
    val fadingCellO: Int? = null,
) {
    val myPlayer: Player?
        get() = mySeat?.toDomainPlayer()

    val isInRoom: Boolean
        get() = isOnlineMode && roomCode.isNotEmpty() && mySeat != null

    val isWaitingForOpponent: Boolean
        get() = isInRoom && roomStatus == OnlineRoomStatus.ESPERANDO

    val isMatchReadyOrActive: Boolean
        get() = isInRoom &&
            (roomStatus == OnlineRoomStatus.JUGANDO || roomStatus == OnlineRoomStatus.TERMINADA)

    val isOpponentDisconnected: Boolean
        get() = isInRoom &&
            isOpponentJoined &&
            !isOpponentConnected &&
            (roomStatus == OnlineRoomStatus.JUGANDO || roomStatus == OnlineRoomStatus.TERMINADA)

    val fadingCells: Set<Int>
        get() = buildSet {
            fadingCellX?.let(::add)
            fadingCellO?.let(::add)
        }
}
