package com.sv.shiftxo

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.sv.shiftxo.presentation.ui.GameScreen
import com.sv.shiftxo.presentation.ui.HomeScreen
import com.sv.shiftxo.presentation.ui.OnlineLobbyScreen
import com.sv.shiftxo.presentation.ui.theme.ShiftXOTheme
import com.sv.shiftxo.presentation.viewmodel.GameViewModel
import com.sv.shiftxo.presentation.viewmodel.GameViewModelFactory

private enum class ShiftXODestination {
    HOME,
    ONLINE_LOBBY,
    GAME,
}

class MainActivity : ComponentActivity() {

    private val gameViewModel: GameViewModel by viewModels {
        GameViewModelFactory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            ShiftXOTheme {
                ShiftXOApp(viewModel = gameViewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        gameViewModel.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            gameViewModel.onAppBackgrounded()
        }
    }
}

@Composable
private fun ShiftXOApp(viewModel: GameViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var destination by rememberSaveable { mutableStateOf(ShiftXODestination.HOME) }

    LaunchedEffect(
        destination,
        uiState.onlineState.isOnlineMode,
        uiState.onlineState.isMatchReadyOrActive,
    ) {
        if (destination == ShiftXODestination.ONLINE_LOBBY && uiState.onlineState.isMatchReadyOrActive) {
            destination = ShiftXODestination.GAME
        } else if (
            destination == ShiftXODestination.GAME &&
            uiState.onlineState.isOnlineMode &&
            !uiState.onlineState.isMatchReadyOrActive
        ) {
            destination = ShiftXODestination.ONLINE_LOBBY
        }
    }

    AnimatedContent(
        targetState = destination,
        transitionSpec = {
            (fadeIn(tween(260)) + scaleIn(initialScale = 0.97f, animationSpec = tween(260))) togetherWith
                (fadeOut(tween(180)) + scaleOut(targetScale = 0.99f, animationSpec = tween(180)))
        },
        label = "appNavigationTransition",
    ) { currentDestination ->
        when (currentDestination) {
            ShiftXODestination.HOME -> {
                HomeScreen(
                    initialConfig = uiState.matchConfig,
                    playerStats = uiState.playerStats,
                    todayDateKey = uiState.todayDateKey,
                    todayPuzzleNumber = uiState.todayPuzzleNumber,
                    reduceAnimations = uiState.reduceAnimations,
                    onDailyChallengeClick = {
                        viewModel.startDailyChallenge()
                        destination = ShiftXODestination.GAME
                    },
                    onOnlineClick = {
                        viewModel.enterOnlineLobby()
                        destination = ShiftXODestination.ONLINE_LOBBY
                    },
                    onResetStats = viewModel::onResetStats,
                    onPlayClick = { config ->
                        viewModel.startNewMatch(config)
                        destination = ShiftXODestination.GAME
                    },
                )
            }

            ShiftXODestination.ONLINE_LOBBY -> {
                OnlineLobbyScreen(
                    onlineState = uiState.onlineState,
                    reduceAnimations = uiState.reduceAnimations,
                    onSelectMode = viewModel::onSelectOnlineLobbyMode,
                    onCreateRoom = viewModel::createOnlineRoom,
                    onJoinRoom = viewModel::joinOnlineRoom,
                    onCancelWaitingRoom = {
                        viewModel.leaveOnlineRoom(exitOnlineMode = false)
                    },
                    onClearError = viewModel::onClearOnlineError,
                    onNavigateBack = {
                        viewModel.leaveOnlineRoom(exitOnlineMode = true)
                        destination = ShiftXODestination.HOME
                    },
                )
            }

            ShiftXODestination.GAME -> {
                GameScreen(
                    viewModel = viewModel,
                    onNavigateHome = {
                        viewModel.onExitToHome()
                        destination = ShiftXODestination.HOME
                    },
                )
            }
        }
    }
}
