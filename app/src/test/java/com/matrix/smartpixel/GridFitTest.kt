package com.matrix.smartpixel

import com.matrix.smartpixel.net.GridLimits
import com.matrix.smartpixel.ui.components.GridFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GridFitTest {
    private val box = 330f

    private fun fit(w: Int, h: Int) = GridFit.of(w, h, box, box)

    @Test
    fun everyGridStaysInsideTheBox() {
        for ((w, h) in listOf(1 to 1, 16 to 16, 32 to 8, 8 to 32, 1 to 200, 200 to 1, 1 to 1024, 4 to 300, 255 to 257, 1 to 32767, 32767 to 2)) {
            val f = fit(w, h)
            assertTrue("$w x $h is ${f.width} x ${f.height}", f.width <= box + 0.5f && f.height <= box + 0.5f && f.cell > 0f)
        }
    }

    @Test
    fun aStripIsOneLineUntilItsLedsGetTooSmall() {
        for (f in listOf(fit(1, 50), fit(50, 1))) assertEquals(1, f.bands)
        for (f in listOf(fit(1, 50), fit(50, 1))) assertEquals(50 to 1, f.columns to f.rows)
        assertEquals(0 to 0, fit(1, 50).ledAt(1f, 1f))
        for (f in listOf(fit(1, 130), fit(130, 1))) assertEquals(1, f.bands)
        for (f in listOf(fit(1, 200), fit(200, 1))) {
            assertEquals(2, f.bands)
            assertTrue("cell ${f.cell}", f.cell >= GridFit.MIN_BAR && f.cellHeight >= GridFit.BAR_HEIGHT)
        }
        assertTrue(fit(1, 5000).cell > 4f)
    }

    @Test
    fun smallPanelsDoNotGrowPastTheLargestCell() {
        assertEquals(GridFit.MAX_CELL, fit(2, 2).cell)
        assertEquals(GridFit.MAX_CELL, fit(3, 1).cell)
    }

    @Test
    fun aFingerBesideAStripStillFindsIt() {
        val one = fit(1, 50)
        assertEquals(0 to 10, one.ledNear(10.5f * one.cell, -20f, 28f))
        assertEquals(0 to 10, one.ledNear(10.5f * one.cell, 25f, 28f))
        assertNull(one.ledNear(10.5f * one.cell, 60f, 28f))
        val wrapped = fit(1, 200)
        for (i in 0 until 200) {
            val x = (wrapped.columnOf(0, i) + 0.5f) * wrapped.cell
            val y = (wrapped.rowOf(0, i) + 0.5f) * wrapped.cellHeight
            assertEquals(0 to i, wrapped.ledNear(x, y + wrapped.cellHeight / 2 + 2f, 28f))
        }
        assertNull(fit(4, 4).ledNear(-5f, 5f, 28f))
    }

    @Test
    fun panelsKeepTheirShape() {
        for ((w, h) in listOf(16 to 16, 32 to 8, 64 to 8, 8 to 32, 16 to 1, 4 to 300)) {
            val f = fit(w, h)
            assertEquals(1, f.bands)
            assertEquals(w, f.columns)
            assertEquals(h, f.rows)
        }
    }

    @Test
    fun everyLedHasItsOwnPlaceAndCanBeFoundAgain() {
        for ((w, h) in listOf(16 to 16, 1 to 200, 200 to 1, 1 to 199, 4 to 300, 300 to 7)) {
            val f = fit(w, h)
            val seen = HashSet<Pair<Int, Int>>()
            for (y in 0 until h) for (x in 0 until w) {
                val cx = f.columnOf(x, y)
                val cy = f.rowOf(x, y)
                assertTrue(cx in 0 until f.columns && cy in 0 until f.rows)
                assertTrue("$w x $h: $x,$y shares a place", seen.add(cx to cy))
                assertEquals(x to y, f.ledAt((cx + 0.5f) * f.cell, (cy + 0.5f) * f.cellHeight))
            }
        }
    }

    @Test
    fun touchesBesideTheLedsHitNothing() {
        val f = fit(1, 199)
        assertNull(f.ledAt(-1f, 5f))
        assertNull(f.ledAt(f.width + 1f, 5f))
        assertNull(f.ledAt(f.width - 1f, f.height - 1f))
    }

    @Test
    fun onlyWhatTheProtocolCannotAddressIsRefused() {
        assertTrue(GridLimits.fits(1, 200))
        assertTrue(GridLimits.fits(1, 5000))
        assertTrue(GridLimits.fits(255, 257))
        assertFalse(GridLimits.fits(256, 256))
        assertFalse(GridLimits.fits(1, 40000))
        assertFalse(GridLimits.fits(0, 5))
        assertFalse(GridLimits.fits(99999, 99999))
    }
}
