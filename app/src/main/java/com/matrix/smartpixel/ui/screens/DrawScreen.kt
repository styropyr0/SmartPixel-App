package com.matrix.smartpixel.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.data.lightness
import com.matrix.smartpixel.data.shade
import com.matrix.smartpixel.net.Param
import com.matrix.smartpixel.ui.Controller
import com.matrix.smartpixel.ui.components.ColorPopup
import com.matrix.smartpixel.ui.components.DrawTool
import com.matrix.smartpixel.ui.components.StripAction
import com.matrix.smartpixel.ui.components.StripItem
import com.matrix.smartpixel.ui.components.StripStepper
import com.matrix.smartpixel.ui.components.DrawStripMinHeight
import com.matrix.smartpixel.ui.components.DrawStripWidth
import com.matrix.smartpixel.ui.components.DrawToolStrip
import com.matrix.smartpixel.ui.components.ImportPopup
import com.matrix.smartpixel.ui.components.IosAlert
import com.matrix.smartpixel.ui.components.IosPage
import com.matrix.smartpixel.ui.components.PixelGrid
import com.matrix.smartpixel.ui.components.Section
import com.matrix.smartpixel.ui.components.actionsRow
import com.matrix.smartpixel.ui.components.buttonRow
import com.matrix.smartpixel.ui.components.colorRow
import com.matrix.smartpixel.ui.components.sliderRow
import com.matrix.smartpixel.ui.components.switchRow
import com.matrix.smartpixel.ui.theme.Bad
import com.matrix.smartpixel.ui.theme.Sym

private val TOOLS = listOf(
    DrawTool("Pen", Sym.PENCIL_SIMPLE),
    DrawTool("Eraser", Sym.ERASER),
    DrawTool("Fill", Sym.PAINT_BUCKET),
    DrawTool("Pick", Sym.EYEDROPPER),
    DrawTool("Line", Sym.LINE_SEGMENT),
    DrawTool("Rectangle", Sym.SQUARE),
    DrawTool("Ellipse", Sym.CIRCLE)
)

private val GRID_GAP = 12.dp

private val SYMMETRIES = listOf("off", "left to right", "top to bottom", "both")

private const val PEN = 0
private const val ERASER = 1
private const val FILL = 2
private const val PICK = 3
/** Line, rectangle and ellipse are the last three tools, in that order. */
private const val LINE = 4

