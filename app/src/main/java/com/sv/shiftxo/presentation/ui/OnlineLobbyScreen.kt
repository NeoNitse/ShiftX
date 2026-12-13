package com.sv.shiftxo.presentation.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sv.shiftxo.R
import com.sv.shiftxo.data.remote.OnlineGameMode
import com.sv.shiftxo.data.remote.OnlineRoomConstants
import com.sv.shiftxo.data.remote.OnlineRoomStatus
import com.sv.shiftxo.data.remote.OnlineSeat
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.state.OnlineUiState
import com.sv.shiftxo.presentation.ui.components.PieceView
import com.sv.shiftxo.presentation.ui.components.ShiftActionButton
import com.sv.shiftxo.presentation.ui.components.ShiftPlayIcon
import com.sv.shiftxo.presentation.ui.shaders.AmbientMeshBackground
import com.sv.shiftxo.presentation.ui.theme.CardTopRim
import com.sv.shiftxo.presentation.ui.theme.CellWellBottom
import com.sv.shiftxo.presentation.ui.theme.CellWellTop
import com.sv.shiftxo.presentation.ui.theme.PlayerOColor
import com.sv.shiftxo.presentation.ui.theme.PlayerOContainer
import com.sv.shiftxo.presentation.ui.theme.PlayerXColor
import com.sv.shiftxo.presentation.ui.theme.PlayerXContainer
import com.sv.shiftxo.presentation.ui.theme.ShiftXOTheme
import com.sv.shiftxo.presentation.ui.theme.SubtleOutline
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedBottom
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedTop
import com.sv.shiftxo.presentation.ui.theme.TextHudBright
import com.sv.shiftxo.presentation.ui.theme.TextMuted
import com.sv.shiftxo.presentation.ui.theme.TextPrimary
import com.sv.shiftxo.presentation.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale

private val LobbyErrorAccent = Color(0xFFFF6B78)
private val LobbyErrorContainer = Color(0xFF3A161D)

@StringRes
fun OnlineGameMode.titleRes(): Int = when (this) {
    OnlineGameMode.INFINITO -> R.string.online_mode_infinito_title
    OnlineGameMode.SHIFT -> R.string.online_mode_shift_title
    OnlineGameMode.CLASICO -> R.string.online_mode_clasico_title
}

@StringRes
fun OnlineGameMode.subtitleRes(): Int = when (this) {
    OnlineGameMode.INFINITO -> R.string.online_mode_infinito_subtitle
    OnlineGameMode.SHIFT -> R.string.online_mode_shift_subtitle
    OnlineGameMode.CLASICO -> R.string.online_mode_clasico_subtitle
}

@StringRes
fun OnlineGameMode.hudBadgeRes(): Int = when (this) {
    OnlineGameMode.INFINITO -> R.string.game_hud_infinite_badge
    OnlineGameMode.SHIFT -> R.string.game_hud_shift_badge
    OnlineGameMode.CLASICO -> R.string.game_hud_classic_badge
}

fun sanitizeRoomCodeInput(rawInput: String): String =
    rawInput
        .uppercase(Locale.ROOT)
        .filter { it in OnlineRoomConstants.ROOM_CODE_ALPHABET }
        .take(OnlineRoomConstants.ROOM_CODE_LENGTH)

