package com.matrix.smartpixel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

class PaintModel {
    var width by mutableIntStateOf(16)
        private set
    var height by mutableIntStateOf(16)
        private set

    var version by mutableIntStateOf(0)
        private set

    var pixels = IntArray(256)
        private set

    var background by mutableIntStateOf(0)
        private set

    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    /** Pen and eraser size in LEDs, 1 to 3. */
    var brush by mutableIntStateOf(1)

    /** Bit 1 mirrors strokes left to right, bit 2 top to bottom. */
    var symmetry by mutableIntStateOf(0)

    private val undoStack = ArrayDeque<IntArray>()
    private val redoStack = ArrayDeque<IntArray>()

    /** A faint preview drawn over the picture, for example the line being dragged. Not part of the picture. */
    var ghost: IntArray? = null
        private set

    private fun syncHistory() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    private fun forgetHistory() {
        undoStack.clear()
        redoStack.clear()
        syncHistory()
    }

    /** Call before a change that should be undoable, such as the start of a stroke. */
    fun checkpoint() {
        undoStack.addLast(pixels.copyOf())
        if (undoStack.size > MAX_HISTORY) undoStack.removeFirst()
        redoStack.clear()
        syncHistory()
    }

    fun undo() {
        val before = undoStack.removeLastOrNull()?.takeIf { it.size == pixels.size } ?: return syncHistory()
        redoStack.addLast(pixels.copyOf())
        pixels = before
        syncHistory()
        touch()
    }

    fun redo() {
        val after = redoStack.removeLastOrNull()?.takeIf { it.size == pixels.size } ?: return syncHistory()
        undoStack.addLast(pixels.copyOf())
        pixels = after
        syncHistory()
        touch()
    }

    /** [kind]: 0 line, 1 rectangle, 2 ellipse. */
    fun previewShape(kind: Int, x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
        val g = IntArray(pixels.size)
        traceShape(kind, x0, y0, x1, y1) { x, y -> if (x in 0 until width && y in 0 until height) g[y * width + x] = color or LIT }
        ghost = g
        version++
    }

    fun clearPreview() {
        if (ghost == null) return
        ghost = null
        version++
    }

    fun changeBackground(color: Int) {
        if (color == background) return
        forgetHistory()
        for (i in pixels.indices) if (pixels[i] == background) pixels[i] = color
        background = color
        touch()
    }

    @Volatile
    var dirty = true

    private fun touch() {
        version++
        dirty = true
    }

    fun resize(w: Int, h: Int) {
        if (w == width && h == height) return
        forgetHistory()
        ghost = null
        val old = pixels
        val ow = width
        val oh = height
        pixels = IntArray(w * h) { background }
        for (y in 0 until minOf(h, oh)) for (x in 0 until minOf(w, ow)) pixels[y * w + x] = old[y * ow + x]
        width = w
        height = h
        touch()
    }

    fun get(x: Int, y: Int): Int = if (x in 0 until width && y in 0 until height) pixels[y * width + x] else 0

    fun set(x: Int, y: Int, color: Int) {
        if (x !in 0 until width || y !in 0 until height) return
        if (pixels[y * width + x] == color) return
        pixels[y * width + x] = color
        touch()
    }

    fun fill(color: Int) {
        pixels.fill(color)
        touch()
    }

    fun flood(x: Int, y: Int, color: Int) {
        if (x !in 0 until width || y !in 0 until height) return
        val target = pixels[y * width + x]
        if (target == color) return
        val stack = ArrayDeque<Int>()
        stack.addLast(y * width + x)
        while (stack.isNotEmpty()) {
            val i = stack.removeLast()
            if (pixels[i] != target) continue
            pixels[i] = color
            val px = i % width
            val py = i / width
            if (px > 0) stack.addLast(i - 1)
            if (px < width - 1) stack.addLast(i + 1)
            if (py > 0) stack.addLast(i - width)
            if (py < height - 1) stack.addLast(i + width)
        }
        touch()
    }

    fun line(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) = trace(x0, y0, x1, y1) { x, y -> set(x, y, color) }

