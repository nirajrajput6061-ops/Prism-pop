package com.example.game

import androidx.compose.ui.graphics.Color

enum class AppScreen {
    LOADING,
    MENU,
    GAME,
}

enum class GameMode(val label: String, val initialSeconds: Int?) {
    BLITZ("Blitz", 90),
    CLASSIC("Classic", null),
    SURGE("Surge", null),
}

enum class ActiveModal {
    NONE,
    SETTINGS,
    RULES,
    PAUSE,
    GAME_OVER,
}

enum class CrystalColor(
    val base: Color,
    val light: Color,
    val dark: Color,
    val glow: Color,
) {
    AMBER(
        base = Color(0xFFFFB31A),
        light = Color(0xFFFFE27A),
        dark = Color(0xFFC46B00),
        glow = Color(0xFFFFD43B),
    ),
    CYAN(
        base = Color(0xFF28C5FF),
        light = Color(0xFF9BE8FF),
        dark = Color(0xFF0A6FA8),
        glow = Color(0xFF3FE0FF),
    ),
    RUBY(
        base = Color(0xFFFF4757),
        light = Color(0xFFFF9AA2),
        dark = Color(0xFFAC1B2E),
        glow = Color(0xFFFF6B81),
    ),
    EMERALD(
        base = Color(0xFF2ED573),
        light = Color(0xFF96F7BA),
        dark = Color(0xFF0D8B46),
        glow = Color(0xFF47E88B),
    ),
    AMETHYST(
        base = Color(0xFFC56CF0),
        light = Color(0xFFE7B8FF),
        dark = Color(0xFF7B2DA8),
        glow = Color(0xFFD98BFF),
    ),
}

data class GridCell(val row: Int, val col: Int)

data class BlockShape(
    val id: String,
    val cells: List<GridCell>,
    val rows: Int,
    val cols: Int,
)

data class TrayPiece(
    val uid: Long,
    val shape: BlockShape,
    val color: CrystalColor,
    val canFit: Boolean = true,
)

data class Particle(
    val id: Long,
    val x: Float, // normalized board coords [0..8]
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float, // fraction of cell size
    val rotation: Float,
    val vr: Float,
    val alpha: Float,
    val life: Float,
    val maxLife: Float,
    val color: Color,
    val shape: ParticleShape,
)

enum class ParticleShape {
    DIAMOND,
    SPARKLE,
    SQUARE,
}

data class PlacementPop(
    val row: Int,
    val col: Int,
    val color: Color,
    val progress: Float, // 0 -> 1
)

data class FloatingText(
    val id: Long,
    val text: String,
    val x: Float, // normalized board coords [0..8]
    val y: Float,
    val color: Color,
    val alpha: Float,
    val scale: Float,
    val life: Float,
    val maxLife: Float,
)

data class LineFlash(
    val isRow: Boolean,
    val index: Int,
    val progress: Float, // 0 -> 1
    val color: Color,
)

data class PraiseEvent(
    val id: Long,
    val title: String,
    val subtitle: String,
)

data class BestScores(
    val blitz: Int = 0,
    val classic: Int = 0,
    val surge: Int = 0,
) {
    fun forMode(mode: GameMode): Int = when (mode) {
        GameMode.BLITZ -> blitz
        GameMode.CLASSIC -> classic
        GameMode.SURGE -> surge
    }

    val overallBest: Int get() = maxOf(blitz, classic, surge)
}

data class SettingsState(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
)

data class GameUiState(
    val screen: AppScreen = AppScreen.LOADING,
    val loadingProgress: Float = 0f,
    val mode: GameMode = GameMode.CLASSIC,
    val board: List<List<CrystalColor?>> = List(BOARD_SIZE) { List(BOARD_SIZE) { null } },
    val tray: List<TrayPiece?> = listOf(null, null, null),
    val score: Int = 0,
    val scoreBumpToken: Int = 0,
    val linesCleared: Int = 0,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val nonClearMoves: Int = 0,
    val timeRemaining: Int = 90,
    val surgeEnergy: Float = 0f, // 0..1 within current tier
    val surgeMultiplier: Int = 1, // 1..5
    val isNewBest: Boolean = false,
    val isTimeUp: Boolean = false,
    val bestScores: BestScores = BestScores(),
    val settings: SettingsState = SettingsState(),
    val activeModal: ActiveModal = ActiveModal.NONE,
    val particles: List<Particle> = emptyList(),
    val placementPops: List<PlacementPop> = emptyList(),
    val floatingTexts: List<FloatingText> = emptyList(),
    val lineFlashes: List<LineFlash> = emptyList(),
    val boardGlow: Float = 0f,
    val boardGlowColor: Color = Color(0xFF3FE0FF),
    val shakeStrength: Float = 0f,
    val praise: PraiseEvent? = null,
    val hapticPulseToken: Int = 0,
    val hapticStrong: Boolean = false,
) {
    companion object {
        const val BOARD_SIZE = 8
    }
}
