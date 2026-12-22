package com.matrix.smartpixel.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.matrix.smartpixel.ui.PaintModel
import kotlin.math.ceil

private val Unlit = Color(0xFF1C1C1E)

private val DetailedCell = 5.dp

private const val REACH = 28f

private const val STRIP_MARGIN = 20f

@Composable
fun PixelGrid(
    paint: PaintModel,
    onTap: (Pair<Int, Int>) -> Unit,
    onStart: (Pair<Int, Int>) -> Unit,
    onMove: (from: Pair<Int, Int>, to: Pair<Int, Int>, joined: Boolean) -> Unit,
    onEnd: (from: Pair<Int, Int>, to: Pair<Int, Int>) -> Unit
) {
    val tap by rememberUpdatedState(onTap)
    val start by rememberUpdatedState(onStart)
    val move by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)

    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val side = maxWidth.value
        val fit = remember(paint.width, paint.height, side) { GridFit.of(paint.width, paint.height, side, side) }
        val density = LocalDensity.current.density
        val high = if (fit.isStrip) fit.height + 2 * STRIP_MARGIN else side
        val dots = remember(fit) { if (fit.cellHeight < DetailedCell.value) DotPicture(fit) else null }

        Box(
            Modifier
                .size(side.dp, high.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .pointerInput(fit) {
                    fun ledAt(o: Offset) = fit.ledNear(o.x / density - (side - fit.width) / 2, o.y / density - (high - fit.height) / 2, REACH)

                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val dragged = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        val lift = if (dragged != null) null else {
                            currentEvent.changes.firstOrNull { it.id == down.id && !it.pressed && !it.isConsumed } ?: return@awaitEachGesture
                        }
                        if (lift != null && (lift.position - down.position).getDistance() < viewConfiguration.touchSlop) {
                            ledAt(down.position)?.let { tap(it) }
                            return@awaitEachGesture
                        }

                        var at = down.position
                        var first = ledAt(at)
                        var last = first
                        first?.let { start(it) }

                        fun goTo(position: Offset) {
                            val from = at
                            at = position
                            val led = ledAt(at)
                            val before = last
                            if (led != null && before != null && fit.bandOf(led.first, led.second) == fit.bandOf(before.first, before.second)) {
                                if (led != before) move(before, led, true)
                                last = led
                                return
                            }
                            val way = at - from
                            val steps = ceil(way.getDistance() / density / fit.cell * 2).toInt().coerceIn(1, 4000)
                            for (i in 1..steps) {
                                val next = ledAt(from + way * (i / steps.toFloat())) ?: continue
                                val previous = last
                                if (previous == null) {
                                    first = next
                                    start(next)
                                } else if (next != previous) {
                                    move(previous, next, false)
                                }
                                last = next
                            }
                        }

                        fun follow(change: PointerInputChange) {
                            change.historical.forEach { goTo(it.position) }
                            goTo(change.position)
                            change.consume()
                        }
                        var lifted = true
                        if (dragged != null) {
                            follow(dragged)
                            lifted = drag(dragged.id) { follow(it) }
                            if (lifted) currentEvent.changes.firstOrNull { it.id == dragged.id }?.let { follow(it) }
                        } else if (lift != null) {
                            follow(lift)
                        }
                        val a = first
                        val b = last
                        if (lifted && a != null && b != null) end(a, b)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(fit.width.dp, fit.height.dp)) {
                paint.version
                val pixels = paint.pixels
                if (pixels.size != fit.gridWidth * fit.gridHeight) return@Canvas
                if (dots != null) dots.draw(this, pixels) else drawCells(fit, pixels)
            }
        }
    }
}

@Composable
fun PixelPreview(width: Int, height: Int, pixels: IntArray, modifier: Modifier = Modifier, tight: Boolean = false) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val side = maxWidth.value
        val fit = remember(width, height, side) { GridFit.of(width, height, side, side) }
        val dots = remember(fit) { if (fit.cellHeight < DetailedCell.value) DotPicture(fit) else null }
        Box(
            Modifier.size(side.dp, (if (fit.isStrip || tight) fit.height + 2 * STRIP_MARGIN else side).coerceAtMost(side).dp).clip(RoundedCornerShape(8.dp)).background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier.size(fit.width.dp, fit.height.dp)) { if (dots != null) dots.draw(this, pixels) else drawCells(fit, pixels) }
        }
    }
}

private fun DrawScope.drawCells(fit: GridFit, pixels: IntArray) {
    val cell = size.width / fit.columns
    val high = size.height / fit.rows
    val gap = (cell * 0.12f).coerceAtLeast(1f)
    val box = Size(cell - gap, high - gap)
    val corner = CornerRadius(cell * 0.22f)
    for (y in 0 until fit.gridHeight) for (x in 0 until fit.gridWidth) {
        val v = pixels[y * fit.gridWidth + x]
        drawRoundRect(
            if (v == 0) Unlit else v.toColor(),
            Offset(fit.columnOf(x, y) * cell + gap / 2, fit.rowOf(x, y) * high + gap / 2),
            box,
            corner
        )
    }
}

private class DotPicture(private val fit: GridFit) {
    private val bitmap = createBitmap(fit.columns, fit.rows)
    private val image = bitmap.asImageBitmap()
    private val argb = IntArray(fit.columns * fit.rows)

    fun draw(scope: DrawScope, pixels: IntArray) {
        argb.fill(Color.Black.toArgb())
        val unlit = Unlit.toArgb()
        for (y in 0 until fit.gridHeight) for (x in 0 until fit.gridWidth) {
            val v = pixels[y * fit.gridWidth + x]
            argb[fit.rowOf(x, y) * fit.columns + fit.columnOf(x, y)] = if (v == 0) unlit else v or (0xFF shl 24)
        }
        bitmap.setPixels(argb, 0, fit.columns, 0, 0, fit.columns, fit.rows)
        scope.drawImage(image, dstSize = IntSize(scope.size.width.toInt(), scope.size.height.toInt()), filterQuality = FilterQuality.None)
    }
}
