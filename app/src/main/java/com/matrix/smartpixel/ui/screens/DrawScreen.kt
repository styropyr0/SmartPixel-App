package com.matrix.smartpixel.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.matrix.smartpixel.net.Param
import com.matrix.smartpixel.ui.Controller
import com.matrix.smartpixel.ui.components.ImportPopup
import com.matrix.smartpixel.ui.components.IosPage
import com.matrix.smartpixel.ui.components.PixelGrid
import com.matrix.smartpixel.ui.components.Section
import com.matrix.smartpixel.ui.components.actionsRow
import com.matrix.smartpixel.ui.components.buttonRow
import com.matrix.smartpixel.ui.components.colorRow
import com.matrix.smartpixel.ui.components.customRow
import com.matrix.smartpixel.ui.components.dropdownRow
import com.matrix.smartpixel.ui.components.sliderRow
import com.matrix.smartpixel.ui.components.switchRow
import com.matrix.smartpixel.ui.theme.Sym

private val TOOLS = listOf("Pen", "Eraser", "Fill", "Pick", "Line")

@Composable
fun DrawScreen(c: Controller) {
    val paint = c.paint
    var tool by remember { mutableIntStateOf(0) }
    var color by rememberSaveable { mutableIntStateOf(0xFF3B30) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { c.openClip(it) } }

    if (c.importing) ImportPopup(c.clip, c.clipProgress, paint.width, paint.height, paint.background, c::useClip, c::cancelImport)

    IosPage(title = "Draw") {
        Section(
            header = "Send to the panel",
            footer = if (c.isOnline) "Drawing shows on the panel at once and stops the animation. Switch Live off to sketch without it." else "Connect to a device first."
        ) {
            switchRow("Live", c.live, { c.streamLive(it) })
            actionsRow(
                Triple("Show once", Sym.PAPER_PLANE_TILT) { if (c.isOnline && !c.live) c.sendPictureOnce() },
                Triple("Back to effects", null) { if (c.isOnline) c.leaveStream() }
            )
            sliderRow(c.state.streamTimeout, 1..120, { c.slide(Param.STREAM_TIMEOUT, it) }, label = "Hold a shown picture for", valueText = { "$it s" })
        }

        Section {
            customRow {
                fun begin(p: Pair<Int, Int>) {
                    if (tool != 3) c.painted()
                    when (tool) {
                        0 -> paint.set(p.first, p.second, color)
                        1 -> paint.set(p.first, p.second, paint.background)
                        2 -> paint.flood(p.first, p.second, color)
                        3 -> color = paint.get(p.first, p.second).takeIf { it != 0 && it != paint.background } ?: color
                    }
                }
                PixelGrid(
                    paint,
                    onTap = { p ->
                        begin(p)
                        if (tool == 4) paint.set(p.first, p.second, color)
                    },
                    onStart = ::begin,
                    onMove = { a, b, joined ->
                        if (tool <= 1) {
                            val ink = if (tool == 0) color else paint.background
                            if (joined) paint.line(a.first, a.second, b.first, b.second, ink) else paint.set(b.first, b.second, ink)
                        }
                    },
                    onEnd = { a, b -> if (tool == 4) paint.line(a.first, a.second, b.first, b.second, color) }
                )
            }
            if (c.playing) buttonRow("Stop the animation", c::stopPlaying, Sym.STOP)
            dropdownRow("Tool", TOOLS, tool) { tool = it }
        }

        Section(header = "Colors", footer = "The background is everything you have not painted.") {
            colorRow("Color", color, c.savedColors, { color = it })
            colorRow("Background", paint.background, c.savedColors, { c.changeBackground(it) }, offLabel = "Off")
        }

        Section(header = "Tools", footer = "Import a picture, a GIF or a short video.") {
            actionsRow(
                Triple("Fill", Sym.PAINT_BUCKET) { c.fillAll(color) },
                Triple("Clear", Sym.TRASH) { c.fillAll(paint.background) },
                Triple("Import", Sym.IMAGE) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
            )
            if (minOf(paint.width, paint.height) == 1) {
                val down = paint.height > 1
                fun move(by: Int) {
                    if (down) paint.shift(0, by) else paint.shift(by, 0)
                    c.painted()
                }
                actionsRow(
                    Triple("", Sym.ARROW_LEFT) { move(-1) },
                    Triple("Mirror", Sym.FLIP_HORIZONTAL) { paint.flip(!down); c.painted() },
                    Triple("", Sym.ARROW_RIGHT) { move(1) }
                )
                return@Section
            }
            actionsRow(
                Triple("", Sym.ARROW_LEFT) { paint.shift(-1, 0); c.painted() },
                Triple("", Sym.ARROW_UP) { paint.shift(0, -1); c.painted() },
                Triple("", Sym.ARROW_DOWN) { paint.shift(0, 1); c.painted() },
                Triple("", Sym.ARROW_RIGHT) { paint.shift(1, 0); c.painted() }
            )
            actionsRow(
                Triple("Mirror", Sym.FLIP_HORIZONTAL) { paint.flip(true); c.painted() },
                Triple("Flip", Sym.FLIP_VERTICAL) { paint.flip(false); c.painted() }
            )
        }
    }
}
