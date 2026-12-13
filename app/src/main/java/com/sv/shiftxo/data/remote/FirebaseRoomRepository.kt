package com.sv.shiftxo.data.remote

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.domain.usecase.CheckWinnerUseCase
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.random.Random

sealed class OnlineRoomException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class FirebaseNotConfigured(cause: Throwable? = null) :
        OnlineRoomException("Firebase no está configurado (verifica google-services.json).", cause)

    class AuthFailed(cause: Throwable? = null) :
        OnlineRoomException("No se pudo iniciar sesión anónima en Firebase.", cause)

    class InvalidCode :
        OnlineRoomException("El código de sala debe tener 4 caracteres válidos (sin 0, O, 1, I, L).")

    class RoomNotFound :
        OnlineRoomException("No existe ninguna sala con ese código.")

    class RoomFull :
        OnlineRoomException("La sala ya tiene 2 jugadores.")

    class NotYourTurn :
        OnlineRoomException("Aún no es tu turno o la partida no está activa.")

    class InvalidMove :
        OnlineRoomException("Movimiento inválido para el estado actual del tablero.")

    class NetworkOrDatabaseError(details: String?, cause: Throwable? = null) :
        OnlineRoomException(details ?: "Error de conexión con Firebase Realtime Database.", cause)
}

interface OnlineRoomRepository {
    suspend fun ensureSignedIn(): Result<String>
    suspend fun createRoom(
        mode: OnlineGameMode,
        playerName: String = "Jugador X",
    ): Result<OnlineSessionHandle>

    suspend fun joinRoom(
        rawCode: String,
        playerName: String = "Jugador O",
    ): Result<OnlineSessionHandle>

    fun observeRoom(
        roomCode: String,
        seat: OnlineSeat,
    ): Flow<SalaFirebase>

    suspend fun submitMove(
        roomCode: String,
        seat: OnlineSeat,
        toCell: Int,
        fromCell: Int? = null,
    ): Result<Unit>

    suspend fun requestRematch(
        roomCode: String,
        seat: OnlineSeat,
    ): Result<Unit>

    suspend fun leaveRoom(
        roomCode: String,
        seat: OnlineSeat,
        deleteIfWaiting: Boolean = false,
    )

    fun setConnectionOnline(online: Boolean)
}

class NoOpOnlineRoomRepository : OnlineRoomRepository {
    override suspend fun ensureSignedIn(): Result<String> =
        Result.failure(OnlineRoomException.FirebaseNotConfigured())

    override suspend fun createRoom(mode: OnlineGameMode, playerName: String): Result<OnlineSessionHandle> =
        Result.failure(OnlineRoomException.FirebaseNotConfigured())

    override suspend fun joinRoom(rawCode: String, playerName: String): Result<OnlineSessionHandle> =
        Result.failure(OnlineRoomException.FirebaseNotConfigured())

    override fun observeRoom(roomCode: String, seat: OnlineSeat): Flow<SalaFirebase> = emptyFlow()

    override suspend fun submitMove(
        roomCode: String,
        seat: OnlineSeat,
        toCell: Int,
        fromCell: Int?,
    ): Result<Unit> = Result.failure(OnlineRoomException.FirebaseNotConfigured())

    override suspend fun requestRematch(roomCode: String, seat: OnlineSeat): Result<Unit> =
        Result.failure(OnlineRoomException.FirebaseNotConfigured())

    override suspend fun leaveRoom(
        roomCode: String,
        seat: OnlineSeat,
        deleteIfWaiting: Boolean,
    ) = Unit

    override fun setConnectionOnline(online: Boolean) = Unit
}

