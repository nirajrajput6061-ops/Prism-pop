package com.example.game

import kotlin.random.Random

object PieceCatalog {

    private data class WeightedShape(val shape: BlockShape, val weight: Int)

    private fun shape(id: String, vararg coords: Pair<Int, Int>): BlockShape {
        val cells = coords.map { GridCell(it.first, it.second) }
        val maxRow = (cells.maxOfOrNull { it.row } ?: 0) + 1
        val maxCol = (cells.maxOfOrNull { it.col } ?: 0) + 1
        return BlockShape(id = id, cells = cells, rows = maxRow, cols = maxCol)
    }

    private val catalog: List<WeightedShape> = listOf(
        // Singles & small bars
        WeightedShape(shape("dot", 0 to 0), 8),
        WeightedShape(shape("h2", 0 to 0, 0 to 1), 10),
        WeightedShape(shape("v2", 0 to 0, 1 to 0), 10),
        WeightedShape(shape("h3", 0 to 0, 0 to 1, 0 to 2), 12),
        WeightedShape(shape("v3", 0 to 0, 1 to 0, 2 to 0), 12),
        WeightedShape(shape("h4", 0 to 0, 0 to 1, 0 to 2, 0 to 3), 8),
        WeightedShape(shape("v4", 0 to 0, 1 to 0, 2 to 0, 3 to 0), 8),
        WeightedShape(shape("h5", 0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4), 5),
        WeightedShape(shape("v5", 0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0), 5),

        // Squares
        WeightedShape(shape("sq2", 0 to 0, 0 to 1, 1 to 0, 1 to 1), 14),
        WeightedShape(
            shape(
                "sq3",
                0 to 0, 0 to 1, 0 to 2,
                1 to 0, 1 to 1, 1 to 2,
                2 to 0, 2 to 1, 2 to 2,
            ),
            4,
        ),

        // Small corners (3-cell L)
        WeightedShape(shape("c3_tl", 0 to 0, 0 to 1, 1 to 0), 9),
        WeightedShape(shape("c3_tr", 0 to 0, 0 to 1, 1 to 1), 9),
        WeightedShape(shape("c3_bl", 0 to 0, 1 to 0, 1 to 1), 9),
        WeightedShape(shape("c3_br", 0 to 1, 1 to 0, 1 to 1), 9),

        // Big corners (5-cell L)
        WeightedShape(shape("c5_tl", 0 to 0, 0 to 1, 0 to 2, 1 to 0, 2 to 0), 5),
        WeightedShape(shape("c5_tr", 0 to 0, 0 to 1, 0 to 2, 1 to 2, 2 to 2), 5),
        WeightedShape(shape("c5_bl", 0 to 0, 1 to 0, 2 to 0, 2 to 1, 2 to 2), 5),
        WeightedShape(shape("c5_br", 0 to 2, 1 to 2, 2 to 0, 2 to 1, 2 to 2), 5),

        // Standard L / J
        WeightedShape(shape("l_a", 0 to 0, 1 to 0, 2 to 0, 2 to 1), 7),
        WeightedShape(shape("l_b", 0 to 1, 1 to 1, 2 to 0, 2 to 1), 7),
        WeightedShape(shape("l_c", 0 to 0, 0 to 1, 0 to 2, 1 to 0), 7),
        WeightedShape(shape("l_d", 0 to 0, 0 to 1, 0 to 2, 1 to 2), 7),

        // T shapes
        WeightedShape(shape("t_down", 0 to 0, 0 to 1, 0 to 2, 1 to 1), 8),
        WeightedShape(shape("t_up", 0 to 1, 1 to 0, 1 to 1, 1 to 2), 8),
        WeightedShape(shape("t_right", 0 to 0, 1 to 0, 1 to 1, 2 to 0), 7),
        WeightedShape(shape("t_left", 0 to 1, 1 to 0, 1 to 1, 2 to 1), 7),

        // S / Z shapes
        WeightedShape(shape("s_h", 0 to 1, 0 to 2, 1 to 0, 1 to 1), 6),
        WeightedShape(shape("z_h", 0 to 0, 0 to 1, 1 to 1, 1 to 2), 6),
    )

    private val totalWeight = catalog.sumOf { it.weight }

    fun randomShape(rng: Random = Random.Default): BlockShape {
        var roll = rng.nextInt(totalWeight)
        for (entry in catalog) {
            roll -= entry.weight
            if (roll < 0) return entry.shape
        }
        return catalog.first().shape
    }

    fun randomColor(rng: Random = Random.Default): CrystalColor {
        val values = CrystalColor.entries
        return values[rng.nextInt(values.size)]
    }
}
