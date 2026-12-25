package com.matrix.smartpixel.data

import kotlin.math.roundToInt

val Int.redPart get() = this shr 16 and 255
val Int.greenPart get() = this shr 8 and 255
val Int.bluePart get() = this and 255

fun rgb(r: Int, g: Int, b: Int) = (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

fun hsvToRgb(h: Float, s: Float, v: Float): Int {
    fun part(n: Float): Int {
        val k = (n + h / 60f).mod(6f)
        return ((v - v * s * minOf(k, 4f - k).coerceIn(0f, 1f)) * 255).roundToInt()
    }
    return rgb(part(5f), part(3f), part(1f))
}

fun rgbToHsv(color: Int): FloatArray {
    val r = color.redPart / 255f
    val g = color.greenPart / 255f
    val b = color.bluePart / 255f
    val max = maxOf(r, g, b)
    val d = max - minOf(r, g, b)
    val h = when {
        d == 0f -> 0f
        max == r -> 60f * ((g - b) / d).mod(6f)
        max == g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }
    return floatArrayOf(h, if (max == 0f) 0f else d / max, max)
}

fun mix(a: Int, b: Int, t: Float) = rgb(
    (a.redPart + (b.redPart - a.redPart) * t).roundToInt(),
    (a.greenPart + (b.greenPart - a.greenPart) * t).roundToInt(),
    (a.bluePart + (b.bluePart - a.bluePart) * t).roundToInt()
)

/**
 * One step lighter ([steps] > 0) or darker ([steps] < 0), keeping the hue. A color gets brighter until it is at
 * full value, and only then paler; darker goes the other way, so the two undo each other. Grays just move along
 * their own ramp.
 */
fun Int.shade(steps: Int): Int {
    val (h, s, v) = rgbToHsv(this)
    val step = 0.1f * steps
    if (s < 0.01f) return hsvToRgb(0f, 0f, (v + step).coerceIn(0f, 1f))
    val full = v >= 0.999f
    return when {
        steps > 0 && !full -> hsvToRgb(h, s, (v + step).coerceAtMost(1f))
        steps > 0 -> hsvToRgb(h, (s - step).coerceAtLeast(0f), 1f)
        full && s < 0.999f -> hsvToRgb(h, (s - step).coerceAtMost(1f), 1f)
        else -> hsvToRgb(h, s, (v + step).coerceAtLeast(0f))
    }
}

/** How light a color is, 0 (black) to 100 (white). Pure colors are at 50. [shade] moves this value one way or the other. */
fun Int.lightness(): Int {
    val (_, s, v) = rgbToHsv(this)
    return (v * (1f - s / 2f) * 100f).roundToInt()
}

fun Int.toHex() = "%06X".format(this and 0xFFFFFF)

fun parseHex(text: String): Int? {
    val t = text.trim().removePrefix("#")
    val full = if (t.length == 3) t.map { "$it$it" }.joinToString("") else t
    return if (full.length == 6) full.toIntOrNull(16) else null
}

fun spectrumPosition(color: Int): Pair<Float, Float> {
    val (h, s, v) = rgbToHsv(color)
    return h / 360f to (if (v >= 0.999f) s / 2f else 0.5f + (1f - v) / 2f)
}

fun spectrumColor(x: Float, y: Float): Int {
    val h = (x.coerceIn(0f, 1f) * 360f).coerceAtMost(359.9f)
    val t = y.coerceIn(0f, 1f)
    return if (t < 0.5f) hsvToRgb(h, t * 2f, 1f) else hsvToRgb(h, 1f, 2f - t * 2f)
}

private val GRID_HUES = floatArrayOf(195f, 218f, 253f, 283f, 338f, 4f, 22f, 38f, 47f, 57f, 68f, 98f)

val COLOR_GRID: List<List<Int>> = listOf(List(12) { i -> (255 - i * 255 / 11).let { rgb(it, it, it) } }) + List(9) { row ->
    GRID_HUES.map { h ->
        when {
            row < 4 -> hsvToRgb(h, 1f, 0.32f + row * 0.17f)
            row == 4 -> hsvToRgb(h, 1f, 1f)
            else -> hsvToRgb(h, 1f - (row - 4) * 0.175f, 1f)
        }
    }
}

data class Stop(val position: Int, val color: Int)

fun colorAt(stops: List<Stop>, position: Int): Int {
    val s = stops.sortedBy { it.position }
    if (s.isEmpty()) return 0
    if (position <= s.first().position) return s.first().color
    for (i in 1 until s.size) {
        val b = s[i]
        if (position <= b.position) {
            val a = s[i - 1]
            return if (b.position == a.position) b.color else mix(a.color, b.color, (position - a.position) / (b.position - a.position).toFloat())
        }
    }
    return s.last().color
}

fun orderStops(stops: List<Stop>): List<Stop> {
    val p = stops.sortedBy { it.position }.map { it.position.coerceIn(0, 255) }.toIntArray()
    for (i in 1 until p.size) if (p[i] <= p[i - 1]) p[i] = p[i - 1] + 1
    for (i in p.indices.reversed()) {
        val limit = if (i == p.lastIndex) 255 else p[i + 1] - 1
        if (p[i] > limit) p[i] = limit
    }
    return stops.sortedBy { it.position }.mapIndexed { i, s -> s.copy(position = p[i]) }
}

data class UserPalette(val slot: Int, val name: String, val stops: List<Stop>) {
    val id get() = FIRST_ID + slot

    companion object {
        const val FIRST_ID = 200
    }
}

const val PALETTE_AUTO = 255

private fun gradient(vararg v: Int) = v.toList().chunked(4).map { (p, r, g, b) -> Stop(p, rgb(r, g, b)) }

val BUILT_IN_GRADIENTS: Map<String, List<Stop>> = mapOf(
    "Rainbow" to (0..6).map { Stop(it * 255 / 6, hsvToRgb(it * 60f % 360f, 1f, 1f)) },
    "Ocean" to gradient(0, 0, 0, 40, 90, 0, 70, 170, 170, 0, 180, 210, 230, 130, 240, 230, 255, 230, 255, 255),
    "Forest" to gradient(0, 5, 40, 5, 80, 30, 120, 15, 150, 110, 190, 40, 210, 200, 230, 90, 255, 255, 255, 170),
    "Lava" to gradient(0, 10, 0, 0, 70, 140, 0, 0, 140, 255, 40, 0, 200, 255, 140, 0, 255, 255, 220, 100),
    "Heat" to gradient(0, 0, 0, 0, 85, 200, 20, 0, 150, 255, 110, 0, 210, 255, 210, 40, 255, 255, 255, 255),
    "Cloud" to gradient(0, 0, 50, 200, 100, 60, 120, 255, 170, 255, 255, 255, 220, 130, 180, 255, 255, 0, 50, 200),
    "Party" to gradient(0, 85, 0, 171, 64, 255, 0, 60, 128, 255, 120, 0, 192, 255, 210, 0, 255, 85, 0, 171),
    "Sunset" to gradient(0, 20, 0, 60, 70, 150, 0, 90, 140, 255, 60, 40, 200, 255, 160, 0, 255, 255, 230, 120),
    "Ice" to gradient(0, 0, 0, 60, 90, 0, 80, 200, 180, 120, 200, 255, 255, 255, 255, 255),
    "Aurora" to gradient(0, 0, 200, 100, 85, 0, 120, 220, 170, 150, 0, 200, 255, 0, 200, 100),
    "Candy" to gradient(0, 255, 60, 160, 64, 255, 200, 230, 128, 120, 220, 255, 192, 255, 255, 150, 255, 255, 60, 160),
    "Neon" to gradient(0, 255, 0, 120, 64, 120, 0, 255, 128, 0, 200, 255, 192, 0, 255, 120, 255, 255, 0, 120),
    "Pastel" to gradient(0, 255, 170, 170, 51, 255, 230, 150, 102, 170, 255, 170, 153, 150, 220, 255, 204, 210, 170, 255, 255, 255, 170, 170),
    "Matrix" to gradient(0, 0, 0, 0, 70, 0, 70, 10, 180, 0, 255, 60, 255, 200, 255, 200),
    "Police" to gradient(0, 255, 0, 0, 128, 0, 0, 255, 255, 255, 0, 0),
    "VU" to gradient(0, 0, 255, 0, 140, 255, 255, 0, 255, 255, 0, 0)
)
