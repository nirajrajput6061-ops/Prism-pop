package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ActiveModal
import com.example.game.GameUiState
import com.example.ui.components.GlossyModalButton
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.ModalBorder
import com.example.ui.theme.ModalBottom
import com.example.ui.theme.ModalTop
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.PrismAmberBottom
import com.example.ui.theme.PrismAmberLip
import com.example.ui.theme.PrismAmberTop
import com.example.ui.theme.PrismBadgeRed
import com.example.ui.theme.PrismCyanBottom
import com.example.ui.theme.PrismCyanLip
import com.example.ui.theme.PrismCyanTop
import com.example.ui.theme.PrismEmeraldBottom
import com.example.ui.theme.PrismEmeraldLip
import com.example.ui.theme.PrismEmeraldTop
import com.example.ui.theme.PrismGold
import com.example.ui.theme.StatBoxBg
import com.example.ui.theme.TextDarkEmerald

@Composable
fun GameModalOverlay(
    state: GameUiState,
    onClose: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleHaptics: () -> Unit,
    onResetScores: () -> Unit,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit,
    onButtonClick: () -> Unit = {},
) {
    // Cache last non-NONE modal so exit animation fades/scales out the actual card smoothly
    var displayedModal by remember { mutableStateOf(state.activeModal) }
    if (state.activeModal != ActiveModal.NONE) {
        displayedModal = state.activeModal
    }

    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    AnimatedVisibility(
        visible = state.activeModal != ActiveModal.NONE,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB808122D))
                .clickable(
                    interactionSource = backdropInteraction,
                    indication = null,
                    onClick = {
                        if (state.activeModal != ActiveModal.GAME_OVER) onClose()
                    },
                )
                .padding(22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .animateEnterExit(
                        enter = scaleIn(initialScale = 0.88f, animationSpec = spring(stiffness = 450f)) + fadeIn(),
                        exit = scaleOut(targetScale = 0.9f) + fadeOut(),
                    )
                    .fillMaxWidth()
                    .widthIn(max = 344.dp)
                    .shadow(24.dp, RoundedCornerShape(26.dp))
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.verticalGradient(listOf(ModalTop, ModalBottom)))
                    .border(2.5.dp, ModalBorder, RoundedCornerShape(26.dp))
                    .clickable(interactionSource = cardInteraction, indication = null, onClick = {})
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 24.dp),
            ) {
                when (displayedModal) {
                    ActiveModal.SETTINGS -> SettingsModalContent(
                        soundEnabled = state.settings.soundEnabled,
                        musicEnabled = state.settings.musicEnabled,
                        hapticsEnabled = state.settings.hapticsEnabled,
                        onToggleSound = onToggleSound,
                        onToggleMusic = onToggleMusic,
                        onToggleHaptics = onToggleHaptics,
                        onResetScores = onResetScores,
                        onButtonClick = onButtonClick,
                        onClose = onClose,
                    )
                    ActiveModal.RULES -> RulesModalContent(onClose = onClose)
                    ActiveModal.PAUSE -> PauseModalContent(
                        onResume = onClose,
                        onRestart = onRestart,
                        onMainMenu = onMainMenu,
                    )
                    ActiveModal.GAME_OVER -> GameOverModalContent(
                        state = state,
                        onPlayAgain = onRestart,
                        onMainMenu = onMainMenu,
                    )
                    ActiveModal.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun ModalTitle(text: String) {
    Text(
        text = text,
        textAlign = TextAlign.Center,
        style = TextStyle(
            fontFamily = FredokaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            color = Color.White,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp),
    )
}

@Composable
private fun SettingsModalContent(
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    hapticsEnabled: Boolean,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleHaptics: () -> Unit,
    onResetScores: () -> Unit,
    onButtonClick: () -> Unit,
    onClose: () -> Unit,
) {
    var confirmReset by remember { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        ModalTitle(stringResource(R.string.label_settings))

        SettingRow(
            label = stringResource(R.string.setting_sound_effects),
            active = soundEnabled,
            activeText = stringResource(R.string.label_on),
            inactiveText = stringResource(R.string.label_off),
            onClick = onToggleSound,
            testTag = "setting_sound_toggle",
        )
        Spacer(modifier = Modifier.height(10.dp))
        SettingRow(
            label = stringResource(R.string.setting_music),
            active = musicEnabled,
            activeText = stringResource(R.string.label_on),
            inactiveText = stringResource(R.string.label_off),
            onClick = onToggleMusic,
            testTag = "setting_music_toggle",
        )
        Spacer(modifier = Modifier.height(10.dp))
        SettingRow(
            label = stringResource(R.string.setting_haptics),
            active = hapticsEnabled,
            activeText = stringResource(R.string.label_on),
            inactiveText = stringResource(R.string.label_off),
            onClick = onToggleHaptics,
            testTag = "setting_haptics_toggle",
        )
        Spacer(modifier = Modifier.height(10.dp))
        SettingActionRow(
            label = stringResource(R.string.setting_reset_scores),
            buttonText = stringResource(
                if (confirmReset) R.string.action_confirm_reset else R.string.action_reset,
            ),
            highlight = confirmReset,
            onClick = {
                if (confirmReset) {
                    onResetScores()
                    confirmReset = false
                } else {
                    onButtonClick()
                    confirmReset = true
                }
            },
            testTag = "setting_reset_scores_button",
        )

        Spacer(modifier = Modifier.height(20.dp))
        GlossyModalButton(
            text = stringResource(R.string.action_close),
            topColor = PrismEmeraldTop,
            bottomColor = PrismEmeraldBottom,
            lipColor = PrismEmeraldLip,
            onClick = onClose,
            testTag = "settings_close_button",
        )
    }
}

@Composable
private fun SettingRow(
    label: String,
    active: Boolean,
    activeText: String,
    inactiveText: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StatBoxBg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = NunitoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color.White,
            ),
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(99.dp))
                .background(
                    if (active) Brush.verticalGradient(listOf(PrismEmeraldTop, PrismEmeraldBottom))
                    else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.12f))),
                )
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(color = Color.White.copy(alpha = 0.35f)),
                    role = Role.Switch,
                    onClick = onClick,
                )
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .testTag(testTag),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (active) activeText else inactiveText,
                style = TextStyle(
                    fontFamily = NunitoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    letterSpacing = 0.6.sp,
                    color = if (active) TextDarkEmerald else Color.White.copy(alpha = 0.78f),
                ),
            )
        }
    }
}

