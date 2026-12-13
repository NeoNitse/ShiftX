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
import com.sv.shiftxo.domain.model.GameVariant
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.state.GameFeedbackEvent
import com.sv.shiftxo.presentation.state.GameMode
import com.sv.shiftxo.presentation.state.MatchConfig
import com.sv.shiftxo.presentation.state.OnlineUiState
import com.sv.shiftxo.presentation.ui.components.hitTestBoardCell
import com.sv.shiftxo.presentation.ui.sanitizeRoomCodeInput
import kotlinx.coroutines.CompletableDeferred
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

        // Cancel waiting room (Back in waiting view) -> deletes empty waiting room and stays in lobby
        vmX.leaveOnlineRoom(exitOnlineMode = false)
        assertFalse(vmX.uiState.value.onlineState.isWaitingForOpponent)
        assertTrue(vmX.uiState.value.onlineState.isOnlineMode)
        assertEquals("", vmX.uiState.value.onlineState.roomCode)
        assertNull(fakeRepo.currentSala())

        // Exit online mode completely -> restores saved local MatchConfig and goes offline
        vmX.leaveOnlineRoom(exitOnlineMode = true)
        assertFalse(vmX.uiState.value.onlineState.isOnlineMode)
        assertEquals(initialLocalConfig, vmX.uiState.value.matchConfig)
        assertEquals(false, fakeRepo.isConnectionOnline)
    }

    @Test
    fun `backgrounding in ESPERANDO goes offline without deleting room so rival can still join while sharing code`() {
        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val vmO = createTestViewModel(fakeRepo, uid = "uid-o")

        vmX.createOnlineRoom(mode = OnlineGameMode.SHIFT)
        val roomCode = vmX.uiState.value.onlineState.roomCode
        assertTrue(vmX.uiState.value.onlineState.isWaitingForOpponent)
        assertEquals(true, fakeRepo.isConnectionOnline)

        // Creator switches to WhatsApp (ON_STOP) -> goes offline, room MUST NOT be deleted
        vmX.onAppBackgrounded()
        assertEquals(false, fakeRepo.isConnectionOnline)
        assertNotNull(fakeRepo.currentSala())
        assertEquals(OnlineRoomStatus.ESPERANDO, fakeRepo.currentSala()?.estado)

        // Simulate server onDisconnect firing while creator is in WhatsApp
        fakeRepo.setConnected(OnlineSeat.X, false)

        // Rival O joins while creator is briefly away -> succeeds and moves room to JUGANDO
        vmO.joinOnlineRoom(roomCode)
        assertEquals(OnlineRoomStatus.JUGANDO, fakeRepo.currentSala()?.estado)

        // Creator returns from WhatsApp (ON_START) -> goes online and immediately enters JUGANDO
        vmX.onAppForegrounded()
        assertEquals(true, fakeRepo.isConnectionOnline)
        assertEquals(OnlineRoomStatus.JUGANDO, vmX.uiState.value.onlineState.roomStatus)
        assertTrue(vmX.uiState.value.onlineState.isMatchReadyOrActive)
    }

    @Test
    fun `leaving active match to HOME flushes leaveRoom strictly before goOffline and foregrounding on HOME stays offline`() {
        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val vmO = createTestViewModel(fakeRepo, uid = "uid-o")

        vmX.createOnlineRoom(mode = OnlineGameMode.SHIFT)
        vmO.joinOnlineRoom(vmX.uiState.value.onlineState.roomCode)
        fakeRepo.clearEvents()

        // Exit active match to HOME
        vmX.leaveOnlineRoom(exitOnlineMode = true)

        // Active room is NOT deleted, X is marked disconnected, and goOffline happens AFTER leaveRoom
        assertNotNull(fakeRepo.currentSala())
        assertEquals(false, fakeRepo.currentSala()?.jugadores?.x?.conectado)
        assertEquals(
            listOf("leaveRoom:X:delete=false", "connection:false"),
            fakeRepo.eventLog,
        )

        // Returning to foreground while on HOME must NOT reconnect Firebase
        fakeRepo.clearEvents()
        vmX.onAppForegrounded()
        assertTrue(fakeRepo.eventLog.isEmpty())
    }

    @Test
    fun `onCleared cleans up active waiting room on independent scope and goes offline`() {
        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")

        vmX.createOnlineRoom(mode = OnlineGameMode.INFINITO)
        assertNotNull(fakeRepo.currentSala())
        fakeRepo.clearEvents()

        // Trigger protected ViewModel.onCleared() via reflection
        val onClearedMethod = GameViewModel::class.java.getDeclaredMethod("onCleared")
        onClearedMethod.isAccessible = true
        onClearedMethod.invoke(vmX)

        assertNull(fakeRepo.currentSala())
        assertEquals(
            listOf("leaveRoom:X:delete=true", "connection:false"),
            fakeRepo.eventLog,
        )
    }

    @Test
    fun `hitTestBoardCell keeps full cell area symmetric across gaps and discards gap center cleanly`() {
        val padding = 10f
        val cell = 100f
        val gap = 9f
        // Columns: col0=[10..110], gap01=(110..119), col1=[119..219], gap12=(219..228), col2=[228..328]

        // Centers of all 9 cells
        for (row in 0..2) {
            for (col in 0..2) {
                val cx = padding + col * (cell + gap) + cell / 2f
                val cy = padding + row * (cell + gap) + cell / 2f
                assertEquals(row * 3 + col, hitTestBoardCell(cx, cy, padding, cell, gap))
            }
        }

        // Exact visible cell edges remain 100% hittable
        assertEquals(0, hitTestBoardCell(10f, 10f, padding, cell, gap))
        assertEquals(0, hitTestBoardCell(110f, 110f, padding, cell, gap))
        assertEquals(1, hitTestBoardCell(119f, 50f, padding, cell, gap))
        assertEquals(2, hitTestBoardCell(328f, 50f, padding, cell, gap))

        // Symmetric cushion: 2px outside left edge of col 1 (x = 117) hits col 1, NOT col 0
        assertEquals(1, hitTestBoardCell(117f, 50f, padding, cell, gap))
        // 2px outside right edge of col 0 (x = 112) hits col 0
        assertEquals(0, hitTestBoardCell(112f, 50f, padding, cell, gap))
        // Exact center of gap 0-1 (x = 114.5) is discarded cleanly as null
        assertNull(hitTestBoardCell(114.5f, 50f, padding, cell, gap))
        // Exact center of vertical gap 1-2 (y = 223.5) is discarded cleanly as null
        assertNull(hitTestBoardCell(50f, 223.5f, padding, cell, gap))

        // Outside board bounds
        assertNull(hitTestBoardCell(5f, 50f, padding, cell, gap))
        assertNull(hitTestBoardCell(335f, 50f, padding, cell, gap))
    }

    @Test
    fun `drag pickup syncs selectedCellIndex in both local and online SHIFT so subsequent tap moves the right piece`() {
        // 1. Online SHIFT
        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val vmO = createTestViewModel(fakeRepo, uid = "uid-o")
        val eventsX = mutableListOf<GameFeedbackEvent>()
        val jobOnline = collectFeedback(vmX, eventsX)

        try {
            vmX.createOnlineRoom(mode = OnlineGameMode.SHIFT)
            vmO.joinOnlineRoom(vmX.uiState.value.onlineState.roomCode)

            // X: 0, 4, 5 | O: 1, 2, 3 -> MOVEMENT, X's turn
            vmX.onCellTap(0)
            vmO.onCellTap(1)
            vmX.onCellTap(4)
            vmO.onCellTap(2)
            vmX.onCellTap(5)
            vmO.onCellTap(3)
            assertEquals(6, fakeRepo.submitMoveCalls)
            eventsX.clear()

            // Select piece 0 first, then micro-wobble (onDragPickup) on piece 5 -> MUST switch selection to 5
            vmX.onCellTap(0)
            assertEquals(0, vmX.uiState.value.gameState.selectedCellIndex)
            vmX.onDragPickup(5)
            assertEquals(5, vmX.uiState.value.gameState.selectedCellIndex)
            assertEquals(6, fakeRepo.submitMoveCalls) // 0 Firebase writes!

            // Tapping empty cell 8 now moves piece 5 (NOT stale piece 0!)
            vmX.onCellTap(8)
            assertEquals(7, fakeRepo.submitMoveCalls)
            assertEquals(5, fakeRepo.lastFromCell)
            assertEquals(8, fakeRepo.lastToCell)
            assertEquals(Player.X, vmX.uiState.value.gameState.board[0])
            assertNull(vmX.uiState.value.gameState.board[5])
            assertEquals(Player.X, vmX.uiState.value.gameState.board[8])
        } finally {
            jobOnline.cancel()
        }

        // 2. Local SHIFT
        val localVm = createTestViewModel(FakeOnlineRoomRepository(), uid = "local")
        val localEvents = mutableListOf<GameFeedbackEvent>()
        val jobLocal = collectFeedback(localVm, localEvents)
        try {
            localVm.startNewMatch(
                MatchConfig(
                    mode = GameMode.LOCAL_TWO_PLAYERS,
                    variant = GameVariant.SHIFT,
                ),
            )
            listOf(0, 1, 4, 2, 5, 3).forEach { localVm.onCellTap(it) }
            assertEquals(GamePhase.MOVEMENT, localVm.uiState.value.gameState.phase)
            localEvents.clear()

            // Select 0, then onDragPickup(5) switches local selection to 5
            localVm.onCellTap(0)
            localVm.onDragPickup(5)
            assertEquals(5, localVm.uiState.value.gameState.selectedCellIndex)

            // Micro-wobble deselect on already-selected 5 clears selection quietly without extra sound
            val soundCountBeforeDeselect = localEvents.size
            localVm.onDeselectCell(5)
            assertNull(localVm.uiState.value.gameState.selectedCellIndex)
            assertEquals(soundCountBeforeDeselect, localEvents.size)

            // Micro-wobble pickup from null selects 5, then tap 8 moves 5 -> 8
            localVm.onDragPickup(5)
            assertEquals(5, localVm.uiState.value.gameState.selectedCellIndex)
            localVm.onCellTap(8)
            assertNull(localVm.uiState.value.gameState.board[5])
            assertEquals(Player.X, localVm.uiState.value.gameState.board[8])
        } finally {
            jobLocal.cancel()
        }
    }

    @Test
    fun `online lobby defaults to SHIFT and tapping an occupied cell in INFINITO emits InvalidAction`() {
        assertEquals(OnlineGameMode.SHIFT, OnlineUiState().selectedLobbyMode)

        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val vmO = createTestViewModel(fakeRepo, uid = "uid-o")
        val eventsX = mutableListOf<GameFeedbackEvent>()
        val collectJob = collectFeedback(vmX, eventsX)

        try {
            vmX.createOnlineRoom(mode = OnlineGameMode.INFINITO)
            vmO.joinOnlineRoom(vmX.uiState.value.onlineState.roomCode)

            vmX.onCellTap(0)
            vmO.onCellTap(1)
            eventsX.clear()

            // X taps already-occupied own cell 0 in INFINITO -> InvalidAction feedback, 0 new moves sent
            val callsBefore = fakeRepo.submitMoveCalls
            vmX.onCellTap(0)
            assertEquals(callsBefore, fakeRepo.submitMoveCalls)
            assertEquals(listOf<GameFeedbackEvent>(GameFeedbackEvent.InvalidAction), eventsX)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun `optimistic winning drag move fires once without duplicates on confirmation and preserves rival SHIFT glide and rematch reset`() {
        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val vmO = createTestViewModel(fakeRepo, uid = "uid-o")
        val eventsX = mutableListOf<GameFeedbackEvent>()
        val eventsO = mutableListOf<GameFeedbackEvent>()
        val jobX = collectFeedback(vmX, eventsX)
        val jobO = collectFeedback(vmO, eventsO)

        try {
            vmX.createOnlineRoom(mode = OnlineGameMode.SHIFT)
            vmO.joinOnlineRoom(vmX.uiState.value.onlineState.roomCode)

            // 6 placements without winner -> X: 0, 4, 5 | O: 1, 2, 3 -> MOVEMENT, X's turn
            vmX.onCellTap(0)
            vmO.onCellTap(1)
            vmX.onCellTap(4)
            vmO.onCellTap(2)
            vmX.onCellTap(5)
            vmO.onCellTap(3)

            val xPiece5IdOnX = vmX.uiState.value.pieces.first { it.cellIndex == 5 }.id
            val xPiece5IdOnO = vmO.uiState.value.pieces.first { it.cellIndex == 5 }.id
            eventsX.clear()
            eventsO.clear()

            // Defer server commit so we can inspect optimistic state at t = 0 ms
            val gate = fakeRepo.armDeferredSubmit()
            vmX.onDragMove(fromIndex = 5, toIndex = 8)

            // 1. Optimistic state at t = 0 ms (before server responds): immediate drag settle + victory!
            val optimisticStateX = vmX.uiState.value
            assertTrue(optimisticStateX.onlineState.isSubmittingMove)
            assertNull(optimisticStateX.gameState.board[5])
            assertEquals(Player.X, optimisticStateX.gameState.board[8])
            assertEquals(Player.X, optimisticStateX.gameState.winner)
            assertEquals(1, optimisticStateX.scoreX)
            assertEquals(xPiece5IdOnX, optimisticStateX.pieces.first { it.cellIndex == 8 }.id)
            assertEquals(5, optimisticStateX.lastMove?.fromIndex)
            assertEquals(8, optimisticStateX.lastMove?.toIndex)
            assertEquals(true, optimisticStateX.lastLanding?.isDragDrop)
            assertEquals(listOf(GameFeedbackEvent.PieceMoved(7), GameFeedbackEvent.RoundWon(Player.X)), eventsX)
            val optimisticLandingSeq = optimisticStateX.lastLanding?.sequence

            // Simulate rival presence flicker at pre-commit secuencia = 6 while move 7 is in-flight
            fakeRepo.setConnected(OnlineSeat.O, false)
            assertEquals(Player.X, vmX.uiState.value.gameState.winner)
            assertEquals(7, vmX.uiState.value.onlineState.lastSequence)
            fakeRepo.setConnected(OnlineSeat.O, true)

            // 2. Server confirms move 7 -> ZERO duplicate effects, score stays 1, landing sequence unchanged!
            gate.complete(true)
            assertFalse(vmX.uiState.value.onlineState.isSubmittingMove)
            assertEquals(1, vmX.uiState.value.scoreX)
            assertEquals(optimisticLandingSeq, vmX.uiState.value.lastLanding?.sequence)
            assertEquals(listOf(GameFeedbackEvent.PieceMoved(7), GameFeedbackEvent.RoundWon(Player.X)), eventsX)

            // 3. Rival (O) received move 7 with casillaOrigen = 5 -> preserves UiPiece.id, ghost trail & replay!
            assertEquals(5, fakeRepo.currentSala()?.partida?.ultimoMovimiento?.casillaOrigen)
            assertEquals(8, fakeRepo.currentSala()?.partida?.ultimoMovimiento?.casilla)
            assertEquals(xPiece5IdOnO, vmO.uiState.value.pieces.first { it.cellIndex == 8 }.id)
            assertEquals(5, vmO.uiState.value.lastMove?.fromIndex)
            assertEquals(8, vmO.uiState.value.lastMove?.toIndex)
            assertEquals(true, vmO.uiState.value.lastMove?.isWinningMove)
            assertEquals(true, vmO.uiState.value.lastLanding?.isMove)
            assertEquals(listOf(GameFeedbackEvent.PieceMoved(7), GameFeedbackEvent.RoundLost), eventsO)

            // 4. Rematch resets casillaOrigen = -1, casilla = -1, secuencia = 0 and clears residual trails
            vmX.requestOnlineRematch()
            vmO.requestOnlineRematch()
            val resetLastMove = fakeRepo.currentSala()?.partida?.ultimoMovimiento
            assertEquals(-1, resetLastMove?.casilla)
            assertEquals(-1, resetLastMove?.casillaOrigen)
            assertEquals(0, resetLastMove?.secuencia)
            assertNull(vmX.uiState.value.lastMove)
            assertNull(vmX.uiState.value.lastLanding)
            assertNull(vmO.uiState.value.lastMove)
            assertNull(vmO.uiState.value.lastLanding)
            assertTrue(vmX.uiState.value.pieces.isEmpty())
            assertTrue(vmO.uiState.value.pieces.isEmpty())
        } finally {
            jobX.cancel()
            jobO.cancel()
        }
    }

    @Test
    fun `rejected optimistic online move cleanly rolls back board pieces score and submitting flag`() {
        val fakeRepo = FakeOnlineRoomRepository()
        val vmX = createTestViewModel(fakeRepo, uid = "uid-x")
        val vmO = createTestViewModel(fakeRepo, uid = "uid-o")
        val eventsX = mutableListOf<GameFeedbackEvent>()
        val jobX = collectFeedback(vmX, eventsX)

        try {
            vmX.createOnlineRoom(mode = OnlineGameMode.SHIFT)
            vmO.joinOnlineRoom(vmX.uiState.value.onlineState.roomCode)

            // X: 0, 4, 5 | O: 1, 2, 3 -> MOVEMENT, X's turn
            vmX.onCellTap(0)
            vmO.onCellTap(1)
            vmX.onCellTap(4)
            vmO.onCellTap(2)
            vmX.onCellTap(5)
            vmO.onCellTap(3)

            val boardBefore = vmX.uiState.value.gameState.board
            val piecesBefore = vmX.uiState.value.pieces
            val lastMoveBefore = vmX.uiState.value.lastMove
            val lastLandingBefore = vmX.uiState.value.lastLanding
            eventsX.clear()

            // Defer and reject optimistic winning move 5 -> 8
            val gate = fakeRepo.armDeferredSubmit()
            vmX.onDragMove(fromIndex = 5, toIndex = 8)
            assertEquals(Player.X, vmX.uiState.value.gameState.winner)
            assertEquals(1, vmX.uiState.value.scoreX)
            assertTrue(vmX.uiState.value.onlineState.isSubmittingMove)

            // Reject transaction -> clean rollback
            gate.complete(false)

            val rolledBack = vmX.uiState.value
            assertFalse(rolledBack.onlineState.isSubmittingMove)
            assertEquals(boardBefore, rolledBack.gameState.board)
            assertEquals(piecesBefore, rolledBack.pieces)
            assertEquals(lastMoveBefore, rolledBack.lastMove)
            assertEquals(lastLandingBefore, rolledBack.lastLanding)
            assertNull(rolledBack.gameState.winner)
            assertEquals(0, rolledBack.scoreX)
            assertEquals(6, rolledBack.onlineState.lastSequence)
            assertNotNull(rolledBack.onlineState.errorMessage)
            assertTrue(eventsX.last() == GameFeedbackEvent.InvalidAction)
        } finally {
            jobX.cancel()
        }
    }

    private fun createTestViewModel(
        sharedRepo: FakeOnlineRoomRepository,
        uid: String,
    ): GameViewModel = GameViewModel(
        onlineRepository = sharedRepo.scopedForUser(uid),
        coroutineDispatcher = Dispatchers.Unconfined,
        cleanupDispatcher = Dispatchers.Unconfined,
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
    var isConnectionOnline: Boolean = true
        private set
    val eventLog: MutableList<String> = mutableListOf()
    private var nextSubmitGate: CompletableDeferred<Boolean>? = null

    fun clearEvents() {
        eventLog.clear()
    }

    fun armDeferredSubmit(): CompletableDeferred<Boolean> {
        val gate = CompletableDeferred<Boolean>()
        nextSubmitGate = gate
        return gate
    }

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
            val gate = nextSubmitGate
            nextSubmitGate = null
            if (gate != null) {
                val allowed = gate.await()
                if (!allowed) {
                    return Result.failure(IllegalStateException("Simulated Firebase transaction rejection"))
                }
            }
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

        override suspend fun leaveRoom(
            roomCode: String,
            seat: OnlineSeat,
            deleteIfWaiting: Boolean,
        ) {
            eventLog.add("leaveRoom:${seat.playerSymbol}:delete=$deleteIfWaiting")
            val current = roomState.value ?: return
            if (deleteIfWaiting &&
                seat == OnlineSeat.X &&
                current.estado == OnlineRoomStatus.ESPERANDO &&
                current.jugadores.o.id.isEmpty()
            ) {
                roomState.value = null
            } else {
                setConnected(seat, false)
            }
        }

        override fun setConnectionOnline(online: Boolean) {
            isConnectionOnline = online
            eventLog.add("connection:$online")
        }
    }
}
