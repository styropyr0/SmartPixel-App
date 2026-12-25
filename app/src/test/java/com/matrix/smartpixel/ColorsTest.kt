package com.matrix.smartpixel

import com.matrix.smartpixel.data.BUILT_IN_GRADIENTS
import com.matrix.smartpixel.data.COLOR_GRID
import com.matrix.smartpixel.data.Stop
import com.matrix.smartpixel.data.colorAt
import com.matrix.smartpixel.data.hsvToRgb
import com.matrix.smartpixel.data.lightness
import com.matrix.smartpixel.data.orderStops
import com.matrix.smartpixel.data.parseHex
import com.matrix.smartpixel.data.rgbToHsv
import com.matrix.smartpixel.data.shade
import com.matrix.smartpixel.data.spectrumColor
import com.matrix.smartpixel.data.spectrumPosition
import com.matrix.smartpixel.data.toHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorsTest {
    @Test
    fun hsvRoundTrips() {
        assertEquals(0xFF0000, hsvToRgb(0f, 1f, 1f))
        assertEquals(0x00FF00, hsvToRgb(120f, 1f, 1f))
        assertEquals(0x0000FF, hsvToRgb(240f, 1f, 1f))
        for (c in listOf(0xFF9500, 0x123456, 0xFFFFFF, 0, 0x808080, 0xAF52DE, 0x00C7BE)) {
            val (h, s, v) = rgbToHsv(c)
            assertEquals(c.toHex(), hsvToRgb(h, s, v).toHex())
        }
    }

    @Test
    fun hexIsRead() {
        assertEquals(0xFF9500, parseHex("#ff9500"))
        assertEquals(0xFFAA00, parseHex("fa0"))
        assertNull(parseHex("12345"))
        assertNull(parseHex("zzzzzz"))
    }

    @Test
    fun theSpectrumFindsItsColors() {
        for (c in listOf(0xFF0000, 0x00FF00, 0x800000, 0xFF8080)) {
            val (x, y) = spectrumPosition(c)
            val back = spectrumColor(x, y)
            for (shift in listOf(16, 8, 0)) assertTrue(kotlin.math.abs((c shr shift and 255) - (back shr shift and 255)) <= 2)
        }
    }

    @Test
    fun theGridHasTenRowsOfTwelve() {
        assertEquals(10, COLOR_GRID.size)
        assertTrue(COLOR_GRID.all { it.size == 12 })
        assertEquals(0xFFFFFF, COLOR_GRID[0].first())
        assertEquals(0, COLOR_GRID[0].last())
    }

    @Test
    fun gradientsMixBetweenTheirColors() {
        val g = listOf(Stop(200, 0x0000FF), Stop(100, 0xFF0000))
        assertEquals(0xFF0000, colorAt(g, 0))
        assertEquals(0x800080, colorAt(g, 150))
        assertEquals(0x0000FF, colorAt(g, 255))
    }

    @Test
    fun stopsAreSortedAndNeverShareAPosition() {
        val o = orderStops(listOf(Stop(255, 1), Stop(255, 2), Stop(0, 3), Stop(0, 4), Stop(254, 5)))
        assertEquals(5, o.size)
        assertTrue(o.zipWithNext().all { (a, b) -> a.position < b.position })
        assertTrue(o.first().position >= 0 && o.last().position <= 255)
    }

    @Test
    fun theBuiltInGradientsAreComplete() {
        assertEquals(16, BUILT_IN_GRADIENTS.size)
        assertTrue(BUILT_IN_GRADIENTS.values.all { it.first().position == 0 && it.last().position == 255 })
    }

    @Test
    fun shadeKeepsTheHueAndUndoesItself() {
        val red = 0xFF0000
        val dimmer = red.shade(-1)
        assertTrue(rgbToHsv(dimmer)[2] < 1f)
        assertEquals(rgbToHsv(red)[0], rgbToHsv(dimmer)[0], 0.5f)
        assertEquals(red.toHex(), dimmer.shade(1).toHex())
        val paler = red.shade(1)
        assertTrue(rgbToHsv(paler)[1] < 1f)
        assertEquals(red.toHex(), paler.shade(-1).toHex())
    }

    @Test
    fun shadeMovesGraysAlongTheirRampAndStopsAtTheEnds() {
        assertEquals(0xFFFFFF, 0xFFFFFF.shade(1))
        assertEquals(0, 0.shade(-1))
        val gray = 0x808080.shade(1)
        assertEquals(gray and 255, gray shr 8 and 255)
        assertTrue(gray and 255 > 0x80)
    }

    @Test
    fun lightnessRisesWithEveryLighterStep() {
        assertEquals(50, 0xFF0000.lightness())
        assertEquals(100, 0xFFFFFF.lightness())
        assertEquals(0, 0.lightness())
        var c = 0x2060C0
        repeat(12) {
            val next = c.shade(1)
            assertTrue(next.lightness() >= c.lightness())
            c = next
        }
        assertEquals(100, c.lightness())
    }
}