class FirebaseRoomRepository(
    context: Context,
    private val checkWinnerUseCase: CheckWinnerUseCase = CheckWinnerUseCase(),
) : OnlineRoomRepository {

    private val appContext: Context = context.applicationContext
    private val authMutex = Mutex()

    private data class FirebaseClients(
        val auth: FirebaseAuth,
        val database: FirebaseDatabase,
    )

    private fun obtainFirebaseClients(): Result<FirebaseClients> = runCatching {
        if (FirebaseApp.getApps(appContext).isEmpty() && FirebaseApp.initializeApp(appContext) == null) {
            throw OnlineRoomException.FirebaseNotConfigured()
        }
        FirebaseClients(
            auth = FirebaseAuth.getInstance(),
            database = FirebaseDatabase.getInstance(),
        )
    }.recoverCatching { throwable ->
        if (throwable is OnlineRoomException) throw throwable
        throw OnlineRoomException.FirebaseNotConfigured(throwable)
    }

    override suspend fun ensureSignedIn(): Result<String> {
        val clients = obtainFirebaseClients().getOrElse { return Result.failure(it) }
        val existingUid = clients.auth.currentUser?.uid
        if (!existingUid.isNullOrBlank()) {
            return Result.success(existingUid)
        }
        return authMutex.withLock {
            val cachedUid = clients.auth.currentUser?.uid
            if (!cachedUid.isNullOrBlank()) {
                return@withLock Result.success(cachedUid)
            }
            runCatching {
                val authResult = clients.auth.signInAnonymously().await()
                val uid = authResult.user?.uid
                if (uid.isNullOrBlank()) {
                    throw OnlineRoomException.AuthFailed()
                }
                uid
            }.recoverCatching { throwable ->
                if (throwable is OnlineRoomException) throw throwable
                throw OnlineRoomException.AuthFailed(throwable)
            }
        }
    }

    override suspend fun createRoom(
        mode: OnlineGameMode,
        playerName: String,
    ): Result<OnlineSessionHandle> {
        val clients = obtainFirebaseClients().getOrElse { return Result.failure(it) }
        val uid = ensureSignedIn().getOrElse { return Result.failure(it) }
        val cleanName = playerName.trim().ifEmpty { "Jugador X" }.take(MAX_PLAYER_NAME_LENGTH)
        val salasRef = clients.database.getReference(OnlineRoomConstants.SALAS_NODE)

        repeat(MAX_CODE_GENERATION_ATTEMPTS) {
            val candidateCode = generateRoomCode()
            val roomRef = salasRef.child(candidateCode)
            val newSala = SalaFirebase(
                modo = mode.firebaseValue,
                estado = OnlineRoomStatus.ESPERANDO,
                creadaEn = System.currentTimeMillis(),
                jugadores = JugadoresFirebase(
                    x = JugadorFirebase(
                        id = uid,
                        nombre = cleanName,
                        conectado = true,
                        quiereRevancha = false,
                    ),
                    o = JugadorFirebase(),
                ),
                partida = PartidaFirebase.initial(startingTurn = "X"),
            )

            val txOutcome = roomRef.awaitTransaction { currentData ->
                if (currentData.value != null) {
                    // Code collision with an existing room; abort and generate a fresh code
                    return@awaitTransaction Transaction.abort()
                }
                currentData.value = newSala
                Transaction.success(currentData)
            }

            if (txOutcome.error != null) {
                return Result.failure(
                    OnlineRoomException.NetworkOrDatabaseError(txOutcome.error.message, txOutcome.error.toException()),
                )
            }
            if (txOutcome.committed) {
                return Result.success(
                    OnlineSessionHandle(
                        roomCode = candidateCode,
                        seat = OnlineSeat.X,
                        userId = uid,
                        mode = mode,
                    ),
                )
            }
        }

        return Result.failure(
            OnlineRoomException.NetworkOrDatabaseError("No se pudo generar un código de sala libre. Intenta de nuevo."),
        )
    }

    override suspend fun joinRoom(
        rawCode: String,
        playerName: String,
    ): Result<OnlineSessionHandle> {
        val code = normalizeRoomCode(rawCode)
        if (!isValidRoomCode(code)) {
            return Result.failure(OnlineRoomException.InvalidCode())
        }

        val clients = obtainFirebaseClients().getOrElse { return Result.failure(it) }
        val uid = ensureSignedIn().getOrElse { return Result.failure(it) }
        val cleanName = playerName.trim().ifEmpty { "Jugador O" }.take(MAX_PLAYER_NAME_LENGTH)
        val roomRef = clients.database.getReference(OnlineRoomConstants.SALAS_NODE).child(code)

        var assignedSeat: OnlineSeat? = null
        var resolvedMode: OnlineGameMode = OnlineGameMode.INFINITO
        var abortReason: OnlineRoomException? = null

        val txOutcome = roomRef.awaitTransaction { currentData ->
            assignedSeat = null
            abortReason = null

            // Cold-cache first pass: let Firebase fetch actual server value before deciding
            if (currentData.value == null) {
                return@awaitTransaction Transaction.success(currentData)
            }

            val sala = currentData.getValue(SalaFirebase::class.java)
                ?: return@awaitTransaction Transaction.success(currentData)

            resolvedMode = OnlineGameMode.fromFirebase(sala.modo)

            when {
                sala.jugadores.x.id == uid -> {
                    assignedSeat = OnlineSeat.X
                    currentData.child("jugadores").child("x").child("conectado").value = true
                    Transaction.success(currentData)
                }

                sala.jugadores.o.id == uid -> {
                    assignedSeat = OnlineSeat.O
                    currentData.child("jugadores").child("o").child("conectado").value = true
                    if (sala.estado == OnlineRoomStatus.ESPERANDO) {
                        currentData.child("estado").value = OnlineRoomStatus.JUGANDO
                    }
                    Transaction.success(currentData)
                }

                sala.jugadores.o.id.isEmpty() && sala.jugadores.x.id.isNotEmpty() -> {
                    assignedSeat = OnlineSeat.O
                    currentData.child("jugadores").child("o").value = JugadorFirebase(
                        id = uid,
                        nombre = cleanName,
                        conectado = true,
                        quiereRevancha = false,
                    )
                    if (sala.estado == OnlineRoomStatus.ESPERANDO) {
                        currentData.child("estado").value = OnlineRoomStatus.JUGANDO
                    }
                    Transaction.success(currentData)
                }

                else -> {
                    abortReason = OnlineRoomException.RoomFull()
                    Transaction.abort()
                }
            }
        }

        if (txOutcome.error != null) {
            return Result.failure(
                OnlineRoomException.NetworkOrDatabaseError(txOutcome.error.message, txOutcome.error.toException()),
            )
        }
        if (!txOutcome.committed) {
            return Result.failure(abortReason ?: OnlineRoomException.RoomFull())
        }
        val finalSnapshot = txOutcome.snapshot
        val seat = assignedSeat
        if (finalSnapshot == null || !finalSnapshot.exists() || seat == null) {
            return Result.failure(OnlineRoomException.RoomNotFound())
        }

        return Result.success(
            OnlineSessionHandle(
                roomCode = code,
                seat = seat,
                userId = uid,
                mode = resolvedMode,
            ),
        )
    }

    override fun observeRoom(
        roomCode: String,
        seat: OnlineSeat,
    ): Flow<SalaFirebase> = callbackFlow {
        val code = normalizeRoomCode(roomCode)
        val clients = obtainFirebaseClients().getOrElse { throwable ->
            close(throwable)
            return@callbackFlow
        }

        val roomRef = clients.database.getReference(OnlineRoomConstants.SALAS_NODE).child(code)
        // Strict Golden Rule #7: onDisconnect().setValue(false) ONLY on jugadores/{x|o}/conectado
        val conectadoRef = roomRef
            .child("jugadores")
            .child(seat.firebaseKey)
            .child("conectado")
        val infoConnectedRef = clients.database.getReference(OnlineRoomConstants.INFO_CONNECTED_PATH)

        // Avoid redundant initial `conectado = true` write right after createRoom/joinRoom already set it,
        // while always arming onDisconnect().setValue(false) and restoring `conectado = true` on every reconnect.
        var isFirstConnectionEvent = true
        var lastObservedMyConnected: Boolean? = true

        val infoConnectedListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val isConnected = snapshot.getValue(Boolean::class.java) == true
                if (!isConnected) {
                    isFirstConnectionEvent = false
                    lastObservedMyConnected = false
                    return
                }
                if (isActive) {
                    val needsConnectedWrite = !isFirstConnectionEvent || lastObservedMyConnected != true
                    isFirstConnectionEvent = false
                    conectadoRef.onDisconnect().setValue(false).addOnCompleteListener {
                        if (isActive && (needsConnectedWrite || lastObservedMyConnected != true)) {
                            conectadoRef.setValue(true)
                        }
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }

        val roomListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    close(OnlineRoomException.RoomNotFound())
                    return
                }
                val sala = snapshot.getValue(SalaFirebase::class.java) ?: return
                lastObservedMyConnected = sala.jugadores.forSeat(seat).conectado
                trySend(sala)
            }

            override fun onCancelled(error: DatabaseError) {
                close(OnlineRoomException.NetworkOrDatabaseError(error.message, error.toException()))
            }
        }

        infoConnectedRef.addValueEventListener(infoConnectedListener)
        roomRef.addValueEventListener(roomListener)

        awaitClose {
            infoConnectedRef.removeEventListener(infoConnectedListener)
            roomRef.removeEventListener(roomListener)
        }
    }

    override suspend fun submitMove(
        roomCode: String,
        seat: OnlineSeat,
        toCell: Int,
        fromCell: Int?,
    ): Result<Unit> {
        val code = normalizeRoomCode(roomCode)
        if (!isValidRoomCode(code)) {
            return Result.failure(OnlineRoomException.InvalidCode())
        }
        val clients = obtainFirebaseClients().getOrElse { return Result.failure(it) }
        val uid = ensureSignedIn().getOrElse { return Result.failure(it) }
        val roomRef = clients.database.getReference(OnlineRoomConstants.SALAS_NODE).child(code)

        var abortReason: OnlineRoomException? = null
        var moveApplied = false

        val txOutcome = roomRef.awaitTransaction { currentData ->
            abortReason = null
            moveApplied = false

            if (currentData.value == null) {
                return@awaitTransaction Transaction.success(currentData)
            }

            val sala = currentData.getValue(SalaFirebase::class.java)
                ?: return@awaitTransaction Transaction.success(currentData)

            if (sala.jugadores.forSeat(seat).id != uid ||
                sala.estado != OnlineRoomStatus.JUGANDO ||
                sala.partida.ganador.isNotEmpty() ||
                sala.partida.turno != seat.playerSymbol
            ) {
                abortReason = OnlineRoomException.NotYourTurn()
                return@awaitTransaction Transaction.abort()
            }

            val mode = OnlineGameMode.fromFirebase(sala.modo)
            val computed = calculateTurnOutcome(
                mode = mode,
                currentPartida = sala.partida,
                seat = seat,
                toCell = toCell,
                fromCell = fromCell,
                checkWinnerUseCase = checkWinnerUseCase,
            )

            if (computed == null) {
                abortReason = OnlineRoomException.InvalidMove()
                return@awaitTransaction Transaction.abort()
            }

            // Golden Rule #5: replace complete `partida` node atomically in one operation
            currentData.child("partida").value = computed.updatedPartida
            if (computed.updatedRoomStatus != sala.estado) {
                currentData.child("estado").value = computed.updatedRoomStatus
            }
            moveApplied = true
            Transaction.success(currentData)
        }

        if (txOutcome.error != null) {
            return Result.failure(
                OnlineRoomException.NetworkOrDatabaseError(txOutcome.error.message, txOutcome.error.toException()),
            )
        }
        if (!txOutcome.committed) {
            return Result.failure(abortReason ?: OnlineRoomException.NotYourTurn())
        }
        if (txOutcome.snapshot == null || !txOutcome.snapshot.exists() || !moveApplied) {
            return Result.failure(OnlineRoomException.RoomNotFound())
        }

        return Result.success(Unit)
    }

    override suspend fun requestRematch(
        roomCode: String,
        seat: OnlineSeat,
    ): Result<Unit> {
        val code = normalizeRoomCode(roomCode)
        if (!isValidRoomCode(code)) {
            return Result.failure(OnlineRoomException.InvalidCode())
        }
        val clients = obtainFirebaseClients().getOrElse { return Result.failure(it) }
        val uid = ensureSignedIn().getOrElse { return Result.failure(it) }
        val roomRef = clients.database.getReference(OnlineRoomConstants.SALAS_NODE).child(code)

        var applied = false

        val txOutcome = roomRef.awaitTransaction { currentData ->
            applied = false

            if (currentData.value == null) {
                return@awaitTransaction Transaction.success(currentData)
            }

            val sala = currentData.getValue(SalaFirebase::class.java)
                ?: return@awaitTransaction Transaction.success(currentData)

            if (sala.estado != OnlineRoomStatus.TERMINADA || sala.jugadores.forSeat(seat).id != uid) {
                return@awaitTransaction Transaction.abort()
            }

            val otherReady = sala.jugadores.forSeat(seat.opponent()).quiereRevancha
            if (otherReady) {
                val nextStarter = calculateRematchNextStarter(sala.partida)
                currentData.child("jugadores").child("x").child("quiereRevancha").value = false
                currentData.child("jugadores").child("o").child("quiereRevancha").value = false
                currentData.child("partida").value = PartidaFirebase.initial(startingTurn = nextStarter)
                currentData.child("estado").value = OnlineRoomStatus.JUGANDO
            } else {
                currentData.child("jugadores")
                    .child(seat.firebaseKey)
                    .child("quiereRevancha")
                    .value = true
            }

            applied = true
            Transaction.success(currentData)
        }

        if (txOutcome.error != null) {
            return Result.failure(
                OnlineRoomException.NetworkOrDatabaseError(txOutcome.error.message, txOutcome.error.toException()),
            )
        }
        if (!txOutcome.committed || txOutcome.snapshot == null || !txOutcome.snapshot.exists() || !applied) {
            return Result.failure(
                OnlineRoomException.NetworkOrDatabaseError("No se pudo registrar la solicitud de revancha."),
            )
        }

        return Result.success(Unit)
    }

    override suspend fun leaveRoom(
        roomCode: String,
        seat: OnlineSeat,
        deleteIfWaiting: Boolean,
    ) {
        val code = normalizeRoomCode(roomCode)
        if (!isValidRoomCode(code)) return
        val clients = obtainFirebaseClients().getOrNull() ?: return
        val roomRef = clients.database.getReference(OnlineRoomConstants.SALAS_NODE).child(code)
        val conectadoRef = roomRef
            .child("jugadores")
            .child(seat.firebaseKey)
            .child("conectado")

        // Always cancel pending onDisconnect first so no stale disconnect write fires after cleanup
        runCatching { conectadoRef.onDisconnect().cancel().await() }

        val currentUid = clients.auth.currentUser?.uid
        if (deleteIfWaiting && seat == OnlineSeat.X && !currentUid.isNullOrBlank()) {
            // Atomically delete the waiting room ONLY if no opponent has joined yet;
            // if Player O joined in the same millisecond, fall back to marking X disconnected.
            val deleteResult = runCatching {
                roomRef.awaitTransaction { currentData ->
                    if (currentData.value == null) {
                        return@awaitTransaction Transaction.success(currentData)
                    }
                    val sala = currentData.getValue(SalaFirebase::class.java)
                        ?: return@awaitTransaction Transaction.success(currentData)

                    if (sala.estado == OnlineRoomStatus.ESPERANDO &&
                        sala.jugadores.x.id == currentUid &&
                        sala.jugadores.o.id.isEmpty()
                    ) {
                        currentData.value = null
                    } else if (sala.jugadores.forSeat(seat).id == currentUid) {
                        currentData.child("jugadores").child(seat.firebaseKey).child("conectado").value = false
                    }
                    Transaction.success(currentData)
                }
            }
            if (deleteResult.isSuccess && deleteResult.getOrNull()?.error == null) {
                return
            }
        }

        runCatching { conectadoRef.setValue(false).await() }
    }

    override fun setConnectionOnline(online: Boolean) {
        val clients = obtainFirebaseClients().getOrNull() ?: return
        runCatching {
            if (online) {
                clients.database.goOnline()
            } else {
                clients.database.goOffline()
            }
        }
    }

    companion object {
        private const val MAX_CODE_GENERATION_ATTEMPTS = 6
        private const val MAX_PLAYER_NAME_LENGTH = 24

        fun normalizeRoomCode(rawCode: String): String =
            rawCode.trim().uppercase(Locale.ROOT)

        fun isValidRoomCode(code: String): Boolean =
            code.length == OnlineRoomConstants.ROOM_CODE_LENGTH &&
                code.all { it in OnlineRoomConstants.ROOM_CODE_ALPHABET }

        fun generateRoomCode(random: Random = Random.Default): String {
            val alphabet = OnlineRoomConstants.ROOM_CODE_ALPHABET
            return buildString(OnlineRoomConstants.ROOM_CODE_LENGTH) {
                repeat(OnlineRoomConstants.ROOM_CODE_LENGTH) {
                    append(alphabet[random.nextInt(alphabet.length)])
                }
            }
        }
    }
}