@Composable
fun OnlineLobbyScreen(
    onlineState: OnlineUiState,
    reduceAnimations: Boolean,
    onSelectMode: (OnlineGameMode) -> Unit,
    onCreateRoom: (OnlineGameMode) -> Unit,
    onJoinRoom: (String) -> Unit,
    onCancelWaitingRoom: () -> Unit,
    onClearError: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPreview = LocalInspectionMode.current
    val isWaiting = onlineState.isWaitingForOpponent

    val handleBack = {
        if (isWaiting) {
            onCancelWaitingRoom()
        } else {
            onNavigateBack()
        }
    }

    if (!isPreview) {
        BackHandler(onBack = handleBack)
    }

    val activeAccent = if (isWaiting) PlayerXColor else PlayerOColor

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMeshBackground(
            accentColor = activeAccent,
            reduceAnimations = reduceAnimations,
            modifier = Modifier.fillMaxSize(),
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LobbyTopBar(
                    onBackClick = handleBack,
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(12.dp))

                AnimatedVisibility(
                    visible = !onlineState.errorMessage.isNullOrBlank(),
                    enter = fadeIn(tween(200)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(150)) + shrinkVertically(tween(150)),
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth(),
                ) {
                    LobbyErrorBanner(
                        message = onlineState.errorMessage.orEmpty(),
                        onDismiss = onClearError,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 440.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = isWaiting,
                        transitionSpec = {
                            (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240))) togetherWith
                                (fadeOut(tween(170)) + scaleOut(targetScale = 0.97f, animationSpec = tween(170)))
                        },
                        label = "onlineLobbyContentTransition",
                    ) { waitingForRival ->
                        if (waitingForRival) {
                            WaitingRoomCard(
                                roomCode = onlineState.roomCode,
                                mode = onlineState.onlineMode,
                                reduceAnimations = reduceAnimations,
                                onCancelRoom = onCancelWaitingRoom,
                            )
                        } else {
                            CreateAndJoinColumn(
                                selectedMode = onlineState.selectedLobbyMode,
                                isLoading = onlineState.isLoading,
                                onSelectMode = onSelectMode,
                                onCreateRoom = { onCreateRoom(onlineState.selectedLobbyMode) },
                                onJoinRoom = onJoinRoom,
                                onClearError = onClearError,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyTopBar(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttonShape = RoundedCornerShape(13.dp)
    val titleStyle = MaterialTheme.typography.headlineSmall.copy(
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(buttonShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SurfaceElevatedTop.copy(alpha = 0.72f),
                            SurfaceElevatedBottom.copy(alpha = 0.82f),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(CardTopRim, SubtleOutline.copy(alpha = 0.85f)),
                    ),
                    shape = buttonShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val backDesc = stringResource(R.string.action_back_to_home)
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = backDesc },
            ) {
                LobbyBackArrowIcon(
                    tint = TextPrimary.copy(alpha = 0.90f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Shift",
                    style = titleStyle,
                    color = TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = "X",
                    style = titleStyle,
                    color = PlayerXColor,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = "O",
                    style = titleStyle,
                    color = PlayerOColor,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = " · ${stringResource(R.string.online_lobby_title)}",
                    style = titleStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    color = TextHudBright,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Text(
                text = stringResource(R.string.online_lobby_subtitle),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun LobbyErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LobbyErrorContainer.copy(alpha = 0.90f))
            .border(1.dp, LobbyErrorAccent.copy(alpha = 0.78f), shape)
            .clickable(role = Role.Button, onClick = onDismiss)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(LobbyErrorAccent),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CreateAndJoinColumn(
    selectedMode: OnlineGameMode,
    isLoading: Boolean,
    onSelectMode: (OnlineGameMode) -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onClearError: () -> Unit,
) {
    var joinCodeInput by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val cardShape = RoundedCornerShape(24.dp)

    val orderedModes = remember {
        listOf(OnlineGameMode.INFINITO, OnlineGameMode.SHIFT, OnlineGameMode.CLASICO)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 1. Create Room Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SurfaceElevatedTop.copy(alpha = 0.84f),
                            SurfaceElevatedBottom.copy(alpha = 0.92f),
                        ),
                    ),
                )
                .border(
                    width = 1.15.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(PlayerXColor.copy(alpha = 0.62f), SubtleOutline.copy(alpha = 0.85f)),
                    ),
                    shape = cardShape,
                )
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PlayerXContainer.copy(alpha = 0.92f))
                        .border(1.dp, PlayerXColor.copy(alpha = 0.72f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    PieceView(
                        player = Player.X,
                        modifier = Modifier.size(17.dp),
                        isHighlighted = true,
                        strokeWidthFraction = 0.23f,
                        showDepth = false,
                    )
                }
                Text(
                    text = stringResource(R.string.online_create_section_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    text = stringResource(R.string.online_mode_selector_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 2.dp),
                )
                OnlineModeSelectorRow(
                    modes = orderedModes,
                    selectedMode = selectedMode,
                    enabled = !isLoading,
                    onSelect = onSelectMode,
                )
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                ShiftActionButton(
                    text = stringResource(
                        if (isLoading) R.string.online_action_creating else R.string.online_action_create_room,
                    ),
                    accentColor = PlayerXColor,
                    compact = true,
                    enabled = !isLoading,
                    onClick = {
                        focusManager.clearFocus()
                        onCreateRoom()
                    },
                    icon = { tint ->
                        ShiftPlayIcon(
                            tint = tint,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }

        // 2. Join With Code Card
        val canSubmitJoin = joinCodeInput.length == OnlineRoomConstants.ROOM_CODE_LENGTH && !isLoading
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SurfaceElevatedTop.copy(alpha = 0.84f),
                            SurfaceElevatedBottom.copy(alpha = 0.92f),
                        ),
                    ),
                )
                .border(
                    width = 1.15.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(PlayerOColor.copy(alpha = 0.62f), SubtleOutline.copy(alpha = 0.85f)),
                    ),
                    shape = cardShape,
                )
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PlayerOContainer.copy(alpha = 0.92f))
                        .border(1.dp, PlayerOColor.copy(alpha = 0.72f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    PieceView(
                        player = Player.O,
                        modifier = Modifier.size(17.dp),
                        isHighlighted = true,
                        strokeWidthFraction = 0.24f,
                        showDepth = false,
                    )
                }
                Text(
                    text = stringResource(R.string.online_join_section_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            RoomCodeInputField(
                value = joinCodeInput,
                enabled = !isLoading,
                onValueChange = { rawValue ->
                    val sanitized = sanitizeRoomCodeInput(rawValue)
                    if (sanitized != joinCodeInput) {
                        joinCodeInput = sanitized
                        onClearError()
                    }
                },
                onSubmit = {
                    if (canSubmitJoin) {
                        focusManager.clearFocus()
                        onJoinRoom(joinCodeInput)
                    }
                },
            )

            Text(
                text = stringResource(R.string.online_join_helper),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                ShiftActionButton(
                    text = stringResource(
                        if (isLoading) R.string.online_action_joining else R.string.online_action_join_room,
                    ),
                    accentColor = PlayerOColor,
                    compact = true,
                    enabled = canSubmitJoin,
                    onClick = {
                        focusManager.clearFocus()
                        onJoinRoom(joinCodeInput)
                    },
                    icon = { tint ->
                        ShiftPlayIcon(
                            tint = tint,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun OnlineModeSelectorRow(
    modes: List<OnlineGameMode>,
    selectedMode: OnlineGameMode,
    enabled: Boolean,
    onSelect: (OnlineGameMode) -> Unit,
) {
    val outerShape = RoundedCornerShape(16.dp)
    val itemShape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(CellWellTop.copy(alpha = 0.86f))
            .border(1.dp, SubtleOutline.copy(alpha = 0.85f), outerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        modes.forEach { mode ->
            val isSelected = mode == selectedMode
            val bg by animateColorAsState(
                targetValue = if (isSelected) PlayerXContainer.copy(alpha = 0.92f) else Color.Transparent,
                animationSpec = tween(200),
                label = "onlineModeBg_${mode.name}",
            )
            val border by animateColorAsState(
                targetValue = if (isSelected) PlayerXColor.copy(alpha = 0.76f) else Color.Transparent,
                animationSpec = tween(200),
                label = "onlineModeBorder_${mode.name}",
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(itemShape)
                    .background(bg)
                    .border(1.dp, border, itemShape)
                    .clickable(enabled = enabled, role = Role.RadioButton) { onSelect(mode) }
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(mode.titleRes()),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = if (isSelected) Color.White else TextPrimary.copy(alpha = 0.85f),
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = stringResource(mode.subtitleRes()),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                    ),
                    color = if (isSelected) PlayerXColor.copy(alpha = 0.96f) else TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun RoomCodeInputField(
    value: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val fieldShape = RoundedCornerShape(16.dp)
    val isComplete = value.length == OnlineRoomConstants.ROOM_CODE_LENGTH
    val borderColor by animateColorAsState(
        targetValue = if (isComplete) {
            PlayerOColor.copy(alpha = 0.88f)
        } else if (value.isNotEmpty()) {
            PlayerOColor.copy(alpha = 0.50f)
        } else {
            SubtleOutline.copy(alpha = 0.90f)
        },
        animationSpec = tween(180),
        label = "codeInputBorder",
    )

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        cursorBrush = SolidColor(PlayerOColor),
        textStyle = MaterialTheme.typography.headlineSmall.copy(
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 8.sp,
            color = Color.White,
            textAlign = TextAlign.Center,
            fontFeatureSettings = "tnum",
        ),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Go,
        ),
        keyboardActions = KeyboardActions(
            onGo = { onSubmit() },
            onDone = { onSubmit() },
        ),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(fieldShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(CellWellTop, CellWellBottom),
                        ),
                    )
                    .border(
                        width = if (isComplete) 1.5.dp else 1.1.dp,
                        color = borderColor,
                        shape = fieldShape,
                    )
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = stringResource(R.string.online_join_placeholder),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 8.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = TextMuted.copy(alpha = 0.45f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
private fun WaitingRoomCard(
    roomCode: String,
    mode: OnlineGameMode,
    reduceAnimations: Boolean,
    onCancelRoom: () -> Unit,
) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    var copiedRecently by remember(roomCode) { mutableStateOf(false) }

    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            delay(1_800L)
            copiedRecently = false
        }
    }

    val pulseAlpha = if (!reduceAnimations && !isPreview) {
        val transition = rememberInfiniteTransition(label = "waitingDotPulse")
        val animated by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 780, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "waitingDotAlpha",
        )
        animated
    } else {
        0.9f
    }

    val cardShape = RoundedCornerShape(28.dp)
    val codeBoxShape = RoundedCornerShape(20.dp)
    val copyAccent = if (copiedRecently) PlayerOColor else PlayerXColor

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SurfaceElevatedTop.copy(alpha = 0.90f),
                        SurfaceElevatedBottom.copy(alpha = 0.96f),
                    ),
                ),
            )
            .border(
                width = 1.4.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(PlayerXColor.copy(alpha = 0.82f), SubtleOutline),
                ),
                shape = cardShape,
            )
            .padding(horizontal = 22.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Pulsing status pill ("Waiting for opponent…")
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(PlayerXContainer.copy(alpha = 0.85f))
                .border(1.dp, PlayerXColor.copy(alpha = 0.72f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .graphicsLayer { alpha = pulseAlpha }
                    .clip(CircleShape)
                    .background(PlayerXColor),
            )
            Text(
                text = stringResource(R.string.online_waiting_badge),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = PlayerXColor,
                maxLines = 1,
                softWrap = false,
            )
        }

        // Role & Mode pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PieceView(
                player = Player.X,
                modifier = Modifier.size(18.dp),
                isHighlighted = true,
                strokeWidthFraction = 0.24f,
                showDepth = false,
            )
            Text(
                text = stringResource(
                    R.string.online_waiting_you_are_x,
                    stringResource(mode.titleRes()),
                ),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = TextHudBright,
                maxLines = 1,
                softWrap = false,
            )
        }

        // Large prominent 4-char Room Code box
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(codeBoxShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(CellWellTop, CellWellBottom),
                    ),
                )
                .border(
                    width = 1.3.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(PlayerXColor.copy(alpha = 0.68f), SubtleOutline),
                    ),
                    shape = codeBoxShape,
                )
                .padding(vertical = 18.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.online_waiting_code_label),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                ),
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = roomCode,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 10.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }

        Text(
            text = stringResource(R.string.online_waiting_share_hint),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )

        // Copy code button with instant visual confirmation
        ShiftActionButton(
            text = stringResource(
                if (copiedRecently) R.string.online_action_code_copied else R.string.online_action_copy_code,
            ),
            accentColor = copyAccent,
            compact = false,
            onClick = {
                if (!isPreview) {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("ShiftXO", roomCode))
                }
                copiedRecently = true
            },
            icon = { tint ->
                if (copiedRecently) {
                    CheckConfirmIcon(tint = tint, modifier = Modifier.size(18.dp))
                } else {
                    CopyCodeIcon(tint = tint, modifier = Modifier.size(18.dp))
                }
            },
        )

        OutlinedButton(
            onClick = onCancelRoom,
            modifier = Modifier
                .widthIn(min = 176.dp, max = 220.dp)
                .height(42.dp),
            shape = CircleShape,
            border = BorderStroke(
                width = 1.dp,
                color = SubtleOutline.copy(alpha = 0.95f),
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = CellWellTop.copy(alpha = 0.72f),
                contentColor = TextHudBright,
            ),
        ) {
            Text(
                text = stringResource(R.string.online_action_cancel_room),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun LobbyBackArrowIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.85.dp.toPx()
        val w = size.width
        val h = size.height

        drawLine(
            color = tint,
            start = Offset(w * 0.22f, h * 0.50f),
            end = Offset(w * 0.82f, h * 0.50f),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )

        val chevron = Path().apply {
            moveTo(w * 0.46f, h * 0.24f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.76f)
        }
        drawPath(
            path = chevron,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun CopyCodeIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.75.dp.toPx()
        val w = size.width
        val h = size.height
        val r = CornerRadius(3.dp.toPx(), 3.dp.toPx())

        // Back sheet
        drawRoundRect(
            color = tint.copy(alpha = 0.72f),
            topLeft = Offset(w * 0.14f, h * 0.12f),
            size = Size(w * 0.54f, h * 0.60f),
            cornerRadius = r,
            style = Stroke(width = strokePx),
        )
        // Front sheet
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.32f, h * 0.28f),
            size = Size(w * 0.54f, h * 0.60f),
            cornerRadius = r,
            style = Stroke(width = strokePx),
        )
    }
}