@Composable
private fun SettingActionRow(
    label: String,
    buttonText: String,
    highlight: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StatBoxBg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = NunitoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color.White,
            ),
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(99.dp))
                .background(if (highlight) PrismBadgeRed else Color.White.copy(alpha = 0.18f))
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(color = Color.White.copy(alpha = 0.3f)),
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag(testTag),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = buttonText,
                style = TextStyle(
                    fontFamily = NunitoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    color = Color.White,
                ),
            )
        }
    }
}

@Composable
private fun RulesModalContent(onClose: () -> Unit) {
    val rules = remember {
        listOf(
            R.string.rule_1,
            R.string.rule_2,
            R.string.rule_3,
            R.string.rule_4,
            R.string.rule_5,
        )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        ModalTitle(stringResource(R.string.title_how_to_play))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(StatBoxBg)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            rules.forEachIndexed { idx, resId ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = "${idx + 1}.",
                        style = TextStyle(
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = PrismGold,
                        ),
                    )
                    Text(
                        text = stringResource(resId),
                        style = TextStyle(
                            fontFamily = NunitoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = Color.White.copy(alpha = 0.92f),
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        GlossyModalButton(
            text = stringResource(R.string.action_got_it),
            topColor = PrismCyanTop,
            bottomColor = PrismCyanBottom,
            lipColor = PrismCyanLip,
            onClick = onClose,
            testTag = "rules_got_it_button",
        )
    }
}

@Composable
private fun PauseModalContent(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ModalTitle(stringResource(R.string.title_paused))

        GlossyModalButton(
            text = stringResource(R.string.action_resume),
            topColor = PrismEmeraldTop,
            bottomColor = PrismEmeraldBottom,
            lipColor = PrismEmeraldLip,
            onClick = onResume,
            testTag = "pause_resume_button",
        )
        GlossyModalButton(
            text = stringResource(R.string.action_restart),
            topColor = PrismAmberTop,
            bottomColor = PrismAmberBottom,
            lipColor = PrismAmberLip,
            onClick = onRestart,
            testTag = "pause_restart_button",
        )
        GlossyModalButton(
            text = stringResource(R.string.action_main_menu),
            topColor = Color.Transparent,
            bottomColor = Color.Transparent,
            lipColor = Color.Transparent,
            isGhost = true,
            onClick = onMainMenu,
            testTag = "pause_menu_button",
        )
    }
}

@Composable
private fun GameOverModalContent(
    state: GameUiState,
    onPlayAgain: () -> Unit,
    onMainMenu: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (state.isNewBest) {
            Box(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Brush.horizontalGradient(listOf(PrismAmberTop, PrismGold)))
                    .padding(horizontal = 12.dp, vertical = 3.dp),
            ) {
                Text(
                    text = stringResource(R.string.label_new_best),
                    style = TextStyle(
                        fontFamily = NunitoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        color = Color(0xFF2B1400),
                    ),
                )
            }
        }

        ModalTitle(
            stringResource(if (state.isTimeUp) R.string.title_time_up else R.string.title_game_over),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatBox(
                label = stringResource(R.string.label_score),
                value = state.score.toString(),
                highlight = false,
                modifier = Modifier.weight(1f),
            )
            StatBox(
                label = stringResource(R.string.label_best),
                value = state.bestScores.forMode(state.mode).toString(),
                highlight = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatBox(
                label = stringResource(R.string.label_lines),
                value = state.linesCleared.toString(),
                highlight = false,
                modifier = Modifier.weight(1f),
            )
            StatBox(
                label = stringResource(R.string.label_max_combo),
                value = if (state.maxCombo > 0) "×${state.maxCombo}" else "—",
                highlight = false,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GlossyModalButton(
                text = stringResource(R.string.action_play_again),
                topColor = PrismEmeraldTop,
                bottomColor = PrismEmeraldBottom,
                lipColor = PrismEmeraldLip,
                onClick = onPlayAgain,
                testTag = "gameover_play_again_button",
            )
            GlossyModalButton(
                text = stringResource(R.string.action_main_menu),
                topColor = Color.Transparent,
                bottomColor = Color.Transparent,
                lipColor = Color.Transparent,
                isGhost = true,
                onClick = onMainMenu,
                testTag = "gameover_menu_button",
            )
        }
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(StatBoxBg)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label.uppercase(),
            style = TextStyle(
                fontFamily = NunitoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                color = Color.White.copy(alpha = 0.65f),
            ),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = TextStyle(
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = if (highlight) PrismGold else Color.White,
            ),
        )
    }
}
