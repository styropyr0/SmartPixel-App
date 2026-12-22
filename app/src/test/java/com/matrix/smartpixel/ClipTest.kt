package com.matrix.smartpixel

import com.matrix.smartpixel.data.Clip
import com.matrix.smartpixel.data.Fit
import com.matrix.smartpixel.data.Placement
import com.matrix.smartpixel.data.TextImage
import com.matrix.smartpixel.data.gifTimes
import com.matrix.smartpixel.data.render
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipTest {
    private val red = 0xFFFF0000.toInt()
    private val blue = 0xFF0000FF.toInt()

    private val wide = Clip(8, 4, listOf(IntArray(32) { if (it % 8 < 4) red else blue }), listOf(0))

    @Test
    fun fitShowsAllOfItWithTheBackgroundAround() {
        val out = wide.render(0, 4, 4, Placement(Fit.FIT), 0x00FF00)
        for (x in 0 until 4) {
            assertEquals(0x00FF00, out[x])
            assertEquals(if (x < 2) 0xFF0000 else 0x0000FF, out[4 + x])
            assertEquals(if (x < 2) 0xFF0000 else 0x0000FF, out[8 + x])
            assertEquals(0x00FF00, out[12 + x])
        }
    }

    @Test
    fun fillCoversThePanelAndCanBeMoved() {
        val middle = wide.render(0, 4, 4, Placement(Fit.FILL), 0x00FF00)
        assertEquals(listOf(0xFF0000, 0xFF0000, 0x0000FF, 0x0000FF), middle.take(4))
        val left = Placement(Fit.FILL).dragged(1f, 0f, 8, 4, 4, 4)
        assertEquals(0f, left.x)
        assertTrue(wide.render(0, 4, 4, left, 0).all { it == 0xFF0000 })
        val right = Placement(Fit.FILL).dragged(-1f, 0f, 8, 4, 4, 4)
        assertTrue(wide.render(0, 4, 4, right, 0).all { it == 0x0000FF })
        assertEquals(0.5f, Placement(Fit.FILL).dragged(0f, 1f, 8, 4, 4, 4).y)
        assertEquals(0f, Placement(Fit.FILL, 2f).dragged(0f, 1f, 8, 4, 4, 4).y)
    }

    @Test
    fun stretchUsesAllOfItOnAnyShape() {
        val out = wide.render(0, 2, 6, Placement(Fit.STRETCH), 0x00FF00)
        assertTrue(out.indices.all { out[it] == if (it % 2 == 0) 0xFF0000 else 0x0000FF })
        assertEquals(50, wide.render(0, 1, 50, Placement(Fit.STRETCH), 0).size)
    }

    @Test
    fun clearPartsShowTheBackgroundAndSmallPicturesGrow() {
        val dot = Clip(1, 1, listOf(intArrayOf(0x80FF0000.toInt())), listOf(0))
        val out = dot.render(0, 3, 3, Placement(Fit.FILL), 0x0000FF)
        assertTrue(out.all { it == 0x80007F })
    }

    @Test
    fun textIsPackedColumnByColumn() {
        val image = TextImage.of(2, 10) { x, y -> x == 1 && (y == 0 || y == 9) }
        assertTrue(byteArrayOf(0, 0, 1, 2).contentEquals(image.bits))
        assertTrue(image[1, 9])
        assertFalse(image[0, 9])
        assertFalse(image[2, 0])
    }

    @Test
    fun theClassicFontLooksLikeOnTheBoard() {
        val i = TextImage.classic("I", 1)
        assertEquals(5, i.width)
        assertEquals("01110", (0 until 5).joinToString("") { if (i[it, 0]) "1" else "0" })
        assertEquals("00100", (0 until 5).joinToString("") { if (i[it, 3]) "1" else "0" })
        val panel = i.picture(9, 9, 5, 7)
        assertEquals(5, panel[1 * 9 + 4])
        assertEquals(7, panel[0])
        assertEquals(11 * 4, TextImage.classic("II", 2).picture(11, 4, 1, 0).size)
    }

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    private fun frame(time: Int?) =
        (if (time == null) bytes() else bytes(0x21, 0xF9, 4, 0, time, 0, 0, 0)) + bytes(0x2C, 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, 0x44, 1, 0)

    @Test
    fun gifFramesKeepTheirOwnTimes() {
        val head = "GIF89a".toByteArray() + bytes(1, 0, 1, 0, 0x80, 0, 0) + ByteArray(6)
        val loop = bytes(0x21, 0xFF, 11) + "NETSCAPE2.0".toByteArray() + bytes(3, 1, 0, 0, 0)
        val gif = head + loop + frame(7) + frame(0) + frame(25) + bytes(0x3B)
        assertEquals(listOf(70, 100, 250), gifTimes(gif))
        assertEquals(10, gif[head.size + loop.size + frame(7).size + 4].toInt())
        assertEquals(null, gifTimes(gif.copyOf(40)))
        assertEquals(null, gifTimes("PNG".toByteArray()))
    }
}