internal data class ComputedTurnOutcome(
    val updatedPartida: PartidaFirebase,
    val updatedRoomStatus: String,
)

internal fun calculateTurnOutcome(
    mode: OnlineGameMode,
    currentPartida: PartidaFirebase,
    seat: OnlineSeat,
    toCell: Int,
    fromCell: Int?,
    checkWinnerUseCase: CheckWinnerUseCase = CheckWinnerUseCase(),
): ComputedTurnOutcome? {
    if (toCell !in 0 until OnlineRoomConstants.BOARD_CELL_COUNT) return null

    val playerSymbol = seat.playerSymbol
    val opponentSymbol = seat.opponent().playerSymbol
    if (currentPartida.turno != playerSymbol || currentPartida.ganador.isNotEmpty()) return null

    val board = currentPartida.normalizedBoard().toMutableList()
    if (board[toCell].isNotEmpty()) return null

    var nextColaX = currentPartida.colaX
    var nextColaO = currentPartida.colaO
    var originCell = -1
    val nextSecuencia = currentPartida.ultimoMovimiento.secuencia + 1

    when (mode) {
        OnlineGameMode.CLASICO -> {
            if (fromCell != null) return null
            board[toCell] = playerSymbol
            nextColaX = emptyList()
            nextColaO = emptyList()
        }

        OnlineGameMode.INFINITO -> {
            if (fromCell != null) return null
            val activeQueue = (if (seat == OnlineSeat.X) currentPartida.colaX else currentPartida.colaO)
                .filter { it in 0 until OnlineRoomConstants.BOARD_CELL_COUNT }
                .toMutableList()

            while (activeQueue.size >= OnlineRoomConstants.MAX_INFINITE_QUEUE_SIZE) {
                val oldestIndex = activeQueue.removeAt(0)
                board[oldestIndex] = OnlineRoomConstants.EMPTY_CELL
            }
            activeQueue.add(toCell)
            board[toCell] = playerSymbol

            if (seat == OnlineSeat.X) {
                nextColaX = activeQueue.toList()
                nextColaO = currentPartida.colaO.filter { it in 0 until OnlineRoomConstants.BOARD_CELL_COUNT }
            } else {
                nextColaX = currentPartida.colaX.filter { it in 0 until OnlineRoomConstants.BOARD_CELL_COUNT }
                nextColaO = activeQueue.toList()
            }
        }

        OnlineGameMode.SHIFT -> {
            val ownPiecesOnBoard = board.count { it == playerSymbol }
            if (ownPiecesOnBoard < GameState.MAX_PIECES_PER_PLAYER) {
                if (fromCell != null) return null
                board[toCell] = playerSymbol
            } else {
                if (fromCell == null ||
                    fromCell !in 0 until OnlineRoomConstants.BOARD_CELL_COUNT ||
                    fromCell == toCell ||
                    board[fromCell] != playerSymbol
                ) {
                    return null
                }
                board[fromCell] = OnlineRoomConstants.EMPTY_CELL
                board[toCell] = playerSymbol
                originCell = fromCell
            }
            nextColaX = emptyList()
            nextColaO = emptyList()
        }
    }

    val domainBoard = board.map { cell ->
        when (cell) {
            "X" -> Player.X
            "O" -> Player.O
            else -> null
        }
    }
    val winResult = checkWinnerUseCase(domainBoard)

    val isDraw = winResult == null && when (mode) {
        OnlineGameMode.CLASICO -> board.none { it.isEmpty() }
        OnlineGameMode.INFINITO -> false
        OnlineGameMode.SHIFT -> {
            val shiftMovesCount = (nextSecuencia - (GameState.MAX_PIECES_PER_PLAYER * 2)).coerceAtLeast(0)
            shiftMovesCount >= GameState.MAX_SHIFT_MOVES
        }
    }

    val winnerValue = when {
        winResult != null -> winResult.winner.name
        isDraw -> OnlineWinner.EMPATE
        else -> OnlineWinner.NONE
    }
    val winningLine = winResult?.winningLine ?: emptyList()
    val isFinished = winnerValue.isNotEmpty()
    val nextTurn = if (isFinished) playerSymbol else opponentSymbol
    val nextRoomStatus = if (isFinished) OnlineRoomStatus.TERMINADA else OnlineRoomStatus.JUGANDO

    val updatedPartida = PartidaFirebase(
        turno = nextTurn,
        tablero = board.toList(),
        colaX = nextColaX,
        colaO = nextColaO,
        ganador = winnerValue,
        lineaGanadora = winningLine,
        ultimoMovimiento = UltimoMovimientoFirebase(
            casilla = toCell,
            casillaOrigen = originCell,
            jugador = playerSymbol,
            secuencia = nextSecuencia,
        ),
    )

    return ComputedTurnOutcome(
        updatedPartida = updatedPartida,
        updatedRoomStatus = nextRoomStatus,
    )
}

