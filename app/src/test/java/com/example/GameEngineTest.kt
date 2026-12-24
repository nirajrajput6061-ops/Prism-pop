package com.example

import com.example.game.BlockShape
import com.example.game.CrystalColor
import com.example.game.GameEngine
import com.example.game.GameMode
import com.example.game.GridCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    private val dot = BlockShape("dot", listOf(GridCell(0, 0)), 1, 1)
    private val h2 = BlockShape("h2", listOf(GridCell(0, 0), GridCell(0, 1)), 1, 2)
    private val sq2 = BlockShape(
        "sq2",
        listOf(GridCell(0, 0), GridCell(0, 1), GridCell(1, 0), GridCell(1, 1)),
        2,
        2,
    )

    @Test
    fun `canPlace validates bounds and occupied cells`() {
        val board = GameEngine.emptyBoard().map { it.toMutableList() }
        board[3][3] = CrystalColor.CYAN

        assertTrue(GameEngine.canPlace(board, sq2, 0, 0))
        assertTrue(GameEngine.canPlace(board, sq2, 6, 6))
        assertFalse(GameEngine.canPlace(board, sq2, 7, 6))
        assertFalse(GameEngine.canPlace(board, sq2, -1, 0))
        assertFalse(GameEngine.canPlace(board, sq2, 2, 2)) // overlaps (3,3)
    }

    @Test
    fun `previewClearingLines detects simultaneous row and column clears`() {
        val board = GameEngine.emptyBoard().map { it.toMutableList() }
        // Fill row 4 except col 4, and col 4 except row 4
        for (i in 0 until GameEngine.BOARD_SIZE) {
            if (i != 4) {
                board[4][i] = CrystalColor.AMBER
                board[i][4] = CrystalColor.EMERALD
            }
        }
        val (rows, cols) = GameEngine.previewClearingLines(board, dot, 4, 4)
        assertEquals(setOf(4), rows)
        assertEquals(setOf(4), cols)

        // Placing anywhere else shouldn't clear
        val (rowsMiss, colsMiss) = GameEngine.previewClearingLines(board, dot, 0, 0)
        assertTrue(rowsMiss.isEmpty())
        assertTrue(colsMiss.isEmpty())
    }

    @Test
    fun `canPieceFitAnywhere detects full and single-hole boards`() {
        val fullBoard = List(GameEngine.BOARD_SIZE) {
            List<CrystalColor?>(GameEngine.BOARD_SIZE) { CrystalColor.RUBY }
        }
        assertFalse(GameEngine.canPieceFitAnywhere(fullBoard, dot))

        val singleHole = fullBoard.map { it.toMutableList() }
        singleHole[5][2] = null
        assertTrue(GameEngine.canPieceFitAnywhere(singleHole, dot))
        assertFalse(GameEngine.canPieceFitAnywhere(singleHole, h2))
    }

    @Test
    fun `surge seed board is valid and playable`() {
        val board = GameEngine.generateSurgeSeedBoard()
        assertEquals(GameEngine.BOARD_SIZE, board.size)
        val filled = board.sumOf { row -> row.count { it != null } }
        assertTrue("Expected seeded crystal blocks", filled > 0)
        assertTrue("Expected plenty of empty cells", filled < 40)

        var uid = 1L
        val tray = GameEngine.generateFairTray(board, nextUid = { uid++ }, rng = Random(42))
        assertEquals(3, tray.size)
        assertTrue(tray.any { it?.canFit == true })
    }

    @Test
    fun `fair tray fallback provides playable dot on tight board`() {
        val tight = List(GameEngine.BOARD_SIZE) { r ->
            List<CrystalColor?>(GameEngine.BOARD_SIZE) { c ->
                if (r == 7 && c == 7) null else CrystalColor.AMETHYST
            }
        }
        var uid = 1L
        val tray = GameEngine.generateFairTray(tight, nextUid = { uid++ }, rng = Random(7))
        assertTrue(tray.any { it?.canFit == true })
    }

    @Test
    fun `scoring rewards multi-line combos and surge multiplier`() {
        val singleClassic = GameEngine.calculateClearPoints(1, 1, GameMode.CLASSIC, 1)
        val doubleClassic = GameEngine.calculateClearPoints(2, 1, GameMode.CLASSIC, 1)
        val doubleCombo3 = GameEngine.calculateClearPoints(2, 3, GameMode.CLASSIC, 1)
        val doubleSurgeX4 = GameEngine.calculateClearPoints(2, 3, GameMode.SURGE, 4)

        assertEquals(100, singleClassic)
        assertEquals(275, doubleClassic)
        assertEquals(412, doubleCombo3)
        assertEquals(1650, doubleSurgeX4)
    }

    @Test
    fun `blitz time bonus scales with simultaneous lines`() {
        assertEquals(0, GameEngine.calculateBlitzTimeBonus(0))
        assertEquals(2, GameEngine.calculateBlitzTimeBonus(1))
        assertEquals(5, GameEngine.calculateBlitzTimeBonus(2))
        assertEquals(8, GameEngine.calculateBlitzTimeBonus(3))
    }

    @Test
    fun `surge energy charges up to x5 and drains gracefully`() {
        val (e1, m1) = GameEngine.advanceSurge(0.5f, 1, clearedCount = 2, newCombo = 2, isPrismClear = false)
        assertEquals(2, m1)
        assertTrue(e1 in 0f..1f)

        val (eMax, mMax) = GameEngine.advanceSurge(0.9f, 5, clearedCount = 3, newCombo = 4, isPrismClear = true)
        assertEquals(5, mMax)
        assertEquals(1f, eMax, 0.001f)

        val (eDrain, mDrain) = GameEngine.advanceSurge(0.05f, 3, clearedCount = 0, newCombo = 0, isPrismClear = false)
        assertEquals(2, mDrain)
        assertEquals(0.72f, eDrain, 0.001f)
    }

    @Test
    fun `praise banners match milestone tiers`() {
        assertNull(GameEngine.buildPraiseEvent(1L, lines = 1, combo = 1, points = 110, isPrismClear = false))
        assertEquals("GOOD!", GameEngine.buildPraiseEvent(2L, 1, 2, 140, false)?.title)
        assertEquals("GREAT!", GameEngine.buildPraiseEvent(3L, 2, 1, 290, false)?.title)
        assertEquals("EXCELLENT!", GameEngine.buildPraiseEvent(4L, 3, 1, 470, false)?.title)
        assertEquals("AMAZING!", GameEngine.buildPraiseEvent(5L, 4, 1, 660, false)?.title)
        assertNotNull(GameEngine.buildPraiseEvent(6L, 1, 1, 610, true))
        assertEquals("PRISM CLEAR!", GameEngine.buildPraiseEvent(6L, 1, 1, 610, true)?.title)
    }
}
