package com.matrix.smartpixel.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.matrix.smartpixel.ui.PaintModel
import kotlin.math.ceil

private val Unlit = Color(0xFF232327)

private val PanelShape = RoundedCornerShape(18.dp)

/** Space between the panel's edge and its LEDs. */
private const val BEZEL = 10f

/** The dark glass the LEDs sit behind: a faint vertical sheen and a hairline edge. */
private fun Modifier.panel(): Modifier = this
    .clip(PanelShape)
    .background(Brush.verticalGradient(listOf(Color(0xFF111114), Color(0xFF000000))))
    .border(1.dp, Color.White.copy(alpha = 0.08f), PanelShape)

private val DetailedCell = 5.dp

private const val REACH = 28f

private const val STRIP_MARGIN = 20f

@Composable
fun PixelGrid(
    paint: PaintModel,
    onTap: (Pair<Int, Int>) -> Unit,
    onStart: (Pair<Int, Int>) -> Unit,
    onMove: (from: Pair<Int, Int>, to: Pair<Int, Int>, joined: Boolean) -> Unit,
    onEnd: (from: Pair<Int, Int>, to: Pair<Int, Int>) -> Unit,
    maxSide: Dp = Dp.Unspecified
) {
    val tap by rememberUpdatedState(onTap)
    val start by rememberUpdatedState(onStart)
    val move by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)

    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val side = if (maxSide == Dp.Unspecified) maxWidth.value else minOf(maxWidth.value, maxSide.value)
        val fit = remember(paint.width, paint.height, side) { GridFit.of(paint.width, paint.height, side - 2 * BEZEL, side - 2 * BEZEL) }
        val density = LocalDensity.current.density
        val high = if (fit.isStrip) fit.height + 2 * STRIP_MARGIN + 2 * BEZEL else side
        val dots = remember(fit) { if (fit.cellHeight < DetailedCell.value) DotPicture(fit) else null }

        Box(
            Modifier
                .size(side.dp, high.dp)
                .panel()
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
                val ghost = paint.ghost?.takeIf { it.size == pixels.size }
                if (dots != null) dots.draw(this, pixels, ghost) else drawCells(fit, pixels, ghost)
            }
        }
    }
}

@Composable
fun PixelPreview(width: Int, height: Int, pixels: IntArray, modifier: Modifier = Modifier, tight: Boolean = false, fixedHeight: Dp = Dp.Unspecified) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val side = maxWidth.value
        // With a fixed height the panel is exactly that tall and the LEDs fill what is left inside it.
        val room = if (fixedHeight == Dp.Unspecified) side else fixedHeight.value
        val fit = remember(width, height, side, room) { GridFit.of(width, height, side - 2 * BEZEL, room - 2 * BEZEL) }
        val dots = remember(fit) { if (fit.cellHeight < DetailedCell.value) DotPicture(fit) else null }
        Box(
            Modifier.size(side.dp, if (fixedHeight != Dp.Unspecified) fixedHeight else (if (fit.isStrip || tight) fit.height + 2 * STRIP_MARGIN + 2 * BEZEL else side).coerceAtMost(side).dp).panel(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier.size(fit.width.dp, fit.height.dp)) { if (dots != null) dots.draw(this, pixels) else drawCells(fit, pixels) }
        }
    }
}

/** Round LEDs: a lit one has a bright core and a soft halo, an unlit one a dim dot. */
private fun DrawScope.drawCells(fit: GridFit, pixels: IntArray, ghost: IntArray? = null) {
    val cell = size.width / fit.columns
    val high = size.height / fit.rows
    val unit = minOf(cell, high)
    val core = unit * 0.38f
    val halo = unit * 0.62f
    for (y in 0 until fit.gridHeight) for (x in 0 until fit.gridWidth) {
        val i = y * fit.gridWidth + x
        val v = pixels[i]
        val g = ghost?.get(i) ?: 0
        val at = Offset((fit.columnOf(x, y) + 0.5f) * cell, (fit.rowOf(x, y) + 0.5f) * high)
        when {
            g != 0 -> {
                val color = (g and 0xFFFFFF).toColor()
                drawCircle(color.copy(alpha = 0.18f), halo, at)
                drawCircle(color.copy(alpha = 0.75f), core, at)
                drawCircle(Color.White.copy(alpha = 0.6f), core, at, style = Stroke(unit * 0.06f))
            }
            v == 0 -> drawCircle(Unlit, core * 0.85f, at)
            else -> {
                val color = v.toColor()
                drawCircle(color.copy(alpha = 0.2f), halo, at)
                drawCircle(color, core, at)
            }
        }
    }
}

private class DotPicture(private val fit: GridFit) {
    private val bitmap = createBitmap(fit.columns, fit.rows)
    private val image = bitmap.asImageBitmap()
    private val argb = IntArray(fit.columns * fit.rows)

    fun draw(scope: DrawScope, pixels: IntArray, ghost: IntArray? = null) {
        argb.fill(Color.Black.toArgb())
        val unlit = Unlit.toArgb()
        for (y in 0 until fit.gridHeight) for (x in 0 until fit.gridWidth) {
            val g = ghost?.get(y * fit.gridWidth + x) ?: 0
            val v = if (g != 0) g and 0xFFFFFF else pixels[y * fit.gridWidth + x]
            argb[fit.rowOf(x, y) * fit.columns + fit.columnOf(x, y)] = if (v == 0) unlit else v or (0xFF shl 24)
        }
        bitmap.setPixels(argb, 0, fit.columns, 0, 0, fit.columns, fit.rows)
        scope.drawImage(image, dstSize = IntSize(scope.size.width.toInt(), scope.size.height.toInt()), filterQuality = FilterQuality.None)
    }
}
