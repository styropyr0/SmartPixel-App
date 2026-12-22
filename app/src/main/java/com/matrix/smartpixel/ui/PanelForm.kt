package com.matrix.smartpixel.ui

import com.matrix.smartpixel.net.GridLimits
import com.matrix.smartpixel.net.Layout

data class PanelForm(
    val strip: Boolean = true,
    val count: String = "",
    val direction: Int = 0,
    val columns: String = "",
    val rows: String = "",
    val start: Int = 0,
    val columnMajor: Boolean = false,
    val zigzag: Boolean = true
) {
    private val vertical get() = direction >= 2
    val width get() = if (!strip) columns.toIntOrNull() ?: 0 else if (vertical) 1 else count.toIntOrNull() ?: 0
    val height get() = if (!strip) rows.toIntOrNull() ?: 0 else if (vertical) count.toIntOrNull() ?: 0 else 1
    val fits get() = GridLimits.fits(width, height)

    val layout
        get() = if (strip) Layout.make(intArrayOf(0, 1, 0, 2)[direction], vertical, false) else Layout.make(start, columnMajor, zigzag)

    companion object {
        val DIRECTIONS = listOf("Left to right", "Right to left", "Top to bottom", "Bottom to top")

        fun from(columns: Int, rows: Int, layout: Int): PanelForm {
            if (columns <= 1 && rows <= 1) return PanelForm()
            val start = layout and Layout.START_MASK
            val strip = columns == 1 || rows == 1
            return PanelForm(
                strip = strip,
                count = if (strip) maxOf(columns, rows).toString() else "",
                direction = when {
                    !strip -> 0
                    columns == 1 -> if (start and 2 != 0) 3 else 2
                    else -> start and 1
                },
                columns = if (strip) "" else columns.toString(),
                rows = if (strip) "" else rows.toString(),
                start = if (strip) 0 else start,
                columnMajor = !strip && layout and Layout.COL_MAJOR != 0,
                zigzag = strip || layout and Layout.ZIGZAG != 0
            )
        }
    }
}
