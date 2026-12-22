package com.matrix.smartpixel.ui.components

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

class GridFit private constructor(
    val gridWidth: Int,
    val gridHeight: Int,
    val bands: Int,
    private val bandLength: Int,
    private val pitch: Int,
    val columns: Int,
    val rows: Int,
    val cell: Float,
    val cellHeight: Float
) {
    private val tall = gridHeight > gridWidth
    val isStrip = minOf(gridWidth, gridHeight) == 1

    private fun along(x: Int, y: Int) = if (tall) y else x
    private fun side(x: Int, y: Int) = if (tall) x else y

    private val upright = tall && !isStrip

    val width get() = columns * cell
    val height get() = rows * cellHeight

    fun bandOf(x: Int, y: Int) = along(x, y) / bandLength

    fun columnOf(x: Int, y: Int) = if (upright) x else along(x, y) % bandLength

    fun rowOf(x: Int, y: Int) = if (upright) y else bandOf(x, y) * pitch + side(x, y)

    fun ledIn(column: Int, row: Int): Pair<Int, Int>? {
        if (column !in 0 until columns || row !in 0 until rows) return null
        val across = if (upright) column else row
        val along = across / pitch * bandLength + if (upright) row else column
        val side = across % pitch
        if (side >= minOf(gridWidth, gridHeight) || along >= maxOf(gridWidth, gridHeight)) return null
        return if (tall) side to along else along to side
    }

    fun ledAt(px: Float, py: Float): Pair<Int, Int>? = ledIn(floor(px / cell).toInt(), floor(py / cellHeight).toInt())

    fun ledNear(px: Float, py: Float, reach: Float): Pair<Int, Int>? {
        if (!isStrip) return ledAt(px, py)
        val band = ((py - cellHeight / 2) / (pitch * cellHeight)).roundToInt().coerceIn(0, bands - 1)
        val middle = (band * pitch + 0.5f) * cellHeight
        if (abs(py - middle) > maxOf(reach, cellHeight / 2)) return null
        return ledAt(px, middle)
    }

    companion object {
        const val MAX_CELL = 44f

        const val BAR_HEIGHT = 16f

        const val MIN_BAR = 2.5f

        fun of(gridWidth: Int, gridHeight: Int, boxWidth: Float, boxHeight: Float): GridFit {
            val long = maxOf(gridWidth, gridHeight)
            if (minOf(gridWidth, gridHeight) > 1) {
                val cell = minOf(boxWidth / gridWidth, boxHeight / gridHeight, MAX_CELL)
                return GridFit(gridWidth, gridHeight, 1, long, minOf(gridWidth, gridHeight), gridWidth, gridHeight, cell, cell)
            }

            val inLine = maxOf(1, (boxWidth / MIN_BAR).toInt())
            val lines = (long + inLine - 1) / inLine
            if ((2 * lines - 1) * BAR_HEIGHT <= boxHeight) {
                val length = (long + lines - 1) / lines
                val cell = minOf(boxWidth / length, MAX_CELL)
                return GridFit(gridWidth, gridHeight, lines, length, 2, length, 2 * lines - 1, cell, maxOf(cell, BAR_HEIGHT))
            }

            var best: GridFit? = null
            for (bands in 1..long) {
                val length = (long + bands - 1) / bands
                val used = (long + length - 1) / length
                val cell = minOf(boxWidth / length, boxHeight / used)
                if (best != null && cell < best.cell) break
                best = GridFit(gridWidth, gridHeight, used, length, 1, length, used, cell, cell)
            }
            return best!!
        }
    }
}
