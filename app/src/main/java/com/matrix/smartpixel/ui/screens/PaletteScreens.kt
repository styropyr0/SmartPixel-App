package com.matrix.smartpixel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.matrix.smartpixel.data.BUILT_IN_GRADIENTS
import com.matrix.smartpixel.data.PALETTE_AUTO
import com.matrix.smartpixel.data.Stop
import com.matrix.smartpixel.data.UserPalette
import com.matrix.smartpixel.data.colorAt
import com.matrix.smartpixel.data.orderStops
import com.matrix.smartpixel.net.Param
import com.matrix.smartpixel.ui.Controller
import com.matrix.smartpixel.ui.components.IosPage
import com.matrix.smartpixel.ui.components.NavGlassTextButton
import com.matrix.smartpixel.ui.components.PaletteTile
import com.matrix.smartpixel.ui.components.Section
import com.matrix.smartpixel.ui.components.actionsRow
import com.matrix.smartpixel.ui.components.buttonRow
import com.matrix.smartpixel.ui.components.colorRow
import com.matrix.smartpixel.ui.components.customRow
import com.matrix.smartpixel.ui.components.fieldRow
import com.matrix.smartpixel.ui.components.gradientBrush
import com.matrix.smartpixel.ui.components.paletteGrid
import com.matrix.smartpixel.ui.components.sliderRow
import com.matrix.smartpixel.ui.components.toColor
import com.matrix.smartpixel.ui.theme.Accent
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PaletteSections(c: Controller, selected: Int?, onSelect: (Int) -> Unit, onEdit: ((Int) -> Unit)? = null) {
    if (c.userPalettes.isNotEmpty()) {
        Section(header = "My palettes") {
            paletteGrid(
                c.userPalettes.map { p -> PaletteTile(p.id, p.name, p.stops, onEdit?.let { edit -> { edit(p.slot) } }) },
                selected, onSelect
            )
        }
    }
    val noRoom = onEdit != null && c.info?.userPalettes == 0
    Section(
        header = "Built in",
        footer = "Auto uses the colors that suit the effect." + if (noRoom) " To make your own palettes, update the device to firmware 1.2.0." else ""
    ) {
        paletteGrid(
            listOf(PaletteTile(PALETTE_AUTO, "Auto", null)) + c.builtInPalettes.map { PaletteTile(it.id, it.name, BUILT_IN_GRADIENTS[it.name]) },
            selected, onSelect
        )
    }
}

@Composable
fun PalettesPage(c: Controller, back: () -> Unit, edit: (Int?) -> Unit) {
    val s = c.state
    val room = c.info?.userPalettes ?: 0
    IosPage(
        title = "Palette", onBack = back,
        trailing = {
            if (room > 0) NavGlassTextButton("New", {
                if (c.userPalettes.size < room) edit(null) else c.toast("The device holds $room palettes. Remove one first.")
            })
        }
    ) {
        PaletteSections(c, if (s.colors.isEmpty()) s.palette else null, { c.set(Param.PALETTE, it) }, edit)
    }
}

private val NEW_PALETTE = listOf(Stop(0, 0xFF2D55), Stop(128, 0xFF9500), Stop(255, 0x5856D6))

private fun pack(stops: List<Stop>) = IntArray(stops.size) { (stops[it].position shl 24) or stops[it].color }
private fun unpack(a: IntArray) = a.map { Stop(it ushr 24, it and 0xFFFFFF) }

