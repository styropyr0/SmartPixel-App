package com.matrix.smartpixel.data

import kotlin.math.ceil
import kotlin.math.floor

class Clip(val width: Int, val height: Int, val frames: List<IntArray>, val delays: List<Int>, val shortened: Boolean = false) {
    val animated get() = frames.size > 1
    val duration get() = delays.sum()
}

enum class Fit(val label: String) { FIT("Fit"), FILL("Fill"), STRETCH("Stretch") }

data class Placement(val fit: Fit = Fit.FILL, val zoom: Float = 1f, val x: Float = 0.5f, val y: Float = 0.5f) {
    fun window(clipW: Int, clipH: Int, w: Int, h: Int): FloatArray {
        if (fit == Fit.STRETCH) return floatArrayOf(0f, 0f, clipW.toFloat(), clipH.toFloat())
        val across = clipW.toFloat() / w
        val down = clipH.toFloat() / h
        if (fit == Fit.FIT) {
            val scale = maxOf(across, down)
            return floatArrayOf((clipW - w * scale) / 2, (clipH - h * scale) / 2, w * scale, h * scale)
        }
        val scale = minOf(across, down) / zoom
        return floatArrayOf((clipW - w * scale) * x, (clipH - h * scale) * y, w * scale, h * scale)
    }

    fun dragged(dx: Float, dy: Float, clipW: Int, clipH: Int, w: Int, h: Int): Placement {
        val (_, _, ww, wh) = window(clipW, clipH, w, h)
        val roomX = clipW - ww
        val roomY = clipH - wh
        return copy(
            x = if (roomX > 0.01f) (x - dx * ww / roomX).coerceIn(0f, 1f) else x,
            y = if (roomY > 0.01f) (y - dy * wh / roomY).coerceIn(0f, 1f) else y
        )
    }
}

fun Clip.render(frame: Int, w: Int, h: Int, placement: Placement, background: Int): IntArray {
    val src = frames[frame]
    val (left, top, ww, wh) = placement.window(width, height, w, h)
    val stepX = ww / w
    val stepY = wh / h
    val out = IntArray(w * h)
    for (py in 0 until h) for (px in 0 until w) {
        val x0 = left + px * stepX
        val x1 = x0 + stepX
        val y0 = top + py * stepY
        val y1 = y0 + stepY
        var r = 0f
        var g = 0f
        var b = 0f
        var covered = 0f
        for (sy in floor(y0).toInt().coerceAtLeast(0) until ceil(y1).toInt().coerceAtMost(height)) {
            val tall = minOf(y1, sy + 1f) - maxOf(y0, sy.toFloat())
            for (sx in floor(x0).toInt().coerceAtLeast(0) until ceil(x1).toInt().coerceAtMost(width)) {
                val c = src[sy * width + sx]
                val weight = tall * (minOf(x1, sx + 1f) - maxOf(x0, sx.toFloat())) * (c ushr 24) / 255f
                if (weight <= 0f) continue
                r += c.redPart * weight
                g += c.greenPart * weight
                b += c.bluePart * weight
                covered += weight
            }
        }
        val area = stepX * stepY
        val rest = (area - covered).coerceAtLeast(0f)
        fun mean(sum: Float, back: Int) = ((sum + back * rest) / area + 0.5f).toInt().coerceIn(0, 255)
        out[py * w + px] = rgb(mean(r, background.redPart), mean(g, background.greenPart), mean(b, background.bluePart))
    }
    return out
}
