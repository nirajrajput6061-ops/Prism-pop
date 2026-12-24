package com.example.game

import kotlin.random.Random

/**
 * Pure, allocation-conscious rules engine for PrismPop! so gameplay math can be shared cleanly
 * between the ViewModel and fast JVM unit tests.
 */
object GameEngine {

    const val BOARD_SIZE = GameUiState.BOARD_SIZE
    const val BLITZ_MAX_SECONDS = 120
    const val COMBO_GRACE_NON_CLEAR_MOVES = 3
    const val PRISM_CLEAR_BONUS = 500
    const val MAX_SURGE_MULTIPLIER = 5

    fun emptyBoard(): List<List<CrystalColor?>> =
        List(BOARD_SIZE) { List(BOARD_SIZE) { null } }

    fun generateSurgeSeedBoard(): List<List<CrystalColor?>> {
        val board = Array(BOARD_SIZE) { Array<CrystalColor?>(BOARD_SIZE) { null } }
        val colors = CrystalColor.entries
        val seedCoords = listOf(
            1 to 2, 1 to 3, 1 to 4, 1 to 5,
            2 to 1, 2 to 6,
            3 to 1, 3 to 3, 3 to 4, 3 to 6,
            4 to 1, 4 to 3, 4 to 4, 4 to 6,
            5 to 1, 5 to 6,
            6 to 2, 6 to 3, 6 to 4, 6 to 5,
        )
        seedCoords.forEachIndexed { idx, (r, c) ->
            board[r][c] = colors[(idx / 2) % colors.size]
        }
        return board.map { it.toList() }
    }

    fun canPlace(
        board: List<List<CrystalColor?>>,
        shape: BlockShape,
        anchorRow: Int,
        anchorCol: Int,
    ): Boolean {
        for (i in shape.cells.indices) {
            val cell = shape.cells[i]
            val r = anchorRow + cell.row
            val c = anchorCol + cell.col
            if (r < 0 || r >= BOARD_SIZE || c < 0 || c >= BOARD_SIZE) return false
            if (board[r][c] != null) return false
        }
        return true
    }

    fun canPieceFitAnywhere(
        board: List<List<CrystalColor?>>,
        shape: BlockShape,
    ): Boolean {
        val maxR = BOARD_SIZE - shape.rows
        val maxC = BOARD_SIZE - shape.cols
        for (r in 0..maxR) {
            for (c in 0..maxC) {
                if (canPlace(board, shape, r, c)) return true
            }
        }
        return false
    }

    fun previewClearingLines(
        board: List<List<CrystalColor?>>,
        shape: BlockShape,
        anchorRow: Int,
        anchorCol: Int,
    ): Pair<Set<Int>, Set<Int>> {
        if (!canPlace(board, shape, anchorRow, anchorCol)) {
            return emptySet<Int>() to emptySet()
        }
        // Check rows & cols directly without allocating a temporary 8x8 matrix
        val rows = HashSet<Int>(4)
        val cols = HashSet<Int>(4)
        for (r in 0 until BOARD_SIZE) {
            var full = true
            for (c in 0 until BOARD_SIZE) {
                if (board[r][c] == null && !shapeContains(shape, anchorRow, anchorCol, r, c)) {
                    full = false
                    break
                }
            }
            if (full) rows.add(r)
        }
        for (c in 0 until BOARD_SIZE) {
            var full = true
            for (r in 0 until BOARD_SIZE) {
                if (board[r][c] == null && !shapeContains(shape, anchorRow, anchorCol, r, c)) {
                    full = false
                    break
                }
            }
            if (full) cols.add(c)
        }
        return rows to cols
    }

    private fun shapeContains(
        shape: BlockShape,
        anchorRow: Int,
        anchorCol: Int,
        targetRow: Int,
        targetCol: Int,
    ): Boolean {
        for (i in shape.cells.indices) {
            val cell = shape.cells[i]
            if (anchorRow + cell.row == targetRow && anchorCol + cell.col == targetCol) {
                return true
            }
        }
        return false
    }

    fun refreshFitFlags(
        board: List<List<CrystalColor?>>,
        tray: List<TrayPiece?>,
    ): List<TrayPiece?> = tray.map { piece ->
        piece?.copy(canFit = canPieceFitAnywhere(board, piece.shape))
    }

