package com.matrix.smartpixel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.matrix.smartpixel.data.BUILT_IN_GRADIENTS
import com.matrix.smartpixel.net.LinkState
import com.matrix.smartpixel.net.Mode
import com.matrix.smartpixel.net.Param
import com.matrix.smartpixel.ui.Controller
import com.matrix.smartpixel.ui.PanelForm
import com.matrix.smartpixel.ui.components.IosPage
import com.matrix.smartpixel.ui.components.NavGlassButton
import com.matrix.smartpixel.ui.components.PageHost
import com.matrix.smartpixel.ui.components.Section
import com.matrix.smartpixel.ui.components.actionsRow
import com.matrix.smartpixel.ui.components.buttonRow
import com.matrix.smartpixel.ui.components.colorRow
import com.matrix.smartpixel.ui.components.dropdownRow
import com.matrix.smartpixel.ui.components.paletteRow
import com.matrix.smartpixel.ui.components.rememberPageStack
import com.matrix.smartpixel.ui.components.selectorRow
import com.matrix.smartpixel.ui.components.sliderRow
import com.matrix.smartpixel.ui.components.valueRow
import com.matrix.smartpixel.ui.components.switchRow
import com.matrix.smartpixel.ui.components.tabsRow
import com.matrix.smartpixel.ui.theme.Accent
import com.matrix.smartpixel.ui.theme.Amber
import com.matrix.smartpixel.ui.theme.Bad
import com.matrix.smartpixel.ui.theme.Good
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.Sym

@Composable
fun ControlScreen(c: Controller, onDevices: () -> Unit) {
    val stack = rememberPageStack()
    PageHost(stack) { path ->
        val page = path.lastOrNull()
        when {
            page == null -> ControlRoot(c, onDevices, stack::push)
            page == "palettes" -> PalettesPage(c, stack::pop) { slot -> stack.push("palette-${slot ?: "new"}") }
            else -> {
                val palette = remember(page) { c.userPalettes.firstOrNull { "palette-${it.slot}" == page } }
                PaletteEditor(c, palette, stack::pop)
            }
        }
    }
}

@Composable
private fun ControlRoot(c: Controller, onDevices: () -> Unit, open: (String) -> Unit) {
    val s = c.state
    IosPage(
        title = c.current?.name ?: "SmartPixel",
        subtitle = {
            val (text, color) = when (c.linkState) {
                LinkState.ONLINE -> "Connected, " to Good
                LinkState.CONNECTING -> "Connecting..." to Amber
                LinkState.RECONNECTING -> "Reconnecting..." to Amber
                LinkState.WRONG_CODE -> "Not paired any more" to Bad
                LinkState.UNREACHABLE -> "Cannot reach the device" to Bad
                LinkState.IDLE -> "Not connected" to Mist
            }
            Text(
                buildAnnotatedString {
                    append(text)
                    if (c.linkState == LinkState.ONLINE) withStyle(SpanStyle(color = pingColor(c.latency))) { append("${c.latency} ms") }
                },
                color = color, fontSize = 15.sp, lineHeight = 20.sp
            )
        },
        trailing = {
            if (c.isOnline) {
                NavGlassButton(Sym.POWER, if (s.power) Good else Mist, { c.set(Param.POWER, if (s.power) 0 else 1) })
            }
            NavGlassButton(Sym.DEVICES, Accent, onDevices)
        }
    ) {
        val info = c.info
        if (info != null && info.needsSize) {
            var form by remember { mutableStateOf(PanelForm()) }
            PanelSizeSection(form, { form = it }, header = "What did you connect?") { c.attempt { c.setGrid(form.width, form.height, form.layout) } }
        }

        val effectName = c.effects.firstOrNull { it.id == s.effect }?.name ?: "Effect ${s.effect}"
        Section(header = "Now showing") {
            sliderRow(
                s.brightness, 1..255, { c.slide(Param.BRIGHTNESS, it) },
                valueText = { "${it * 100 / 255}%" }, minGlyph = Sym.SUN_DIM, maxGlyph = Sym.SUN
            )
            dropdownRow(
                "Mode",
                listOf("Effect", "Playlist", "Text"),
                when (s.mode) { Mode.PLAYLIST -> 1; Mode.TEXT -> 2; else -> 0 }
            ) { c.set(Param.MODE, listOf(Mode.EFFECT, Mode.PLAYLIST, Mode.TEXT)[it]) }
            valueRow(
                "Playing",
                dim = true,
                value = when (s.mode) {
                    Mode.PLAYLIST -> "Item ${s.playlistIndex + 1} of ${s.playlistCount}"
                    Mode.STREAM -> "Live from this phone"
                    Mode.TEXT -> "Scrolling text"
                    else -> effectName
                }
            )
        }

        Section(header = "Effects") {
            if (c.effects.isEmpty()) buttonRow("Loading effects", {}, Sym.LOADING, enabled = false)
            if (c.effects.isNotEmpty()) {
                selectorRow(c.effects.map { it.name }, c.effects.indexOfFirst { it.id == s.effect }.coerceAtLeast(0)) { i ->
                    val id = c.effects[i].id
                    if (id != s.effect) c.set(Param.EFFECT, id)
                }
            }
            actionsRow(
                Triple("Back", Sym.SKIP_BACK) { c.action(Param.PREVIOUS) },
                Triple("Random", Sym.DICE_FIVE) { c.action(Param.RANDOM) },
                Triple("Next", Sym.SKIP_FORWARD) { c.action(Param.NEXT) }
            )
        }

        Section(header = "Motion") {
            sliderRow(s.speed, 0..255, { c.slide(Param.SPEED, it) }, label = "Speed")
            sliderRow(s.intensity, 0..255, { c.slide(Param.INTENSITY, it) }, label = "Intensity")
            switchRow("Reverse direction", s.reverse, { c.set(Param.REVERSE, if (it) 1 else 0) })
        }

        val own = s.colors.firstOrNull()
        var lastColor by rememberSaveable { mutableIntStateOf(0xFF3B30) }
        if (own != null) lastColor = own
        Section(header = "Colors") {
            tabsRow(listOf("Palette", "Single color"), if (own == null) 0 else 1) { tab ->
                if (tab == 0) c.slideColors(emptyList()) else if (c.state.colors.isEmpty()) c.slideColors(listOf(lastColor))
            }
            if (own == null) {
                val name = c.palettes.firstOrNull { it.id == s.palette }?.name
                val stops = c.userPalettes.firstOrNull { it.id == s.palette }?.stops ?: BUILT_IN_GRADIENTS[name]
                paletteRow("Palette", name ?: "Auto", stops) { open("palettes") }
            } else {
                colorRow("Color", own, c.savedColors, { c.slideColors(listOf(it)) })
            }
            colorRow("Background", s.background, c.savedColors, { c.slideBackground(it) }, offLabel = "Off")
        }
    }
}

@Composable
private fun pingColor(ms: Int) = when {
    ms < 60 -> Good
    ms < 200 -> Amber
    else -> Bad
}
