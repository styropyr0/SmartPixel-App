package com.matrix.smartpixel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.matrix.smartpixel.ui.theme.Ink
import com.matrix.smartpixel.ui.theme.Snow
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
        // A new device has no size yet, so ask once in a popup instead of taking room on the page.
        var skipped by rememberSaveable(c.current?.id) { mutableStateOf(false) }
        if (info != null && info.needsSize && !skipped) SizePopup(c) { skipped = true }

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

@Composable
private fun SizePopup(c: Controller, onDismiss: () -> Unit) {
    var form by remember { mutableStateOf(PanelForm()) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.92f).widthIn(max = 420.dp).clip(RoundedCornerShape(14.dp)).background(Ink).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("What did you connect?", color = Snow, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                "Tell the app how big the panel is. You can change it later in Settings.",
                color = Mist, fontSize = 15.sp, lineHeight = 20.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            PanelSizeSection(form, { form = it }) { c.attempt { c.setGrid(form.width, form.height, form.layout) } }
            Spacer(Modifier.height(12.dp))
            Text(
                "Not now", color = Accent, fontSize = 17.sp, lineHeight = 22.sp,
                modifier = Modifier
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}
