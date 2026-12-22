package com.matrix.smartpixel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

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

    fun changeBackground(color: Int) {
        if (color == background) return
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

    fun line(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
        var x = x0
        var y = y0
        val dx = kotlin.math.abs(x1 - x0)
        val dy = -kotlin.math.abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx + dy
        while (true) {
            set(x, y, color)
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
}
