package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PrismPopColorScheme = darkColorScheme(
    primary = PrismAmberTop,
    onPrimary = TextDarkAmber,
    secondary = PrismEmeraldTop,
    onSecondary = TextDarkEmerald,
    tertiary = PrismCyanTop,
    onTertiary = BgRoyalBottom,
    background = BgRoyalBottom,
    onBackground = TextWhite,
    surface = ModalBottom,
    onSurface = TextWhite,
    surfaceVariant = BoardWell,
    onSurfaceVariant = TextSoft,
    outline = BoardFrameRim,
    error = PrismRuby,
    onError = TextWhite,
)

@Composable
fun PrismPopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PrismPopColorScheme,
        typography = AppTypography,
        content = content,
    )
}
