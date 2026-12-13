package com.sv.shiftxo.data.remote

import com.google.firebase.database.IgnoreExtraProperties
import com.sv.shiftxo.domain.model.DrawReason
import com.sv.shiftxo.domain.model.GameMode
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.GameVariant
import com.sv.shiftxo.domain.model.Player

object OnlineRoomConstants {
    const val SALAS_NODE = "salas"
    const val INFO_CONNECTED_PATH = ".info/connected"
    const val ROOM_CODE_LENGTH = 4
    // Excludes ambiguous characters: 0, O, 1, I, L
    const val ROOM_CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    const val BOARD_CELL_COUNT = GameState.BOARD_SIZE
    const val MAX_INFINITE_QUEUE_SIZE = GameState.MAX_PIECES_PER_PLAYER
    const val EMPTY_CELL = ""
}

object OnlineRoomStatus {
    const val ESPERANDO = "ESPERANDO"
    const val JUGANDO = "JUGANDO"
    const val TERMINADA = "TERMINADA"
}

object OnlineWinner {
    const val NONE = ""
    const val X = "X"
    const val O = "O"
    const val EMPATE = "EMPATE"
}

enum class OnlineGameMode(val firebaseValue: String) {
    CLASICO("CLASICO"),
    SHIFT("SHIFT"),
    INFINITO("INFINITO");

    fun toDomainVariant(): GameVariant = when (this) {
        CLASICO -> GameVariant.CLASSIC
        SHIFT -> GameVariant.SHIFT
        INFINITO -> GameVariant.CLASSIC
    }

    companion object {
        fun fromFirebase(raw: String): OnlineGameMode =
            entries.firstOrNull { it.firebaseValue.equals(raw, ignoreCase = true) } ?: INFINITO
    }
}

enum class OnlineSeat(
    val firebaseKey: String,
    val playerSymbol: String,
) {
    X(firebaseKey = "x", playerSymbol = "X"),
    O(firebaseKey = "o", playerSymbol = "O");

    fun toDomainPlayer(): Player = when (this) {
        X -> Player.X
        O -> Player.O
    }

    fun opponent(): OnlineSeat = when (this) {
        X -> O
        O -> X
    }

    companion object {
        fun fromSymbol(symbol: String): OnlineSeat? = when (symbol) {
            "X", "x" -> X
            "O", "o" -> O
            else -> null
        }
    }
}

@IgnoreExtraProperties
data class SalaFirebase(
    val modo: String = OnlineGameMode.INFINITO.firebaseValue,
    val estado: String = OnlineRoomStatus.ESPERANDO,
    val creadaEn: Long = 0L,
    val jugadores: JugadoresFirebase = JugadoresFirebase(),
    val partida: PartidaFirebase = PartidaFirebase(),
)

@IgnoreExtraProperties
data class JugadoresFirebase(
    val x: JugadorFirebase = JugadorFirebase(),
    val o: JugadorFirebase = JugadorFirebase(),
)

@IgnoreExtraProperties
data class JugadorFirebase(
    val id: String = "",
    val nombre: String = "",
    val conectado: Boolean = false,
    val quiereRevancha: Boolean = false,
)

@IgnoreExtraProperties
data class PartidaFirebase(
    val turno: String = "X",
    val tablero: List<String> = List(OnlineRoomConstants.BOARD_CELL_COUNT) { OnlineRoomConstants.EMPTY_CELL },
    val colaX: List<Int> = emptyList(),
    val colaO: List<Int> = emptyList(),
    val ganador: String = OnlineWinner.NONE,
    val lineaGanadora: List<Int> = emptyList(),
    val ultimoMovimiento: UltimoMovimientoFirebase = UltimoMovimientoFirebase(),
) {
    companion object {
        fun initial(startingTurn: String = "X"): PartidaFirebase = PartidaFirebase(
            turno = if (startingTurn == "O") "O" else "X",
            tablero = List(OnlineRoomConstants.BOARD_CELL_COUNT) { OnlineRoomConstants.EMPTY_CELL },
            colaX = emptyList(),
            colaO = emptyList(),
            ganador = OnlineWinner.NONE,
            lineaGanadora = emptyList(),
            ultimoMovimiento = UltimoMovimientoFirebase(
                casilla = -1,
                casillaOrigen = -1,
                jugador = "",
                secuencia = 0,
            ),
        )
    }
}

@IgnoreExtraProperties
data class UltimoMovimientoFirebase(
    val casilla: Int = -1,
    val casillaOrigen: Int = -1,
    val jugador: String = "",
    val secuencia: Int = 0,
)

data class OnlineSessionHandle(
    val roomCode: String,
    val seat: OnlineSeat,
    val userId: String,
    val mode: OnlineGameMode,
)

fun JugadoresFirebase.forSeat(seat: OnlineSeat): JugadorFirebase = when (seat) {
    OnlineSeat.X -> x
    OnlineSeat.O -> o
}

