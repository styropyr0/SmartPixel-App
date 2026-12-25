package com.matrix.smartpixel

import com.matrix.smartpixel.ui.PaintModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaintModelTest {
    private fun model(w: Int = 8, h: Int = 8) = PaintModel().apply { resize(w, h) }

    private fun PaintModel.lit() = pixels.indices.filter { pixels[it] != 0 }

    @Test
    fun brushPaintsABlock() {
        val m = model()
        m.brush = 2
        m.ink(3, 3, 0xFF0000)
        assertEquals(listOf(3 * 8 + 3, 3 * 8 + 4, 4 * 8 + 3, 4 * 8 + 4), m.lit())
    }

    @Test
    fun symmetryRepeatsTheStroke() {
        val m = model()
        m.symmetry = 3
        m.ink(1, 2, 0x00FF00)
        assertEquals(setOf(2 * 8 + 1, 2 * 8 + 6, 5 * 8 + 1, 5 * 8 + 6), m.lit().toSet())
    }

    @Test
    fun rectangleIsHollow() {
        val m = model()
        m.drawShape(1, 1, 1, 5, 4, 0x0000FF)
        assertTrue(m.get(1, 1) != 0 && m.get(5, 4) != 0 && m.get(3, 1) != 0)
        assertEquals(0, m.get(3, 2))
    }

    @Test
    fun ellipseTouchesItsExtremes() {
        val m = model(9, 9)
        m.drawShape(2, 0, 0, 8, 8, 0xFFFFFF)
        assertTrue(m.get(4, 0) != 0 && m.get(4, 8) != 0 && m.get(0, 4) != 0 && m.get(8, 4) != 0)
        assertEquals(0, m.get(4, 4))
    }

    @Test
    fun rotateTurnsClockwiseAndNeedsASquare() {
        val m = model(4, 4)
        m.set(0, 0, 0xFF0000)
        assertTrue(m.rotate())
        assertEquals(0xFF0000, m.get(3, 0))
        assertFalse(model(4, 2).rotate())
    }

    @Test
    fun recolorLeavesUnlitAlone() {
        val m = model()
        m.set(2, 2, 0x102030)
        m.recolor { it xor 0xFFFFFF }
        assertEquals(0xEFDFCF, m.get(2, 2))
        assertEquals(1, m.lit().size)
    }

    @Test
    fun undoAndRedoRestoreThePicture() {
        val m = model()
        m.checkpoint()
        m.set(1, 1, 0xFF0000)
        assertTrue(m.canUndo)
        m.undo()
        assertEquals(0, m.get(1, 1))
        assertTrue(m.canRedo)
        m.redo()
        assertEquals(0xFF0000, m.get(1, 1))
    }

    @Test
    fun previewIsNotPartOfThePicture() {
        val m = model()
        m.previewShape(0, 0, 0, 3, 0, 0x123456)
        assertEquals(0, m.lit().size)
        assertTrue(m.ghost != null)
        m.clearPreview()
        assertEquals(null, m.ghost)
    }
}