    /** Draws a line, rectangle or ellipse ([kind] 0, 1, 2) between two corners. */
    fun drawShape(kind: Int, x0: Int, y0: Int, x1: Int, y1: Int, color: Int) = traceShape(kind, x0, y0, x1, y1) { x, y -> set(x, y, color) }

    /** One touch of the pen: the brush, repeated by the symmetry. */
    fun ink(x: Int, y: Int, color: Int) {
        val lo = -(brush - 1) / 2
        val hi = brush / 2
        fun block(cx: Int, cy: Int) {
            for (dy in lo..hi) for (dx in lo..hi) set(cx + dx, cy + dy, color)
        }
        val mx = width - 1 - x
        val my = height - 1 - y
        block(x, y)
        if (symmetry and 1 != 0) block(mx, y)
        if (symmetry and 2 != 0) block(x, my)
        if (symmetry == 3) block(mx, my)
    }

    fun inkLine(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) = trace(x0, y0, x1, y1) { x, y -> ink(x, y, color) }

    /** Changes the color of every lit LED. The background and unlit LEDs are left alone. */
    fun recolor(change: (Int) -> Int) {
        for (i in pixels.indices) {
            val v = pixels[i]
            if (v != 0 && v != background) pixels[i] = change(v) and 0xFFFFFF
        }
        touch()
    }

    /** Turns a square picture a quarter turn clockwise. Returns false when the grid is not square. */
    fun rotate(): Boolean {
        if (width != height) return false
        val n = width
        val out = IntArray(pixels.size)
        for (y in 0 until n) for (x in 0 until n) out[x * n + (n - 1 - y)] = pixels[y * n + x]
        pixels = out
        touch()
        return true
    }

    private inline fun traceShape(kind: Int, x0: Int, y0: Int, x1: Int, y1: Int, plot: (Int, Int) -> Unit) {
        when (kind) {
            1 -> {
                trace(x0, y0, x1, y0, plot)
                trace(x1, y0, x1, y1, plot)
                trace(x1, y1, x0, y1, plot)
                trace(x0, y1, x0, y0, plot)
            }
            2 -> {
                val rx = kotlin.math.abs(x1 - x0) / 2f
                val ry = kotlin.math.abs(y1 - y0) / 2f
                if (rx == 0f || ry == 0f) return trace(x0, y0, x1, y1, plot)
                val cx = (x0 + x1) / 2f
                val cy = (y0 + y1) / 2f
                val steps = ((rx + ry) * 8).toInt().coerceAtLeast(16)
                for (i in 0 until steps) {
                    val a = 2 * Math.PI * i / steps
                    plot((cx + rx * kotlin.math.cos(a)).roundToInt(), (cy + ry * kotlin.math.sin(a)).roundToInt())
                }
            }
            else -> trace(x0, y0, x1, y1, plot)
        }
    }

    private inline fun trace(x0: Int, y0: Int, x1: Int, y1: Int, plot: (Int, Int) -> Unit) {
        var x = x0
        var y = y0
        val dx = kotlin.math.abs(x1 - x0)
        val dy = -kotlin.math.abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx + dy
        while (true) {
            plot(x, y)
            if (x == x1 && y == y1) break
            val e2 = 2 * err
            if (e2 >= dy) {
                err += dy
                x += sx
            }
            if (e2 <= dx) {
                err += dx
                y += sy
            }
        }
    }

    fun shift(dx: Int, dy: Int) {
        val out = IntArray(pixels.size)
        for (y in 0 until height) for (x in 0 until width) {
            out[((y + dy).mod(height)) * width + (x + dx).mod(width)] = pixels[y * width + x]
        }
        pixels = out
        touch()
    }

    fun flip(horizontal: Boolean) {
        val out = IntArray(pixels.size)
        for (y in 0 until height) for (x in 0 until width) {
            val nx = if (horizontal) width - 1 - x else x
            val ny = if (horizontal) y else height - 1 - y
            out[ny * width + nx] = pixels[y * width + x]
        }
        pixels = out
        touch()
    }

    fun show(picture: IntArray) {
        if (picture.size != pixels.size) return
        pixels = picture.copyOf()
        touch()
    }

    private companion object {
        const val MAX_HISTORY = 40

        /** Marks a ghost pixel as present even when its color is black (0). */
        const val LIT = 0x01000000
    }
}
