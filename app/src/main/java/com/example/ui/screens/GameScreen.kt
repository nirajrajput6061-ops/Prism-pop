package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ActiveModal
import com.example.game.GameMode
import com.example.game.GameUiState
import com.example.game.PraiseEvent
import com.example.game.PrismPopViewModel
import com.example.game.TrayPiece
import com.example.ui.components.CrownIcon
import com.example.ui.components.drawCrystalBlock
import com.example.ui.theme.BoardCellBorder
import com.example.ui.theme.BoardCellEmpty
import com.example.ui.theme.BoardFrameHighlight
import com.example.ui.theme.BoardFrameRim
import com.example.ui.theme.BoardWell
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.GameBgBottom
import com.example.ui.theme.GameBgMid
import com.example.ui.theme.GameBgTop
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.PillBg
import com.example.ui.theme.PillBorder
import com.example.ui.theme.PrismAmberTop
import com.example.ui.theme.PrismCyanPop
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismGoldLight
import com.example.ui.theme.PrismUrgentBg
import com.example.ui.theme.TextDarkAmber
import kotlin.math.roundToInt
import kotlin.math.sin

private class RectHolder(var rect: Rect = Rect.Zero)

private data class DragSession(
    val trayIndex: Int,
    val piece: TrayPiece,
    val pointerRoot: Offset,
    val snapRow: Int?,
    val snapCol: Int?,
    val previewRows: Set<Int>,
    val previewCols: Set<Int>,
)

