package com.matrix.smartpixel

import com.matrix.smartpixel.net.Layout
import com.matrix.smartpixel.ui.PanelForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelFormTest {
    @Test
    fun stripsBecomeOneLine() {
        val f = PanelForm(strip = true, count = "200")
        assertEquals(200 to 1, f.width to f.height)
        val down = f.copy(direction = 2)
        assertEquals(1 to 200, down.width to down.height)
        assertTrue(down.fits)
        assertFalse(f.copy(count = "").fits)
    }

    @Test
    fun whatTheBoardReportsIsReadBack() {
        for (d in 0..3) {
            val f = PanelForm(strip = true, count = "60", direction = d)
            assertEquals(f, PanelForm.from(f.width, f.height, f.layout))
        }
        val grid = PanelForm(strip = false, columns = "16", rows = "8", start = 3, columnMajor = true, zigzag = false)
        assertEquals(grid, PanelForm.from(16, 8, grid.layout))
    }

    @Test
    fun theOldWiringOfAStripIsRecognized() {
        val f = PanelForm.from(1, 200, Layout.make(0, columnMajor = false, zigzag = true))
        assertTrue(f.strip)
        assertEquals("200", f.count)
        assertEquals(2, f.direction)
    }
}