@Composable
fun DrawScreen(c: Controller) {
    val paint = c.paint
    var tool by remember { mutableIntStateOf(PEN) }
    var color by rememberSaveable { mutableIntStateOf(0xFF3B30) }
    var pickingColor by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    // What to do once the person agrees to stop the animation that is playing on the grid. Null for a stroke, which has to be drawn again.
    var afterStop by remember { mutableStateOf<(() -> Unit)?>(null) }
    var askStop by remember { mutableStateOf(false) }
    var anchor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var touched by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { c.openClip(it) } }
    // The grid stays in view while the rest scrolls, so keep it to about a third of the screen.
    val gridSide = (LocalConfiguration.current.screenHeightDp * 0.34f).coerceIn(200f, 340f).dp

    if (c.importing) ImportPopup(c.clip, c.clipProgress, paint.width, paint.height, paint.background, { paint.checkpoint(); c.useClip(it) }, c::cancelImport)
    if (pickingColor) ColorPopup("Color", color, c.savedColors, { color = it }) { pickingColor = false }

    // A cancelled gesture must not leave a ghost line behind.
    LaunchedEffect(tool) { paint.clearPreview() }
    DisposableEffect(Unit) { onDispose { paint.clearPreview() } }

    /** Drawing replaces whatever is playing, so ask first. Returns true when it is fine to go ahead. */
    fun mayDraw(then: (() -> Unit)? = null): Boolean {
        if (!c.playing) return true
        afterStop = then
        askStop = true
        return false
    }

    fun begin(p: Pair<Int, Int>): Boolean {
        if (tool != PICK && !mayDraw()) return false
        touched = p
        if (tool != PICK) c.painted()
        when (tool) {
            PEN -> { paint.checkpoint(); paint.ink(p.first, p.second, color) }
            ERASER -> { paint.checkpoint(); paint.ink(p.first, p.second, paint.background) }
            FILL -> { paint.checkpoint(); paint.flood(p.first, p.second, color) }
            PICK -> color = paint.get(p.first, p.second).takeIf { it != 0 && it != paint.background } ?: color
            else -> anchor = p
        }
        return true
    }

    fun edit(change: () -> Unit) {
        fun run() {
            paint.checkpoint()
            change()
            c.painted()
        }
        if (mayDraw(::run)) run()
    }

    if (askStop) {
        IosAlert(
            "An animation is playing",
            "Drawing will stop it and show your picture on the panel instead.",
            "Stop and draw",
            onAction = { askStop = false; c.stopPlaying(); afterStop?.invoke(); afterStop = null },
            onCancel = { askStop = false; afterStop = null }
        )
    }

    if (confirmClear) {
        IosAlert(
            "Clear the picture?",
            "Every LED will be set to the background color" + (if (c.playing) " and the animation will stop." else ".") + " You can undo this.",
            "Clear",
            onAction = { confirmClear = false; c.stopPlaying(); edit { c.fillAll(paint.background) } },
            onCancel = { confirmClear = false }
        )
    }

    val oneLine = minOf(paint.width, paint.height) == 1
    val brush = StripAction("Brush size: ${paint.brush} \u00D7 ${paint.brush}", Sym.PAINT_BRUSH, badge = "${paint.brush}\u00D7", active = paint.brush > 1) { paint.brush = paint.brush % 3 + 1 }
    val level = StripStepper(
        fraction = color.lightness() / 100f, color = color,
        lessLabel = "Darker color, ${color.lightness()}%", moreLabel = "Lighter color, ${color.lightness()}%",
        lessGlyph = Sym.SUN_DIM, moreGlyph = Sym.SUN,
        onLess = { color = color.shade(-1) }, onMore = { color = color.shade(1) }
    )
    val undo = StripAction("Undo", Sym.UNDO, enabled = paint.canUndo) { fun go() { paint.undo(); c.painted() }; if (mayDraw(::go)) go() }
    val redo = StripAction("Redo", Sym.REDO, enabled = paint.canRedo) { fun go() { paint.redo(); c.painted() }; if (mayDraw(::go)) go() }
    val symmetry = StripAction("Symmetry: ${SYMMETRIES[paint.symmetry]}", Sym.BUTTERFLY, active = paint.symmetry != 0) { paint.symmetry = (paint.symmetry + 1) % 4 }
    val invert = StripAction("Invert picture colors", Sym.CONTRAST) { edit { paint.recolor { it xor 0xFFFFFF } } }
    val rotate = StripAction("Rotate 90\u00B0", Sym.ARROWS_CLOCKWISE) { edit { paint.rotate() } }
    // On a single line of LEDs there is only one way to flip: along the line.
    val flip = StripAction("Flip", Sym.FLIP_HORIZONTAL) { edit { paint.flip(if (oneLine) !(paint.height > 1) else true) } }
    val import = StripAction("Import picture", Sym.IMAGE) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
    val clear = StripAction("Clear", Sym.TRASH, tint = Bad) { confirmClear = true }
    // Each list is one rounded group; the color well leads the first.
    val stripGroups = listOf<List<StripItem>>(
        listOf(brush, level),
        listOf(undo, redo),
        listOf(symmetry, invert) + (if (paint.width == paint.height) listOf(rotate) else emptyList()) + flip,
        listOf(import, clear)
    )

    IosPage(
        title = "Draw",
        pinned = {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val side = minOf(maxWidth - DrawStripWidth - GRID_GAP, gridSide)
                val strip = if (minOf(paint.width, paint.height) == 1) DrawStripMinHeight else maxOf(DrawStripMinHeight, side)
                Row(horizontalArrangement = Arrangement.spacedBy(GRID_GAP), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        PixelGrid(
                            paint,
                            onTap = { p ->
                                if (begin(p) && tool >= LINE) {
                                    paint.checkpoint()
                                    paint.set(p.first, p.second, color)
                                }
                            },
                            onStart = { begin(it) },
                            onMove = { a, b, joined ->
                                if (c.playing) return@PixelGrid
                                touched = b
                                if (tool == PEN || tool == ERASER) {
                                    val ink = if (tool == PEN) color else paint.background
                                    if (joined) paint.inkLine(a.first, a.second, b.first, b.second, ink) else paint.ink(b.first, b.second, ink)
                                } else if (tool >= LINE) {
                                    anchor?.let { paint.previewShape(tool - LINE, it.first, it.second, b.first, b.second, color) }
                                }
                            },
                            onEnd = { a, b ->
                                if (tool >= LINE && !c.playing) {
                                    paint.clearPreview()
                                    paint.checkpoint()
                                    paint.drawShape(tool - LINE, a.first, a.second, b.first, b.second, color)
                                }
                            },
                            maxSide = side
                        )
                    }
                    DrawToolStrip(
                        height = strip,
                        tools = TOOLS, selected = tool, onSelect = { tool = it },
                        color = color, onColor = { pickingColor = true },
                        groups = stripGroups
                    )
                }
                // Size and position sit in the empty margin below, so they cost no height.
                Text(
                    "${paint.width} wide \u00D7 ${paint.height} high" + (touched?.let { "  \u00B7  column ${it.first + 1}, row ${it.second + 1}" } ?: ""),
                    color = Mist, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1,
                    modifier = Modifier.align(Alignment.BottomCenter).offset(y = 18.dp)
                )
            }
        }
    ) {
        if (c.playing) {
            Section(footer = "An animation is showing on the grid. Drawing stops it.") {
                buttonRow("Stop the animation", c::stopPlaying, Sym.STOP)
            }
        }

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

        Section(header = "Background", footer = "The background is everything you have not painted.") {
            colorRow("Background", paint.background, c.savedColors, { c.changeBackground(it) }, offLabel = "Off")
        }

        Section(header = "Tools", footer = "Import a picture, a GIF or a short video.") {
            actionsRow(
                Triple("Fill", Sym.PAINT_BUCKET) { edit { c.fillAll(color) } },
                Triple("Clear", Sym.TRASH) { confirmClear = true },
                Triple("Import", Sym.IMAGE) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
            )
            if (minOf(paint.width, paint.height) == 1) {
                val down = paint.height > 1
                fun move(by: Int) {
                    if (down) paint.shift(0, by) else paint.shift(by, 0)
                }
                actionsRow(
                    Triple("", Sym.ARROW_LEFT) { edit { move(-1) } },
                    Triple("Mirror", Sym.FLIP_HORIZONTAL) { edit { paint.flip(!down) } },
                    Triple("", Sym.ARROW_RIGHT) { edit { move(1) } }
                )
                return@Section
            }
            actionsRow(
                Triple("", Sym.ARROW_LEFT) { edit { paint.shift(-1, 0) } },
                Triple("", Sym.ARROW_UP) { edit { paint.shift(0, -1) } },
                Triple("", Sym.ARROW_DOWN) { edit { paint.shift(0, 1) } },
                Triple("", Sym.ARROW_RIGHT) { edit { paint.shift(1, 0) } }
            )
            actionsRow(
                Triple("Mirror", Sym.FLIP_HORIZONTAL) { edit { paint.flip(true) } },
                Triple("Flip", Sym.FLIP_VERTICAL) { edit { paint.flip(false) } }
            )
        }
    }
}
