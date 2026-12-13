package com.sv.shiftxo.presentation.viewmodel

import com.sv.shiftxo.data.remote.JugadorFirebase
import com.sv.shiftxo.data.remote.JugadoresFirebase
import com.sv.shiftxo.data.remote.OnlineGameMode
import com.sv.shiftxo.data.remote.OnlineRoomRepository
import com.sv.shiftxo.data.remote.OnlineRoomStatus
import com.sv.shiftxo.data.remote.OnlineSeat
import com.sv.shiftxo.data.remote.OnlineSessionHandle
import com.sv.shiftxo.data.remote.PartidaFirebase
import com.sv.shiftxo.data.remote.SalaFirebase
import com.sv.shiftxo.data.remote.calculateRematchNextStarter
import com.sv.shiftxo.data.remote.calculateTurnOutcome
import com.sv.shiftxo.data.remote.forSeat
import com.sv.shiftxo.data.remote.withSeat
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.state.GameFeedbackEvent
import com.sv.shiftxo.presentation.ui.sanitizeRoomCodeInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineGameViewModelTest {

    @Test
    fun `blocks input when waiting or not my turn and deduplicates identical secuencia snapshots`() {
        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val eventsX = mutableListOf<GameFeedbackEvent>()
        val collectJob = collectFeedback(vmX, eventsX)

        try {
            vmX.createOnlineRoom(mode = OnlineGameMode.CLASICO)

            // Waiting for opponent: input must be blocked
            assertEquals(OnlineRoomStatus.ESPERANDO, vmX.uiState.value.onlineState.roomStatus)
            assertFalse(vmX.uiState.value.isBoardInputEnabled)
            vmX.onCellTap(0)
            assertEquals(0, fakeRepo.submitMoveCalls)

            // Player O joins -> status becomes JUGANDO, X's turn
            val roomCode = vmX.uiState.value.onlineState.roomCode
            val vmO = createTestViewModel(fakeRepo, uid = "uid-o")
            vmO.joinOnlineRoom(roomCode)

            assertEquals(OnlineRoomStatus.JUGANDO, vmX.uiState.value.onlineState.roomStatus)
            assertTrue(vmX.uiState.value.isBoardInputEnabled)
            assertFalse(vmO.uiState.value.isBoardInputEnabled)

            // O tries to tap during X's turn -> blocked
            vmO.onCellTap(4)
            assertEquals(0, fakeRepo.submitMoveCalls)

            // X taps cell 0 -> secuencia becomes 1, PiecePlaced(1) fires once
            vmX.onCellTap(0)
            assertEquals(1, fakeRepo.submitMoveCalls)
            assertEquals(Player.X, vmX.uiState.value.gameState.board[0])
            assertEquals(listOf<GameFeedbackEvent>(GameFeedbackEvent.PiecePlaced(1)), eventsX)
            val firstLandingSeq = vmX.uiState.value.lastLanding?.sequence
            assertNotNull(firstLandingSeq)

            // Simulate rival brief disconnect & reconnect (same secuencia = 1) -> zero duplicate effects
            fakeRepo.setConnected(OnlineSeat.O, false)
            assertTrue(vmX.uiState.value.onlineState.isOpponentDisconnected)
            fakeRepo.setConnected(OnlineSeat.O, true)
            assertFalse(vmX.uiState.value.onlineState.isOpponentDisconnected)

            assertEquals(listOf<GameFeedbackEvent>(GameFeedbackEvent.PiecePlaced(1)), eventsX)
            assertEquals(firstLandingSeq, vmX.uiState.value.lastLanding?.sequence)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun `rematch resets secuencia tracker to 0 so first move of rematch fires audio haptics and shader`() {
        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val vmO = createTestViewModel(fakeRepo, uid = "uid-o")
        val eventsX = mutableListOf<GameFeedbackEvent>()
        val collectJob = collectFeedback(vmX, eventsX)

        try {
            vmX.createOnlineRoom(mode = OnlineGameMode.CLASICO)
            val code = vmX.uiState.value.onlineState.roomCode
            vmO.joinOnlineRoom(code)

            // Round 1: X wins [0, 1, 2] on secuencia = 5
            vmX.onCellTap(0) // seq 1 (X)
            vmO.onCellTap(3) // seq 2 (O)
            vmX.onCellTap(1) // seq 3 (X)
            vmO.onCellTap(4) // seq 4 (O)
            vmX.onCellTap(2) // seq 5 (X wins)

            assertEquals(OnlineRoomStatus.TERMINADA, vmX.uiState.value.onlineState.roomStatus)
            assertEquals(Player.X, vmX.uiState.value.gameState.winner)
            assertEquals(1, vmX.uiState.value.scoreX)
            val round1FinalLandingSeq = vmX.uiState.value.lastLanding?.sequence ?: 0

            eventsX.clear()

            // Both players request rematch -> board resets in same room, starter alternates to O, secuencia = 0
            vmX.requestOnlineRematch()
            assertTrue(vmX.uiState.value.onlineState.myWantsRematch)
            vmO.requestOnlineRematch()

            assertEquals(OnlineRoomStatus.JUGANDO, vmX.uiState.value.onlineState.roomStatus)
            assertEquals(0, vmX.uiState.value.onlineState.lastSequence)
            assertEquals(Player.O, vmX.uiState.value.gameState.currentPlayer)
            assertTrue(vmX.uiState.value.pieces.isEmpty())
            assertNull(vmX.uiState.value.lastLanding)
            assertEquals(1, vmX.uiState.value.scoreX)
            // Empty rematch reset must not emit spurious placement sounds
            assertTrue(eventsX.isEmpty())

            // First move of Round 2 by O (secuencia = 1) -> MUST fire PiecePlaced(1) and bump LandingPulse.sequence
            vmO.onCellTap(4)

            assertEquals(Player.O, vmX.uiState.value.gameState.board[4])
            assertEquals(listOf<GameFeedbackEvent>(GameFeedbackEvent.PiecePlaced(1)), eventsX)
            val round2FirstLandingSeq = vmX.uiState.value.lastLanding?.sequence ?: 0
            assertTrue(round2FirstLandingSeq > round1FinalLandingSeq)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun `coalesced rematch snapshot jumping directly from secuencia 5 to 1 still fires first move effects`() {
        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val vmO = createTestViewModel(fakeRepo, uid = "uid-o")
        val eventsX = mutableListOf<GameFeedbackEvent>()
        val collectJob = collectFeedback(vmX, eventsX)

        try {
            vmX.createOnlineRoom(mode = OnlineGameMode.CLASICO)
            vmO.joinOnlineRoom(vmX.uiState.value.onlineState.roomCode)

            vmX.onCellTap(0)
            vmO.onCellTap(3)
            vmX.onCellTap(1)
            vmO.onCellTap(4)
            vmX.onCellTap(2) // seq 5 (X wins)
            eventsX.clear()

            // Simulate coalesced snapshot: rematch reset + O's first move arrive together at secuencia = 1
            val directFirstMovePartida = PartidaFirebase.initial(startingTurn = "O").let { initial ->
                calculateTurnOutcome(
                    mode = OnlineGameMode.CLASICO,
                    currentPartida = initial,
                    seat = OnlineSeat.O,
                    toCell = 8,
                    fromCell = null,
                )!!.updatedPartida
            }
            fakeRepo.forceRoomSnapshot(
                fakeRepo.currentSala()!!.copy(
                    estado = OnlineRoomStatus.JUGANDO,
                    partida = directFirstMovePartida,
                ),
            )

            assertEquals(1, vmX.uiState.value.onlineState.lastSequence)
            assertEquals(1, vmX.uiState.value.pieces.size)
            assertEquals(Player.O, vmX.uiState.value.gameState.board[8])
            assertEquals(listOf<GameFeedbackEvent>(GameFeedbackEvent.PiecePlaced(1)), eventsX)
            assertNotNull(vmX.uiState.value.lastLanding)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun `online SHIFT mode handles piece selection locally without Firebase writes until valid destination tap`() {
        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val vmO = createTestViewModel(fakeRepo, uid = "uid-o")
        val eventsX = mutableListOf<GameFeedbackEvent>()
        val collectJob = collectFeedback(vmX, eventsX)

        try {
            vmX.createOnlineRoom(mode = OnlineGameMode.SHIFT)
            vmO.joinOnlineRoom(vmX.uiState.value.onlineState.roomCode)

            // 6 placements without winner -> X: 0, 4, 5 | O: 1, 2, 3
            vmX.onCellTap(0)
            vmO.onCellTap(1)
            vmX.onCellTap(4)
            vmO.onCellTap(2)
            vmX.onCellTap(5)
            vmO.onCellTap(3)

            assertEquals(6, fakeRepo.submitMoveCalls)
            assertEquals(GamePhase.MOVEMENT, vmX.uiState.value.gameState.phase)
            assertEquals(Player.X, vmX.uiState.value.gameState.currentPlayer)
            val pieceAt5BeforeMove = vmX.uiState.value.pieces.first { it.cellIndex == 5 }.id
            eventsX.clear()

            // Select own piece at 0 -> local UI selection only, 0 Firebase writes
            vmX.onCellTap(0)
            assertEquals(0, vmX.uiState.value.gameState.selectedCellIndex)
            assertEquals(6, fakeRepo.submitMoveCalls)

            // Switch selection to own piece at 5 -> local UI selection only, 0 Firebase writes
            vmX.onCellTap(5)
            assertEquals(5, vmX.uiState.value.gameState.selectedCellIndex)
            assertEquals(6, fakeRepo.submitMoveCalls)

            // Tap opponent piece at 1 -> ignored, selection stays 5, 0 Firebase writes
            vmX.onCellTap(1)
            assertEquals(5, vmX.uiState.value.gameState.selectedCellIndex)
            assertEquals(6, fakeRepo.submitMoveCalls)

            // Tap valid empty destination cell 8 -> writes once to Firebase and wins diagonal [0, 4, 8]
            vmX.onCellTap(8)
            assertEquals(7, fakeRepo.submitMoveCalls)
            assertEquals(5, fakeRepo.lastFromCell)
            assertEquals(8, fakeRepo.lastToCell)

            assertNull(vmX.uiState.value.gameState.selectedCellIndex)
            assertNull(vmX.uiState.value.gameState.board[5])
            assertEquals(Player.X, vmX.uiState.value.gameState.board[8])
            assertEquals(Player.X, vmX.uiState.value.gameState.winner)
            assertEquals(listOf(0, 4, 8), vmX.uiState.value.gameState.winningLine)
            // Piece identity preserved across slide for smooth spring physics
            val pieceAt8AfterMove = vmX.uiState.value.pieces.first { it.cellIndex == 8 }.id
            assertEquals(pieceAt5BeforeMove, pieceAt8AfterMove)
            assertTrue(eventsX.contains(GameFeedbackEvent.PieceMoved(7)))
            assertTrue(eventsX.contains(GameFeedbackEvent.RoundWon(Player.X)))
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun `online INFINITO mode exposes fading cola0 cell and removes oldest piece on 4th placement with unique piece ids`() {
        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val vmO = createTestViewModel(fakeRepo, uid = "uid-o")

        vmX.createOnlineRoom(mode = OnlineGameMode.INFINITO)
        vmO.joinOnlineRoom(vmX.uiState.value.onlineState.roomCode)

        // X places 0, 4, 5 | O places 1, 2, 3 (no winner)
        vmX.onCellTap(0)
        vmO.onCellTap(1)
        vmX.onCellTap(4)
        vmO.onCellTap(2)
        assertNull(vmX.uiState.value.onlineState.fadingCellX)
        vmX.onCellTap(5) // X now has 3 pieces [0, 4, 5] -> fadingCellX = 0
        assertEquals(0, vmX.uiState.value.onlineState.fadingCellX)
        vmO.onCellTap(3) // O now has 3 pieces [1, 2, 3] -> fadingCellO = 1
        assertEquals(0, vmX.uiState.value.onlineState.fadingCellX)
        assertEquals(1, vmX.uiState.value.onlineState.fadingCellO)

        // X places 4th piece at 7 -> oldest X at 0 disappears, colaX becomes [4, 5, 7], fadingCellX = 4
        vmX.onCellTap(7)
        val stateAfter4th = vmX.uiState.value
        assertNull(stateAfter4th.gameState.board[0])
        assertEquals(Player.X, stateAfter4th.gameState.board[7])
        assertEquals(4, stateAfter4th.onlineState.fadingCellX)
        assertEquals(false, stateAfter4th.lastLanding?.isMove)

        val pieceIds = stateAfter4th.pieces.map { it.id }
        assertEquals(6, pieceIds.size)
        assertEquals(6, pieceIds.toSet().size)
    }

    @Test
    fun `sanitizeRoomCodeInput uppercases strips disallowed chars and truncates to 4 chars and leaveOnlineRoom disconnects cleanly`() {
        assertEquals("XK9P", sanitizeRoomCodeInput(" xk9p "))
        assertEquals("A2B3", sanitizeRoomCodeInput("0o1il-a2b3c4d5"))
        assertEquals("", sanitizeRoomCodeInput("01OIL oil!@#"))

        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val initialLocalConfig = vmX.uiState.value.matchConfig

        vmX.createOnlineRoom(mode = OnlineGameMode.INFINITO)
        assertTrue(vmX.uiState.value.onlineState.isWaitingForOpponent)
        assertEquals(true, fakeRepo.currentSala()?.jugadores?.x?.conectado)

        // Cancel waiting room (Back in waiting view) -> marks conectado = false and stays in lobby
        vmX.leaveOnlineRoom(exitOnlineMode = false)
        assertFalse(vmX.uiState.value.onlineState.isWaitingForOpponent)
        assertTrue(vmX.uiState.value.onlineState.isOnlineMode)
        assertEquals("", vmX.uiState.value.onlineState.roomCode)
        assertEquals(false, fakeRepo.currentSala()?.jugadores?.x?.conectado)

        // Exit online mode completely -> restores saved local MatchConfig
        vmX.leaveOnlineRoom(exitOnlineMode = true)
        assertFalse(vmX.uiState.value.onlineState.isOnlineMode)
        assertEquals(initialLocalConfig, vmX.uiState.value.matchConfig)
    }

    private fun createTestViewModel(
        sharedRepo: FakeOnlineRoomRepository,
        uid: String,
    ): GameViewModel = GameViewModel(
        onlineRepository = sharedRepo.scopedForUser(uid),
        coroutineDispatcher = Dispatchers.Unconfined,
    )

    private fun collectFeedback(
        viewModel: GameViewModel,
        sink: MutableList<GameFeedbackEvent>,
    ): Job = CoroutineScope(Dispatchers.Unconfined).launch {
        viewModel.feedbackEvents.collect { sink.add(it) }
    }
}

private class FakeOnlineRoomRepository {
    private val roomState = MutableStateFlow<SalaFirebase?>(null)
    private var activeCode: String = "XK9P"

    var submitMoveCalls: Int = 0
        private set
    var lastFromCell: Int? = null
        private set
    var lastToCell: Int? = null
        private set

    fun currentSala(): SalaFirebase? = roomState.value

    fun forceRoomSnapshot(sala: SalaFirebase) {
        roomState.value = sala
    }

    fun setConnected(seat: OnlineSeat, connected: Boolean) {
        val current = roomState.value ?: return
        val updatedJugador = current.jugadores.forSeat(seat).copy(conectado = connected)
        roomState.value = current.copy(jugadores = current.jugadores.withSeat(seat, updatedJugador))
    }

    fun scopedForUser(uid: String): OnlineRoomRepository = object : OnlineRoomRepository {
        override suspend fun ensureSignedIn(): Result<String> = Result.success(uid)

        override suspend fun createRoom(
            mode: OnlineGameMode,
            playerName: String,
        ): Result<OnlineSessionHandle> {
            val sala = SalaFirebase(
                modo = mode.firebaseValue,
                estado = OnlineRoomStatus.ESPERANDO,
                creadaEn = 1_734_040_000_000L,
                jugadores = JugadoresFirebase(
                    x = JugadorFirebase(id = uid, nombre = playerName, conectado = true, quiereRevancha = false),
                    o = JugadorFirebase(),
                ),
                partida = PartidaFirebase.initial(startingTurn = "X"),
            )
            roomState.value = sala
            return Result.success(
                OnlineSessionHandle(
                    roomCode = activeCode,
                    seat = OnlineSeat.X,
                    userId = uid,
                    mode = mode,
                ),
            )
        }

        override suspend fun joinRoom(
            rawCode: String,
            playerName: String,
        ): Result<OnlineSessionHandle> {
            val current = roomState.value ?: return Result.failure(IllegalStateException("No room"))
            val mode = OnlineGameMode.fromFirebase(current.modo)
            val updated = current.copy(
                estado = OnlineRoomStatus.JUGANDO,
                jugadores = current.jugadores.copy(
                    o = JugadorFirebase(id = uid, nombre = playerName, conectado = true, quiereRevancha = false),
                ),
            )
            roomState.value = updated
            return Result.success(
                OnlineSessionHandle(
                    roomCode = activeCode,
                    seat = OnlineSeat.O,
                    userId = uid,
                    mode = mode,
                ),
            )
        }

        override fun observeRoom(roomCode: String, seat: OnlineSeat): Flow<SalaFirebase> =
            roomState.filterNotNull()

        override suspend fun submitMove(
            roomCode: String,
            seat: OnlineSeat,
            toCell: Int,
            fromCell: Int?,
        ): Result<Unit> {
            submitMoveCalls++
            lastFromCell = fromCell
            lastToCell = toCell
            val current = roomState.value ?: return Result.failure(IllegalStateException("No room"))
            val mode = OnlineGameMode.fromFirebase(current.modo)
            val computed = calculateTurnOutcome(
                mode = mode,
                currentPartida = current.partida,
                seat = seat,
                toCell = toCell,
                fromCell = fromCell,
            ) ?: return Result.failure(IllegalArgumentException("Invalid move"))

            roomState.value = current.copy(
                estado = computed.updatedRoomStatus,
                partida = computed.updatedPartida,
            )
            return Result.success(Unit)
        }

        override suspend fun requestRematch(roomCode: String, seat: OnlineSeat): Result<Unit> {
            val current = roomState.value ?: return Result.failure(IllegalStateException("No room"))
            val otherReady = current.jugadores.forSeat(seat.opponent()).quiereRevancha
            roomState.value = if (otherReady) {
                val nextStarter = calculateRematchNextStarter(current.partida)
                current.copy(
                    estado = OnlineRoomStatus.JUGANDO,
                    jugadores = JugadoresFirebase(
                        x = current.jugadores.x.copy(quiereRevancha = false),
                        o = current.jugadores.o.copy(quiereRevancha = false),
                    ),
                    partida = PartidaFirebase.initial(startingTurn = nextStarter),
                )
            } else {
                val myUpdated = current.jugadores.forSeat(seat).copy(quiereRevancha = true)
                current.copy(jugadores = current.jugadores.withSeat(seat, myUpdated))
            }
            return Result.success(Unit)
        }

        override suspend fun leaveRoom(roomCode: String, seat: OnlineSeat) {
            setConnected(seat, false)
        }
    }
}
