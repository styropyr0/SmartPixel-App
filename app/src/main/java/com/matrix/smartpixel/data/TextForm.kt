package com.matrix.smartpixel.data

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.graphics.createBitmap

enum class TextFont(val label: String, private val family: String?, private val style: Int = Typeface.NORMAL) {
    CLASSIC("Classic", null),
    SANS("Sans", "sans-serif"),
    BOLD("Sans bold", "sans-serif", Typeface.BOLD),
    CONDENSED("Condensed", "sans-serif-condensed"),
    SERIF("Serif", "serif"),
    SERIF_BOLD("Serif bold", "serif", Typeface.BOLD),
    MONO("Monospace", "monospace"),
    CASUAL("Casual", "casual"),
    SCRIPT("Script", "cursive", Typeface.BOLD),
    SMALL_CAPS("Small caps", "sans-serif-smallcaps");

    val typeface: Typeface? get() = family?.let { Typeface.create(it, style) }
}

data class TextForm(
    val text: String = "HELLO",
    val color: Int = 0xFFFFFF,
    val background: Int = 0,
    val size: Int = 1,
    val speed: Int = 60,
    val loop: Boolean = true,
    val font: TextFont = TextFont.CLASSIC
) {
    fun draw(maxBytes: Int): TextImage {
        val typeface = font.typeface ?: return TextImage.classic(text, size)
        val high = 8 * size
        for (scale in 1..size) {
            val image = drawText(text, typeface, high / scale, scale)
            if (image != null && image.bits.size <= maxBytes) return image
        }
        return TextImage.classic(text, size)
    }
}

private fun drawText(text: String, typeface: Typeface, height: Int, scale: Int): TextImage? {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = 100f
    }
    val ink = Rect()
    val capital = Rect()
    paint.getTextBounds(text, 0, text.length, ink)
    paint.getTextBounds("H", 0, 1, capital)
    val top = minOf(ink.top, capital.top)
    val bottom = maxOf(ink.bottom, capital.bottom)
    if (ink.width() <= 0) return null
    val zoom = height / (bottom - top).toFloat()
    val width = (ink.width() * zoom).toInt() + 1
    if (width > 8000) return null
    val bitmap = createBitmap(width, height)
    Canvas(bitmap).apply {
        scale(zoom, zoom)
        drawText(text, -ink.left.toFloat(), -top.toFloat(), paint)
    }
    val pixels = IntArray(width * height).also { bitmap.getPixels(it, 0, width, 0, 0, width, height) }
    return TextImage.of(width, height, scale) { x, y -> pixels[y * width + x] ushr 24 >= 110 }
}