@Composable
private fun CheckConfirmIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 2.1.dp.toPx()
        val w = size.width
        val h = size.height
        val check = Path().apply {
            moveTo(w * 0.18f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.78f)
            lineTo(w * 0.84f, h * 0.26f)
        }
        drawPath(
            path = check,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Preview(
    name = "1. Online Lobby — Crear y Unirse",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun OnlineLobbyCreateJoinPreview() {
    ShiftXOTheme {
        OnlineLobbyScreen(
            onlineState = OnlineUiState(isOnlineMode = true),
            reduceAnimations = false,
            onSelectMode = {},
            onCreateRoom = {},
            onJoinRoom = {},
            onCancelWaitingRoom = {},
            onClearError = {},
            onNavigateBack = {},
        )
    }
}

@Preview(
    name = "2. Online Lobby — Esperando Rival",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun OnlineLobbyWaitingPreview() {
    ShiftXOTheme {
        OnlineLobbyScreen(
            onlineState = OnlineUiState(
                isOnlineMode = true,
                roomCode = "XK9P",
                mySeat = OnlineSeat.X,
                onlineMode = OnlineGameMode.INFINITO,
                roomStatus = OnlineRoomStatus.ESPERANDO,
            ),
            reduceAnimations = false,
            onSelectMode = {},
            onCreateRoom = {},
            onJoinRoom = {},
            onCancelWaitingRoom = {},
            onClearError = {},
            onNavigateBack = {},
        )
    }
}
