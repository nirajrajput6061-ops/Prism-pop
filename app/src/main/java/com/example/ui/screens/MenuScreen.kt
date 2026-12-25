package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BestScores
import com.example.game.GameMode
import com.example.game.SettingsState
import com.example.ui.components.CrownIcon
import com.example.ui.components.FloatingBackgroundBlocks
import com.example.ui.components.GlossyModeButton
import com.example.ui.components.PrismPopLogo
import com.example.ui.theme.BgRoyalBottom
import com.example.ui.theme.BgRoyalMid
import com.example.ui.theme.BgRoyalTop
import com.example.ui.theme.ChipMusicEnd
import com.example.ui.theme.ChipMusicStart
import com.example.ui.theme.ChipRulesEnd
import com.example.ui.theme.ChipRulesStart
import com.example.ui.theme.ChipSoundEnd
import com.example.ui.theme.ChipSoundStart
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.PillBg
import com.example.ui.theme.PillBorder
import com.example.ui.theme.PrismAmberBottom
import com.example.ui.theme.PrismAmberLip
import com.example.ui.theme.PrismAmberTop
import com.example.ui.theme.PrismCyanBottom
import com.example.ui.theme.PrismCyanLip
import com.example.ui.theme.PrismCyanTop
import com.example.ui.theme.PrismEmeraldBottom
import com.example.ui.theme.PrismEmeraldLip
import com.example.ui.theme.PrismEmeraldTop
import com.example.ui.theme.PrismGold

@Composable
fun MenuScreen(
    bestScores: BestScores,
    settings: SettingsState,
    onStartMode: (GameMode) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRules: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
    modifier: Modifier = Modifier,
    applyBottomSafePadding: Boolean = true,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(BgRoyalTop, BgRoyalMid, BgRoyalBottom)),
            )
            .drawBehind {
                // Radial sunlit glow behind logo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x594CAAFF), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.28f),
                        radius = size.maxDimension * 0.48f,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.28f),
                    radius = size.maxDimension * 0.48f,
                )
            },
    ) {
        FloatingBackgroundBlocks()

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
            val minViewportHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minViewportHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
            // Top bar: Best Score pill + Settings button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(PillBg)
                        .border(1.5.dp, PillBorder, RoundedCornerShape(99.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("menu_best_score_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CrownIcon(modifier = Modifier.size(22.dp))
                    Text(
                        text = bestScores.overallBest.toString(),
                        style = TextStyle(
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = PrismGold,
                        ),
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .testTag("menu_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // Center hero logo + mode buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 340.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PrismPopLogo()

                Spacer(modifier = Modifier.height(30.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    GlossyModeButton(
                        text = stringResource(R.string.mode_blitz),
                        badge = stringResource(R.string.mode_blitz_badge),
                        topColor = PrismAmberTop,
                        bottomColor = PrismAmberBottom,
                        lipColor = PrismAmberLip,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        },
                        onClick = { onStartMode(GameMode.BLITZ) },
                        testTag = "mode_blitz_button",
                    )

                    GlossyModeButton(
                        text = stringResource(R.string.mode_classic),
                        topColor = PrismEmeraldTop,
                        bottomColor = PrismEmeraldBottom,
                        lipColor = PrismEmeraldLip,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(27.dp),
                            )
                        },
                        onClick = { onStartMode(GameMode.CLASSIC) },
                        testTag = "mode_classic_button",
                    )

                    GlossyModeButton(
                        text = stringResource(R.string.mode_surge),
                        badge = stringResource(R.string.mode_surge_badge),
                        topColor = PrismCyanTop,
                        bottomColor = PrismCyanBottom,
                        lipColor = PrismCyanLip,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(27.dp),
                            )
                        },
                        onClick = { onStartMode(GameMode.SURGE) },
                        testTag = "mode_surge_button",
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Subtle per-mode best score readout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ModeBestTag(label = stringResource(R.string.mode_blitz), score = bestScores.blitz)
                    ModeBestTag(label = stringResource(R.string.mode_classic), score = bestScores.classic)
                    ModeBestTag(label = stringResource(R.string.mode_surge), score = bestScores.surge)
                }
            }

            // Footer quick chips: Sound, Music & Rules
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 12.dp, bottom = 10.dp),
            ) {
                MenuMiniChip(
                    label = stringResource(R.string.label_sound),
                    icon = if (settings.soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    contentDescription = stringResource(R.string.cd_toggle_sound),
                    startColor = ChipSoundStart,
                    endColor = ChipSoundEnd,
                    dimmed = !settings.soundEnabled,
                    onClick = onToggleSound,
                    testTag = "menu_sound_chip",
                )
                MenuMiniChip(
                    label = stringResource(R.string.label_music),
                    icon = if (settings.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                    contentDescription = stringResource(R.string.cd_toggle_music),
                    startColor = ChipMusicStart,
                    endColor = ChipMusicEnd,
                    dimmed = !settings.musicEnabled,
                    onClick = onToggleMusic,
                    testTag = "menu_music_chip",
                )
                MenuMiniChip(
                    label = stringResource(R.string.label_rules),
                    icon = Icons.Rounded.HelpOutline,
                    contentDescription = stringResource(R.string.cd_open_rules),
                    startColor = ChipRulesStart,
                    endColor = ChipRulesEnd,
                    dimmed = false,
                    onClick = onOpenRules,
                    testTag = "menu_rules_chip",
                )
            }
            }
        }
    }
}

@Composable
private fun ModeBestTag(label: String, score: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(),
            style = TextStyle(
                fontFamily = NunitoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.sp,
                letterSpacing = 0.8.sp,
                color = Color.White.copy(alpha = 0.56f),
            ),
        )
        Text(
            text = score.toString(),
            style = TextStyle(
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = PrismGold.copy(alpha = 0.9f),
            ),
        )
    }
}

@Composable
private fun MenuMiniChip(
    label: String,
    icon: ImageVector,
    contentDescription: String,
    startColor: Color,
    endColor: Color,
    dimmed: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 40.dp, color = Color.White.copy(alpha = 0.3f)),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .shadow(8.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        if (dimmed) listOf(Color(0xFF4B5B82), Color(0xFF334061))
                        else listOf(startColor, endColor),
                    ),
                )
                .border(2.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = if (dimmed) 0.6f else 1f),
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = TextStyle(
                fontFamily = NunitoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.92f),
            ),
        )
    }
}