@Composable
fun GameScreen(
    state: GameUiState,
    viewModel: PrismPopViewModel,
    modifier: Modifier = Modifier,
    applyBottomSafePadding: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    // Handle system back press cleanly
    BackHandler {
        when {
            state.activeModal == ActiveModal.NONE -> viewModel.openModal(ActiveModal.PAUSE)
            state.activeModal != ActiveModal.GAME_OVER -> viewModel.closeModal()
            else -> viewModel.returnToMenu()
        }
    }

    // Trigger tactile haptics from ViewModel events
    LaunchedEffect(state.hapticPulseToken) {
        if (state.hapticPulseToken > 0 && state.settings.hapticsEnabled) {
            haptics.performHapticFeedback(
                if (state.hapticStrong) HapticFeedbackType.LongPress
                else HapticFeedbackType.TextHandleMove,
            )
        }
    }

    // Score spring bump animation — read exclusively inside graphicsLayer to avoid per-frame recomposition
    val scoreScale = remember { Animatable(1f) }
    LaunchedEffect(state.scoreBumpToken) {
        if (state.scoreBumpToken > 0) {
            scoreScale.snapTo(1.22f)
            scoreScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 500f))
        }
    }

    // Non-observed geometry holders — updating layout bounds never triggers recomposition
    val rootBoundsHolder = remember { RectHolder() }
    val boardBoundsHolder = remember { RectHolder() }
    val slotBounds = remember { Array(3) { Rect.Zero } }

    var dragSession by remember { mutableStateOf<DragSession?>(null) }

    // Cancel any active drag cleanly if a modal opens or game ends
    LaunchedEffect(state.activeModal, state.screen) {
        if (state.activeModal != ActiveModal.NONE) {
            dragSession = null
        }
    }

    val latestState by rememberUpdatedState(state)
    val maxLiftPx = remember(density) { with(density) { 82.dp.toPx() } }
    val shakeMaxPx = remember(density) { with(density) { 7.dp.toPx() } }

    // Reusable zero-allocation drawing objects
    val facetPath = remember { Path() }
    val diamondPath = remember { Path() }
    val popupPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
            setShadowLayer(8f, 0f, 3f, android.graphics.Color.argb(180, 0, 0, 0))
        }
    }

    // Urgent timer pulse — only read in graphicsLayer when urgent
    val isUrgent = state.mode == GameMode.BLITZ && state.timeRemaining in 1..15
    val urgentPulseState = if (isUrgent) {
        val infinite = rememberInfiniteTransition(label = "urgent_pulse_tr")
        infinite.animateFloat(
            initialValue = 1f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(360, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "urgent_pulse",
        )
    } else {
        null
    }

    val smoothSurgeEnergy by animateFloatAsState(
        targetValue = state.surgeEnergy.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "surge_energy",
    )

    fun computeDragSession(
        trayIdx: Int,
        piece: TrayPiece,
        pointerRoot: Offset,
        previous: DragSession?,
    ): DragSession {
        val boardRect = boardBoundsHolder.rect
        val cellPx = if (boardRect.width > 0f) boardRect.width / GameUiState.BOARD_SIZE else 0f
        if (cellPx <= 0f) {
            return DragSession(trayIdx, piece, pointerRoot, null, null, emptySet(), emptySet())
        }
        val liftPx = (cellPx * 1.78f).coerceAtMost(maxLiftPx)
        val pieceCenterRoot = Offset(pointerRoot.x, pointerRoot.y - liftPx)
        val pieceW = piece.shape.cols * cellPx
        val pieceH = piece.shape.rows * cellPx
        val pieceTopLeftRoot = Offset(pieceCenterRoot.x - pieceW / 2f, pieceCenterRoot.y - pieceH / 2f)

        val relCol = ((pieceTopLeftRoot.x - boardRect.left) / cellPx).roundToInt()
        val relRow = ((pieceTopLeftRoot.y - boardRect.top) / cellPx).roundToInt()

        // Only recompute placement & clearing-line preview when crossing into a new candidate cell
        if (previous != null &&
            previous.trayIndex == trayIdx &&
            previous.piece.uid == piece.uid &&
            previous.snapRow == relRow &&
            previous.snapCol == relCol
        ) {
            return previous.copy(pointerRoot = pointerRoot)
        }

        val currentBoard = latestState.board
        val valid = viewModel.canPlace(currentBoard, piece.shape, relRow, relCol)
        val (pRows, pCols) = if (valid) {
            viewModel.previewClearingLines(currentBoard, piece.shape, relRow, relCol)
        } else {
            emptySet<Int>() to emptySet()
        }

        return DragSession(
            trayIndex = trayIdx,
            piece = piece,
            pointerRoot = pointerRoot,
            snapRow = if (valid) relRow else null,
            snapCol = if (valid) relCol else null,
            previewRows = pRows,
            previewCols = pCols,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(GameBgTop, GameBgMid, GameBgBottom)),
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x5C5C8AFF), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                        radius = size.maxDimension * 0.52f,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.42f),
                    radius = size.maxDimension * 0.52f,
                )
            }
            .onGloballyPositioned { rootBoundsHolder.rect = it.boundsInRoot() },
    ) {
        val insetSides = if (applyBottomSafePadding) {
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
        } else {
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(insetSides)),
        ) {
            val isVeryCompactHeight = maxHeight < 560.dp
            val isCompactHeight = maxHeight < 640.dp
            val trayHeight = when {
                isVeryCompactHeight -> 94.dp
                isCompactHeight -> 108.dp
                else -> 124.dp
            }
            val scoreSizeSp = when {
                isVeryCompactHeight -> 34.sp
                isCompactHeight -> 40.sp
                else -> 48.sp
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // 1. Top HUD Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 500.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 2.dp),
                    ) {
                        CrownIcon(modifier = Modifier.size(30.dp))
                        Text(
                            text = state.bestScores.forMode(state.mode).toString(),
                            style = TextStyle(
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                color = PrismGold,
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.35f),
                                    offset = Offset(0f, 3f),
                                    blurRadius = 4f,
                                ),
                            ),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (state.mode == GameMode.BLITZ) {
                            val mins = state.timeRemaining / 60
                            val secs = state.timeRemaining % 60
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .graphicsLayer {
                                        val s = urgentPulseState?.value ?: 1f
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (isUrgent) PrismUrgentBg else PillBg)
                                    .border(1.5.dp, PillBorder, RoundedCornerShape(99.dp))
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                                    .testTag("blitz_timer_pill"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = stringResource(R.string.cd_timer),
                                    tint = if (isUrgent) Color.White else Color(0xFFFFE285),
                                    modifier = Modifier.size(17.dp),
                                )
                                Text(
                                    text = "%d:%02d".format(mins, secs),
                                    style = TextStyle(
                                        fontFamily = FredokaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = if (isUrgent) Color.White else Color(0xFFFFE285),
                                    ),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(PillBg)
                                    .border(1.5.dp, PillBorder, RoundedCornerShape(99.dp))
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = state.mode.label.uppercase(),
                                    style = TextStyle(
                                        fontFamily = NunitoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        letterSpacing = 0.8.sp,
                                        color = if (state.mode == GameMode.SURGE) PrismCyanPop else Color.White.copy(alpha = 0.9f),
                                    ),
                                )
                            }
                        }

                        IconButton(
                            onClick = { viewModel.openModal(ActiveModal.PAUSE) },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .testTag("game_pause_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = stringResource(R.string.cd_pause),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        IconButton(
                            onClick = { viewModel.openModal(ActiveModal.SETTINGS) },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .testTag("game_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.cd_settings),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // 2. Score Display & Combo / Surge bar
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Text(
                        text = state.score.toString(),
                        style = TextStyle(
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = scoreSizeSp,
                            lineHeight = scoreSizeSp,
                            color = Color.White,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.35f),
                                offset = Offset(0f, 5f),
                                blurRadius = 10f,
                            ),
                        ),
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = scoreScale.value
                                scaleY = scoreScale.value
                            }
                            .testTag("game_score_text"),
                    )

                    Row(
                        modifier = Modifier
                            .height(26.dp)
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnimatedVisibility(
                            visible = state.combo >= 2,
                            enter = scaleIn() + fadeIn(),
                            exit = scaleOut() + fadeOut(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(
                                        Brush.horizontalGradient(listOf(PrismAmberTop, Color(0xFFFFBF69))),
                                    )
                                    .padding(horizontal = 11.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.label_combo_format, state.combo),
                                    style = TextStyle(
                                        fontFamily = NunitoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        color = TextDarkAmber,
                                    ),
                                )
                            }
                        }

                        if (state.mode == GameMode.SURGE) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(PillBg)
                                    .border(1.dp, PrismCyanPop.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = PrismCyanPop,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = stringResource(R.string.label_surge_meter, state.surgeMultiplier),
                                    style = TextStyle(
                                        fontFamily = NunitoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        color = PrismCyanPop,
                                    ),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(56.dp)
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Color.White.copy(alpha = 0.16f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                transformOrigin = TransformOrigin(0f, 0.5f)
                                                scaleX = smoothSurgeEnergy
                                            }
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(
                                                Brush.horizontalGradient(listOf(PrismCyanPop, PrismGold)),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. 8x8 Crystal Board Frame — GPU damped sinusoidal shake (zero relayout)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val boardSide = minOf(maxWidth, maxHeight)
                    val boardBorderBrush = if (state.boardGlow > 0.04f) {
                        Brush.verticalGradient(
                            listOf(
                                androidx.compose.ui.graphics.lerp(BoardFrameHighlight, state.boardGlowColor, state.boardGlow.coerceIn(0f, 1f)),
                                androidx.compose.ui.graphics.lerp(BoardFrameRim, Color.White, state.boardGlow.coerceIn(0f, 0.7f)),
                            ),
                        )
                    } else {
                        Brush.verticalGradient(listOf(BoardFrameHighlight, BoardFrameRim))
                    }
                    Box(
                        modifier = Modifier
                            .size(boardSide)
                            .graphicsLayer {
                                val s = state.shakeStrength
                                if (s > 0.02f) {
                                    translationX = sin(s * 38f) * s * shakeMaxPx
                                    translationY = sin(s * 29f + 1.2f) * s * shakeMaxPx * 0.65f
                                } else {
                                    translationX = 0f
                                    translationY = 0f
                                }
                            }
                            .shadow(
                                elevation = if (state.boardGlow > 0.08f) 24.dp else 16.dp,
                                shape = RoundedCornerShape(20.dp),
                                ambientColor = if (state.boardGlow > 0.08f) state.boardGlowColor else Color.Black,
                                spotColor = if (state.boardGlow > 0.08f) state.boardGlowColor else Color.Black,
                            )
                            .clip(RoundedCornerShape(20.dp))
                            .background(BoardWell)
                            .border(
                                width = (3.5f + state.boardGlow * 1.4f).dp,
                                brush = boardBorderBrush,
                                shape = RoundedCornerShape(20.dp),
                            )
                            .padding(8.dp),
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .aspectRatio(1f)
                                .onGloballyPositioned { boardBoundsHolder.rect = it.boundsInRoot() }
                                .testTag("game_board_canvas"),
                        ) {
                            val sizeN = GameUiState.BOARD_SIZE
                            val cell = size.width / sizeN
                            val cellGap = (cell * 0.06f).coerceAtLeast(1.5f)
                            val cellInner = cell - cellGap * 2f
                            val emptyCorner = CornerRadius(cellInner * 0.16f, cellInner * 0.16f)
                            val highlightCorner = CornerRadius(cellInner * 0.18f, cellInner * 0.18f)
                            val session = dragSession

                            // Recessed empty grid cells
                            for (r in 0 until sizeN) {
                                val rowWillClear = session != null && r in session.previewRows
                                for (c in 0 until sizeN) {
                                    val willClear = rowWillClear || (session != null && c in session.previewCols)
                                    val x = c * cell + cellGap
                                    val y = r * cell + cellGap
                                    drawRoundRect(
                                        color = if (willClear) PrismGold.copy(alpha = 0.25f) else BoardCellEmpty,
                                        topLeft = Offset(x, y),
                                        size = Size(cellInner, cellInner),
                                        cornerRadius = emptyCorner,
                                    )
                                    drawRoundRect(
                                        color = if (willClear) PrismGoldLight.copy(alpha = 0.65f) else BoardCellBorder,
                                        topLeft = Offset(x, y),
                                        size = Size(cellInner, cellInner),
                                        cornerRadius = emptyCorner,
                                        style = Stroke(width = if (willClear) 2.2f else 1f),
                                    )
                                }
                            }

                            // Occupied crystal blocks
                            for (r in 0 until sizeN) {
                                val rowWillClear = session != null && r in session.previewRows
                                val boardRow = state.board[r]
                                for (c in 0 until sizeN) {
                                    val color = boardRow[c] ?: continue
                                    drawCrystalBlock(
                                        color = color,
                                        topLeft = Offset(c * cell, r * cell),
                                        blockSize = cell,
                                        reusableFacetPath = facetPath,
                                    )
                                    if (rowWillClear || (session != null && c in session.previewCols)) {
                                        val x = c * cell + cellGap
                                        val y = r * cell + cellGap
                                        drawRoundRect(
                                            color = session.piece.color.glow.copy(alpha = 0.42f),
                                            topLeft = Offset(x, y),
                                            size = Size(cellInner, cellInner),
                                            cornerRadius = highlightCorner,
                                        )
                                        drawRoundRect(
                                            color = Color.White.copy(alpha = 0.78f),
                                            topLeft = Offset(x + 1f, y + 1f),
                                            size = Size(cellInner - 2f, cellInner - 2f),
                                            cornerRadius = highlightCorner,
                                            style = Stroke(width = 2.4f),
                                        )
                                    }
                                }
                            }

                            // Ghost snap preview for dragged piece
                            if (session?.snapRow != null && session.snapCol != null) {
                                val cells = session.piece.shape.cells
                                for (i in cells.indices) {
                                    val offsetCell = cells[i]
                                    val r = session.snapRow + offsetCell.row
                                    val c = session.snapCol + offsetCell.col
                                    drawCrystalBlock(
                                        color = session.piece.color,
                                        topLeft = Offset(c * cell, r * cell),
                                        blockSize = cell,
                                        alpha = 0.48f,
                                        reusableFacetPath = facetPath,
                                    )
                                }
                            }

                            // Placement pop ripples synchronized with crystal drop
                            val pops = state.placementPops
                            for (i in pops.indices) {
                                val pop = pops[i]
                                val alpha = (1f - pop.progress).coerceIn(0f, 1f) * 0.72f
                                val expand = pop.progress * cell * 0.18f
                                val px = pop.col * cell + cellGap - expand
                                val py = pop.row * cell + cellGap - expand
                                val ps = cellInner + expand * 2f
                                drawRoundRect(
                                    color = pop.color.copy(alpha = alpha),
                                    topLeft = Offset(px, py),
                                    size = Size(ps, ps),
                                    cornerRadius = CornerRadius(ps * 0.22f, ps * 0.22f),
                                    style = Stroke(width = (1f - pop.progress) * 4.5f + 1f),
                                )
                            }

                            // Dual-layer glowing line clear laser beams
                            val flashes = state.lineFlashes
                            for (i in flashes.indices) {
                                val flash = flashes[i]
                                val alpha = (1f - flash.progress).coerceIn(0f, 1f)
                                val beamScale = 0.55f + (1f - flash.progress) * 0.45f
                                if (flash.isRow) {
                                    val cy = flash.index * cell + cell * 0.5f
                                    val auraH = cell * 1.15f * beamScale
                                    val coreH = cell * 0.44f * beamScale
                                    drawRoundRect(
                                        color = flash.color.copy(alpha = alpha * 0.58f),
                                        topLeft = Offset(0f, cy - auraH / 2f),
                                        size = Size(size.width, auraH),
                                        cornerRadius = CornerRadius(auraH * 0.5f, auraH * 0.5f),
                                    )
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = alpha * 0.92f),
                                        topLeft = Offset(0f, cy - coreH / 2f),
                                        size = Size(size.width, coreH),
                                        cornerRadius = CornerRadius(coreH * 0.5f, coreH * 0.5f),
                                    )
                                } else {
                                    val cx = flash.index * cell + cell * 0.5f
                                    val auraW = cell * 1.15f * beamScale
                                    val coreW = cell * 0.44f * beamScale
                                    drawRoundRect(
                                        color = flash.color.copy(alpha = alpha * 0.58f),
                                        topLeft = Offset(cx - auraW / 2f, 0f),
                                        size = Size(auraW, size.height),
                                        cornerRadius = CornerRadius(auraW * 0.5f, auraW * 0.5f),
                                    )
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = alpha * 0.92f),
                                        topLeft = Offset(cx - coreW / 2f, 0f),
                                        size = Size(coreW, size.height),
                                        cornerRadius = CornerRadius(coreW * 0.5f, coreW * 0.5f),
                                    )
                                }
                            }

                            // Shatter burst particles: 4-point sparkles, diamonds, and crystal squares
                            val particles = state.particles
                            for (i in particles.indices) {
                                val p = particles[i]
                                val px = p.x * cell
                                val py = p.y * cell
                                val ps = p.size * cell
                                rotate(degrees = p.rotation, pivot = Offset(px, py)) {
                                    when (p.shape) {
                                        com.example.game.ParticleShape.SPARKLE -> {
                                            diamondPath.reset()
                                            diamondPath.moveTo(px, py - ps * 1.2f)
                                            diamondPath.lineTo(px + ps * 0.3f, py - ps * 0.3f)
                                            diamondPath.lineTo(px + ps * 1.2f, py)
                                            diamondPath.lineTo(px + ps * 0.3f, py + ps * 0.3f)
                                            diamondPath.lineTo(px, py + ps * 1.2f)
                                            diamondPath.lineTo(px - ps * 0.3f, py + ps * 0.3f)
                                            diamondPath.lineTo(px - ps * 1.2f, py)
                                            diamondPath.lineTo(px - ps * 0.3f, py - ps * 0.3f)
                                            diamondPath.close()
                                            drawPath(diamondPath, p.color.copy(alpha = p.alpha))
                                        }
                                        com.example.game.ParticleShape.DIAMOND -> {
                                            diamondPath.reset()
                                            diamondPath.moveTo(px, py - ps)
                                            diamondPath.lineTo(px + ps * 0.72f, py)
                                            diamondPath.lineTo(px, py + ps)
                                            diamondPath.lineTo(px - ps * 0.72f, py)
                                            diamondPath.close()
                                            drawPath(diamondPath, p.color.copy(alpha = p.alpha))
                                        }
                                        com.example.game.ParticleShape.SQUARE -> {
                                            drawRoundRect(
                                                color = p.color.copy(alpha = p.alpha),
                                                topLeft = Offset(px - ps / 2f, py - ps / 2f),
                                                size = Size(ps, ps),
                                                cornerRadius = CornerRadius(ps * 0.25f, ps * 0.25f),
                                            )
                                        }
                                    }
                                }
                            }

                            // Floating score popups (reuses single hoisted native Paint)
                            val texts = state.floatingTexts
                            if (texts.isNotEmpty()) {
                                val nativeCanvas = drawContext.canvas.nativeCanvas
                                for (i in texts.indices) {
                                    val ft = texts[i]
                                    popupPaint.textSize = cell * 0.52f * ft.scale
                                    popupPaint.color = android.graphics.Color.argb(
                                        (ft.alpha * 255).toInt().coerceIn(0, 255),
                                        (ft.color.red * 255).toInt(),
                                        (ft.color.green * 255).toInt(),
                                        (ft.color.blue * 255).toInt(),
                                    )
                                    nativeCanvas.drawText(
                                        ft.text,
                                        ft.x * cell,
                                        ft.y * cell,
                                        popupPaint,
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Three-Slot Crystal Piece Tray — zero-lag instant touch-down drag with single-pointer lock
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp)
                        .height(trayHeight)
                        .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (slotIndex in 0 until 3) {
                        val piece = state.tray.getOrNull(slotIndex)
                        val isDraggingThis = dragSession?.trayIndex == slotIndex

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = if (piece != null && !isDraggingThis) 0.14f else 0.05f),
                                    shape = RoundedCornerShape(18.dp),
                                )
                                .onGloballyPositioned { coords ->
                                    slotBounds[slotIndex] = coords.boundsInRoot()
                                }
                                .pointerInput(slotIndex) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val activePiece = latestState.tray.getOrNull(slotIndex)
                                            ?: return@awaitEachGesture
                                        if (latestState.activeModal != ActiveModal.NONE ||
                                            latestState.screen != com.example.game.AppScreen.GAME
                                        ) {
                                            return@awaitEachGesture
                                        }
                                        // Ignore second finger if another slot is already dragging
                                        if (dragSession != null) return@awaitEachGesture

                                        val pointerId = down.id
                                        down.consume()
                                        viewModel.onPiecePickup()
                                        var session = computeDragSession(
                                            trayIdx = slotIndex,
                                            piece = activePiece,
                                            pointerRoot = slotBounds[slotIndex].topLeft + down.position,
                                            previous = null,
                                        )
                                        dragSession = session

                                        var releasedNormally = false
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == pointerId }
                                                ?: break
                                            if (latestState.activeModal != ActiveModal.NONE) {
                                                break
                                            }
                                            if (change.changedToUpIgnoreConsumed()) {
                                                change.consume()
                                                releasedNormally = true
                                                break
                                            }
                                            change.consume()
                                            session = computeDragSession(
                                                trayIdx = slotIndex,
                                                piece = activePiece,
                                                pointerRoot = slotBounds[slotIndex].topLeft + change.position,
                                                previous = session,
                                            )
                                            dragSession = session
                                        }

                                        dragSession = null
                                        if (releasedNormally) {
                                            if (session.snapRow != null && session.snapCol != null) {
                                                viewModel.placePiece(
                                                    trayIndex = slotIndex,
                                                    anchorRow = session.snapRow,
                                                    anchorCol = session.snapCol,
                                                )
                                            } else {
                                                viewModel.onInvalidDrop()
                                            }
                                        }
                                    }
                                }
                                .testTag("tray_slot_$slotIndex"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (piece != null && !isDraggingThis) {
                                TrayPieceCanvas(
                                    piece = piece,
                                    dimmed = !piece.canFit,
                                    facetPath = facetPath,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating dragged piece rendered cleanly above everything at full board scale
        val activeDrag = dragSession
        val boardWidth = boardBoundsHolder.rect.width
        val boardCellPx = if (boardWidth > 0f) boardWidth / GameUiState.BOARD_SIZE else 0f
        if (activeDrag != null && boardCellPx > 0f) {
            val liftPx = (boardCellPx * 1.78f).coerceAtMost(maxLiftPx)
            val pieceW = activeDrag.piece.shape.cols * boardCellPx
            val pieceH = activeDrag.piece.shape.rows * boardCellPx
            val drawLeft = activeDrag.pointerRoot.x - rootBoundsHolder.rect.left - pieceW / 2f
            val drawTop = activeDrag.pointerRoot.y - rootBoundsHolder.rect.top - liftPx - pieceH / 2f
            val widthDp = with(density) { pieceW.toDp() }
            val heightDp = with(density) { pieceH.toDp() }

            Canvas(
                modifier = Modifier
                    .offset { IntOffset(drawLeft.roundToInt(), drawTop.roundToInt()) }
                    .size(width = widthDp, height = heightDp)
                    .graphicsLayer {
                        scaleX = 1.03f
                        scaleY = 1.03f
                        alpha = 0.96f
                    },
            ) {
                val cells = activeDrag.piece.shape.cells
                for (i in cells.indices) {
                    val cell = cells[i]
                    drawCrystalBlock(
                        color = activeDrag.piece.color,
                        topLeft = Offset(cell.col * boardCellPx, cell.row * boardCellPx),
                        blockSize = boardCellPx,
                        reusableFacetPath = facetPath,
                        haloAlpha = 0.32f,
                    )
                }
            }
        }

        // Praise banner overlay — non-interactive so touches pass right through to the board
        PraiseBannerOverlay(
            praise = state.praise,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-54).dp),
        )
    }
}