fun JugadoresFirebase.withSeat(seat: OnlineSeat, jugador: JugadorFirebase): JugadoresFirebase = when (seat) {
    OnlineSeat.X -> copy(x = jugador)
    OnlineSeat.O -> copy(o = jugador)
}

fun PartidaFirebase.normalizedBoard(): List<String> =
    List(OnlineRoomConstants.BOARD_CELL_COUNT) { index ->
        when (tablero.getOrNull(index)) {
            "X" -> "X"
            "O" -> "O"
            else -> OnlineRoomConstants.EMPTY_CELL
        }
    }

fun PartidaFirebase.toDomainBoard(): List<Player?> =
    normalizedBoard().map { cell ->
        when (cell) {
            "X" -> Player.X
            "O" -> Player.O
            else -> null
        }
    }

fun PartidaFirebase.fadingCellForX(mode: OnlineGameMode): Int? =
    if (mode == OnlineGameMode.INFINITO &&
        ganador.isEmpty() &&
        colaX.size >= OnlineRoomConstants.MAX_INFINITE_QUEUE_SIZE
    ) {
        colaX.firstOrNull()?.takeIf { it in 0 until OnlineRoomConstants.BOARD_CELL_COUNT }
    } else {
        null
    }

fun PartidaFirebase.fadingCellForO(mode: OnlineGameMode): Int? =
    if (mode == OnlineGameMode.INFINITO &&
        ganador.isEmpty() &&
        colaO.size >= OnlineRoomConstants.MAX_INFINITE_QUEUE_SIZE
    ) {
        colaO.firstOrNull()?.takeIf { it in 0 until OnlineRoomConstants.BOARD_CELL_COUNT }
    } else {
        null
    }

fun SalaFirebase.toDomainGameState(localSelectedCellIndex: Int? = null): GameState {
    val parsedMode = OnlineGameMode.fromFirebase(modo)
    val domainBoard = partida.toDomainBoard()
    val turnPlayer = if (partida.turno == "O") Player.O else Player.X
    val winnerPlayer = when (partida.ganador) {
        OnlineWinner.X -> Player.X
        OnlineWinner.O -> Player.O
        else -> null
    }
    val validWinningLine = if (
        winnerPlayer != null &&
        partida.lineaGanadora.size == GameState.MAX_PIECES_PER_PLAYER &&
        partida.lineaGanadora.all { it in 0 until GameState.BOARD_SIZE }
    ) {
        partida.lineaGanadora
    } else {
        emptyList()
    }

    val isFinishedWithoutWinner = winnerPlayer == null &&
        (partida.ganador == OnlineWinner.EMPATE || estado == OnlineRoomStatus.TERMINADA)

    val drawReason = if (isFinishedWithoutWinner) {
        when (parsedMode) {
            OnlineGameMode.SHIFT -> DrawReason.MOVE_LIMIT
            OnlineGameMode.CLASICO, OnlineGameMode.INFINITO -> DrawReason.BOARD_FULL
        }
    } else {
        null
    }

    val bothPlacedAllPieces =
        domainBoard.count { it == Player.X } >= GameState.MAX_PIECES_PER_PLAYER &&
            domainBoard.count { it == Player.O } >= GameState.MAX_PIECES_PER_PLAYER
    val isPlacementWinWithinFirstSixTurns =
        winnerPlayer != null &&
            partida.ultimoMovimiento.secuencia <= GameState.MAX_PIECES_PER_PLAYER * 2

    val phase = if (
        parsedMode == OnlineGameMode.SHIFT &&
        bothPlacedAllPieces &&
        !isPlacementWinWithinFirstSixTurns
    ) {
        GamePhase.MOVEMENT
    } else {
        GamePhase.PLACEMENT
    }

    val sanitizedSelection = if (
        phase == GamePhase.MOVEMENT &&
        winnerPlayer == null &&
        drawReason == null &&
        localSelectedCellIndex != null &&
        localSelectedCellIndex in 0 until GameState.BOARD_SIZE &&
        domainBoard[localSelectedCellIndex] == turnPlayer
    ) {
        localSelectedCellIndex
    } else {
        null
    }

    val shiftMovesCount = if (parsedMode == OnlineGameMode.SHIFT) {
        (partida.ultimoMovimiento.secuencia - (GameState.MAX_PIECES_PER_PLAYER * 2)).coerceAtLeast(0)
    } else {
        0
    }

    return GameState(
        board = domainBoard,
        currentPlayer = turnPlayer,
        phase = phase,
        selectedCellIndex = sanitizedSelection,
        winner = winnerPlayer,
        winningLine = validWinningLine,
        drawReason = drawReason,
        shiftMovesCount = shiftMovesCount,
        gameMode = GameMode.LOCAL_PVP,
        variant = parsedMode.toDomainVariant(),
    )
}