@Composable
fun PaletteEditor(c: Controller, palette: UserPalette?, close: () -> Unit) {
    val maxStops = c.info?.paletteStops ?: 8
    var name by rememberSaveable { mutableStateOf(palette?.name.orEmpty()) }
    var packed by rememberSaveable { mutableStateOf(pack(palette?.stops ?: NEW_PALETTE)) }
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val stops = unpack(packed)
    val at = chosen.coerceIn(stops.indices)

    fun put(list: List<Stop>, select: Int = at) {
        packed = pack(list)
        chosen = select.coerceIn(list.indices)
    }

    fun change(i: Int, stop: Stop) = put(stops.toMutableList().also { it[i] = stop }, i)

    IosPage(
        title = if (palette == null) "New palette" else "Edit palette",
        onBack = close,
        trailing = {
            NavGlassTextButton("Save", {
                if (c.savePalette(palette?.slot, name.trim().ifEmpty { "My palette" }, orderStops(stops))) close()
            }, enabled = c.isOnline)
        }
    ) {
        Section(footer = if (stops.size < maxStops) "Tap the gradient to add a color, drag a color to move it." else "A palette has up to $maxStops colors.") {
            customRow {
                GradientEditor(
                    stops, at,
                    onSelect = { chosen = it },
                    onMove = { i, p -> change(i, stops[i].copy(position = p)) },
                    onAdd = { p -> if (stops.size < maxStops) put(stops + Stop(p, colorAt(stops, p)), stops.size) }
                )
            }
        }
        Section(header = "Selected color") {
            colorRow("Color", stops[at].color, c.savedColors, { change(at, stops[at].copy(color = it)) })
            sliderRow(stops[at].position, 0..255, { change(at, stops[at].copy(position = it)) }, label = "Position", valueText = { "${it * 100 / 255}%" })
            if (stops.size > 2) buttonRow("Remove this color", { put(stops.filterIndexed { i, _ -> i != at }, 0) }, destructive = true)
        }
        Section(header = "Name") {
            fieldRow(null, name, { t -> if (t.toByteArray().size <= 19) name = t }, placeholder = "My palette")
        }
        Section {
            actionsRow(
                Triple("Space evenly", null) {
                    val sorted = stops.sortedBy { it.position }
                    put(sorted.mapIndexed { i, s -> s.copy(position = i * 255 / sorted.lastIndex) }, sorted.indexOf(stops[at]))
                },
                Triple("Reverse", null) { put(stops.map { it.copy(position = 255 - it.position) }) }
            )
        }
        Section(header = "Start from") {
            val known = c.builtInPalettes.filter { it.name in BUILT_IN_GRADIENTS }
            paletteGrid(known.map { PaletteTile(it.id, it.name, BUILT_IN_GRADIENTS[it.name]) }, null, { id ->
                known.firstOrNull { it.id == id }?.let { put(BUILT_IN_GRADIENTS.getValue(it.name), 0) }
            })
        }
        if (palette != null) {
            Section { buttonRow("Delete palette", { c.deletePalette(palette.slot); close() }, destructive = true, enabled = c.isOnline) }
        }
    }
}

private val HandleSize = 34.dp

@Composable
private fun GradientEditor(stops: List<Stop>, selected: Int, onSelect: (Int) -> Unit, onMove: (Int, Int) -> Unit, onAdd: (Int) -> Unit) {
    val list by rememberUpdatedState(stops)
    val select by rememberUpdatedState(onSelect)
    val move by rememberUpdatedState(onMove)
    val add by rememberUpdatedState(onAdd)
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(72.dp + HandleSize)
                .semantics { contentDescription = "Gradient" }
                .pointerInput(Unit) {
                    val inset = HandleSize.toPx() / 2
                    val width = size.width - 2 * inset
                    fun position(x: Float) = ((x - inset) / width * 255).roundToInt().coerceIn(0, 255)
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val touched = position(down.position.x)
                        val reach = (28.dp.toPx() / width * 255).roundToInt()
                        val near = list.indices.minByOrNull { abs(list[it].position - touched) }?.takeIf { abs(list[it].position - touched) <= reach }
                        val index = near ?: list.size
                        if (near != null) select(near) else add(touched)
                        val off = if (near != null) list[near].position - touched else 0
                        var moved = false
                        drag(down.id) {
                            it.consume()
                            if (abs(it.position.x - down.position.x) > viewConfiguration.touchSlop / 2) moved = true
                            if (moved && index < list.size) move(index, (position(it.position.x) + off).coerceIn(0, 255))
                        }
                    }
                }
        ) {
            val track = maxWidth - HandleSize
            Box(
                Modifier.padding(horizontal = HandleSize / 2).fillMaxWidth().height(72.dp).clip(RoundedCornerShape(14.dp)).background(gradientBrush(stops))
            )
            stops.forEachIndexed { i, s ->
                val on = i == selected
                Box(
                    Modifier
                        .offset { IntOffset((track.toPx() * s.position / 255f).roundToInt(), (72.dp - HandleSize / 2).roundToPx()) }
                        .size(HandleSize)
                        .shadow(4.dp, CircleShape)
                        .background(if (on) Accent else Color.White, CircleShape)
                        .padding(3.dp)
                        .border(1.5.dp, Color.White, CircleShape)
                        .padding(1.dp)
                        .background(s.color.toColor(), CircleShape)
                )
            }
        }
    }
}