@Composable
private fun TrayPieceCanvas(
    piece: TrayPiece,
    dimmed: Boolean,
    facetPath: Path,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val maxCellW = size.width / maxOf(piece.shape.cols, 1)
        val maxCellH = size.height / maxOf(piece.shape.rows, 1)
        val idealCell = with(density) { 26.dp.toPx() }
        val cell = minOf(maxCellW, maxCellH, idealCell)
        val totalW = piece.shape.cols * cell
        val totalH = piece.shape.rows * cell
        val startX = (size.width - totalW) / 2f
        val startY = (size.height - totalH) / 2f

        val cells = piece.shape.cells
        for (i in cells.indices) {
            val c = cells[i]
            drawCrystalBlock(
                color = piece.color,
                topLeft = Offset(startX + c.col * cell, startY + c.row * cell),
                blockSize = cell,
                dimmed = dimmed,
                reusableFacetPath = facetPath,
            )
        }
    }
}

@Composable
private fun PraiseBannerOverlay(
    praise: PraiseEvent?,
    modifier: Modifier = Modifier,
) {
    var cachedPraise by remember { mutableStateOf(praise) }
    if (praise != null) cachedPraise = praise

    AnimatedVisibility(
        visible = praise != null,
        enter = scaleIn(
            initialScale = 0.45f,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        ) + fadeIn(tween(140)),
        exit = scaleOut(targetScale = 0.9f, animationSpec = tween(260)) + fadeOut(tween(260)),
        modifier = modifier,
    ) {
        cachedPraise?.let { event ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    Text(
                        text = event.title,
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 46.sp,
                            letterSpacing = 2.sp,
                            color = Color(0xFF783000),
                        ),
                        modifier = Modifier.offset(y = 4.dp),
                    )
                    Text(
                        text = event.title,
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 46.sp,
                            letterSpacing = 2.sp,
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFFFFF7A1), Color(0xFFFFB703), Color(0xFFFB8500)),
                            ),
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.45f),
                                offset = Offset(0f, 8f),
                                blurRadius = 18f,
                            ),
                        ),
                    )
                }
                Text(
                    text = event.subtitle,
                    style = TextStyle(
                        fontFamily = NunitoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        letterSpacing = 1.sp,
                        color = Color.White,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.65f),
                            offset = Offset(0f, 3f),
                            blurRadius = 8f,
                        ),
                    ),
                )
            }
        }
    }
}