internal fun calculateRematchNextStarter(finishedPartida: PartidaFirebase): String {
    val seq = finishedPartida.ultimoMovimiento.secuencia
    val lastMover = finishedPartida.ultimoMovimiento.jugador
    if (seq > 0 && (lastMover == "X" || lastMover == "O")) {
        val lastMoverOpponent = if (lastMover == "X") "O" else "X"
        // Odd sequence => round starter made the final move; Even sequence => opponent of starter made the final move
        return if (seq % 2 == 1) lastMoverOpponent else lastMover
    }
    return if (finishedPartida.turno == "X") "O" else "X"
}

private data class FirebaseTransactionResult(
    val error: DatabaseError?,
    val committed: Boolean,
    val snapshot: DataSnapshot?,
)

private suspend fun DatabaseReference.awaitTransaction(
    fireLocalEvents: Boolean = false,
    block: (MutableData) -> Transaction.Result,
): FirebaseTransactionResult = suspendCancellableCoroutine { continuation ->
    runTransaction(
        object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result = block(currentData)

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?,
            ) {
                if (continuation.isActive) {
                    continuation.resume(
                        FirebaseTransactionResult(
                            error = error,
                            committed = committed,
                            snapshot = currentData,
                        ),
                    )
                }
            }
        },
        fireLocalEvents,
    )
}