    fun generateFairTray(
        board: List<List<CrystalColor?>>,
        nextUid: () -> Long,
        rng: Random = Random.Default,
    ): List<TrayPiece?> {
        repeat(10) {
            val candidates = List(3) {
                TrayPiece(
                    uid = nextUid(),
                    shape = PieceCatalog.randomShape(rng),
                    color = PieceCatalog.randomColor(rng),
                )
            }
            val checked = refreshFitFlags(board, candidates)
            if (checked.any { it?.canFit == true }) return checked
        }
        val fallback = listOf(
            TrayPiece(
                uid = nextUid(),
                shape = BlockShape("h2", listOf(GridCell(0, 0), GridCell(0, 1)), 1, 2),
                color = PieceCatalog.randomColor(rng),
            ),
            TrayPiece(
                uid = nextUid(),
                shape = BlockShape("dot", listOf(GridCell(0, 0)), 1, 1),
                color = PieceCatalog.randomColor(rng),
            ),
            TrayPiece(
                uid = nextUid(),
                shape = PieceCatalog.randomShape(rng),
                color = PieceCatalog.randomColor(rng),
            ),
        )
        return refreshFitFlags(board, fallback)
    }

    fun calculateClearPoints(
        clearedCount: Int,
        comboAfterClear: Int,
        mode: GameMode,
        surgeMultiplier: Int,
    ): Int {
        if (clearedCount <= 0) return 0
        val multiBonus = if (clearedCount > 1) (clearedCount - 1) * 75 else 0
        val comboFactor = 1.0 + (comboAfterClear - 1) * 0.25
        val modeFactor = if (mode == GameMode.SURGE) surgeMultiplier.toDouble() else 1.0
        return ((clearedCount * 100 + multiBonus) * comboFactor * modeFactor).toInt()
    }

    fun calculateBlitzTimeBonus(clearedCount: Int): Int {
        if (clearedCount <= 0) return 0
        return clearedCount * 2 + if (clearedCount >= 2) clearedCount - 1 else 0
    }

    fun advanceSurge(
        currentEnergy: Float,
        currentMultiplier: Int,
        clearedCount: Int,
        newCombo: Int,
        isPrismClear: Boolean,
    ): Pair<Float, Int> {
        var energy = currentEnergy
        var mult = currentMultiplier
        if (clearedCount > 0) {
            val gain = 0.42f * clearedCount +
                (if (newCombo >= 2) 0.16f else 0f) +
                (if (isPrismClear) 0.65f else 0f)
            energy += gain
            while (energy >= 1f && mult < MAX_SURGE_MULTIPLIER) {
                energy -= 1f
                mult += 1
            }
            energy = if (mult >= MAX_SURGE_MULTIPLIER) energy.coerceAtMost(1f) else energy.coerceIn(0f, 0.99f)
        } else {
            energy -= 0.14f
            if (energy < 0f && mult > 1) {
                mult -= 1
                energy = 0.72f
            } else {
                energy = energy.coerceAtLeast(0f)
            }
        }
        return energy to mult
    }

    fun buildPraiseEvent(
        id: Long,
        lines: Int,
        combo: Int,
        points: Int,
        isPrismClear: Boolean,
    ): PraiseEvent? {
        if (isPrismClear) {
            return PraiseEvent(
                id = id,
                title = "PRISM CLEAR!",
                subtitle = "+$PRISM_CLEAR_BONUS PERFECT BOARD",
            )
        }
        val title = when {
            lines >= 4 || combo >= 5 -> "AMAZING!"
            lines == 3 || combo == 4 -> "EXCELLENT!"
            lines == 2 || combo == 3 -> "GREAT!"
            combo == 2 -> "GOOD!"
            else -> return null
        }
        val subtitle = when {
            lines >= 2 && combo >= 2 -> "$lines LINES · ×$combo COMBO"
            lines >= 2 -> "$lines LINES · +$points"
            else -> "COMBO ×$combo · +$points"
        }
        return PraiseEvent(id = id, title = title, subtitle = subtitle)
    }
}
