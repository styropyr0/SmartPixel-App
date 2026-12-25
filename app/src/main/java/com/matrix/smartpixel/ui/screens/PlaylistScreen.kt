package com.matrix.smartpixel.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.matrix.smartpixel.data.PALETTE_AUTO
import com.matrix.smartpixel.data.PlaylistEntry
import com.matrix.smartpixel.net.Mode
import com.matrix.smartpixel.net.Param
import com.matrix.smartpixel.net.PlaylistItem
import com.matrix.smartpixel.ui.Controller
import com.matrix.smartpixel.ui.components.IosPage
import com.matrix.smartpixel.ui.components.NavGlassTextButton
import com.matrix.smartpixel.ui.components.PageHost
import com.matrix.smartpixel.ui.components.ReorderItem
import com.matrix.smartpixel.ui.components.Section
import com.matrix.smartpixel.ui.components.actionsRow
import com.matrix.smartpixel.ui.components.buttonRow
import com.matrix.smartpixel.ui.components.fieldRow
import com.matrix.smartpixel.ui.components.rememberPageStack
import com.matrix.smartpixel.ui.components.reorderRows
import com.matrix.smartpixel.ui.components.dropdownRow
import com.matrix.smartpixel.ui.components.sliderRow
import com.matrix.smartpixel.ui.components.switchRow
import com.matrix.smartpixel.ui.theme.Sym

private const val MAX_NAME = 40

@Composable
fun PlaylistScreen(c: Controller) {
    val stack = rememberPageStack()
    PageHost(stack) { path ->
        val page = path.lastOrNull()
        if (page == null) {
            PlaylistRoot(c, stack::push)
        } else {
            val entry = remember(page) { c.playlist.firstOrNull { it.id == page.toLongOrNull() } }
            ItemPage(c, entry, stack::pop)
        }
    }
}

private fun Controller.effectName(id: Int) = effects.firstOrNull { it.id == id }?.name ?: "Effect $id"

private fun Controller.title(entry: PlaylistEntry) = entry.name.ifBlank { effectName(entry.item.effect) }

@Composable
private fun PlaylistRoot(c: Controller, open: (String) -> Unit) {
    val max = c.info?.maxPlaylist ?: 8
    val s = c.state
    val playing = c.isOnline && s.power && s.mode == Mode.PLAYLIST

    IosPage(title = "Playlist") {
        Section(
            footer = if (c.playlistChanged) "The list has changes that are not on the device yet." else null
        ) {
            actionsRow(
                Triple("Send to device", Sym.UPLOAD_SIMPLE) { if (c.isOnline) c.sendPlaylist() },
                if (playing) Triple("Stop", Sym.STOP) { c.set(Param.MODE, Mode.EFFECT) }
                else Triple("Play", Sym.PLAY) { if (c.isOnline) c.set(Param.MODE, Mode.PLAYLIST) }
            )
            switchRow("Shuffle", s.shuffle, { c.set(Param.SHUFFLE, if (it) 1 else 0) })
            sliderRow(s.transitionMs, 0..3000, { c.slide(Param.TRANSITION, it) }, label = "Fade between items", valueText = { "$it ms" })
        }

        Section(
            header = "Effects",
            footer = when {
                c.playlist.size >= max -> "The list is full, the device holds $max effects."
                c.playlist.size > 1 -> "Tap an effect to change it, drag its handle to move it."
                else -> null
            }
        ) {
            if (c.playlist.isNotEmpty()) {
                reorderRows(
                    c.playlist.mapIndexed { i, entry ->
                        val palette = c.palettes.firstOrNull { it.id == entry.item.palette }?.name ?: "Auto colors"
                        val effect = if (entry.name.isBlank()) "" else c.effectName(entry.item.effect) + ", "
                        ReorderItem(entry.id, c.title(entry), "$effect${entry.item.seconds} s, $palette", playing && !c.playlistChanged && i == s.playlistIndex)
                    },
                    onOpen = { open(it.toString()) },
                    onMove = c::movePlaylistEntry
                )
            }
            buttonRow("Add an effect", { open("add") }, Sym.PLUS, enabled = c.playlist.size < max)
        }
    }
}

@Composable
private fun ItemPage(c: Controller, entry: PlaylistEntry?, close: () -> Unit) {
    val start = entry?.item ?: PlaylistItem(c.effects.firstOrNull()?.id ?: 0, 10, 128, 128, PALETTE_AUTO)
    var name by rememberSaveable { mutableStateOf(entry?.name.orEmpty()) }
    var effect by rememberSaveable { mutableIntStateOf(start.effect) }
    var palette by rememberSaveable { mutableIntStateOf(start.palette) }
    var seconds by rememberSaveable { mutableIntStateOf(start.seconds) }
    var speed by rememberSaveable { mutableIntStateOf(start.speed) }
    var intensity by rememberSaveable { mutableIntStateOf(start.intensity) }

    IosPage(
        title = if (entry == null) "New effect" else "Edit effect",
        onBack = close,
        trailing = {
            NavGlassTextButton(if (entry == null) "Add" else "Save", {
                c.putPlaylistEntry(entry?.id, PlaylistItem(effect, seconds, speed, intensity, palette), name.trim())
                close()
            })
        }
    ) {
        Section(header = "Effect", footer = "The name is optional and is kept on this phone. Leave it empty to use the effect's own name.") {
            dropdownRow("Effect", c.effects.map { it.name }, c.effects.indexOfFirst { it.id == effect }.coerceAtLeast(0)) { k ->
                c.effects.getOrNull(k)?.let { effect = it.id }
            }
            fieldRow("Name", name, { name = it.take(MAX_NAME) }, placeholder = c.effectName(effect))
        }
        Section(header = "Playback", footer = "How long it plays before the next item, and how it moves.") {
            sliderRow(seconds, 1..maxOf(120, start.seconds), { seconds = it }, label = "Plays for", valueText = { "$it s" })
            sliderRow(speed, 0..255, { speed = it }, label = "Speed")
            sliderRow(intensity, 0..255, { intensity = it }, label = "Intensity")
        }
        PaletteSections(c, palette, { palette = it })
        if (entry != null) {
            Section {
                buttonRow("Remove from playlist", { c.removePlaylistEntry(entry.id); close() }, destructive = true)
            }
        }
    }
}
