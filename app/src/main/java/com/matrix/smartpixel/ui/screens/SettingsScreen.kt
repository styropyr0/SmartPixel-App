package com.matrix.smartpixel.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFocusManager
import com.matrix.smartpixel.net.COLOR_ORDERS
import com.matrix.smartpixel.net.EASING_NAMES
import com.matrix.smartpixel.net.GridLimits
import com.matrix.smartpixel.net.Param
import com.matrix.smartpixel.net.Transport
import com.matrix.smartpixel.ui.Controller
import com.matrix.smartpixel.ui.PanelForm
import com.matrix.smartpixel.ui.components.IosAlert
import com.matrix.smartpixel.ui.components.IosPage
import com.matrix.smartpixel.ui.components.NavGlassTextButton
import com.matrix.smartpixel.ui.components.PageHost
import com.matrix.smartpixel.ui.components.Section
import com.matrix.smartpixel.ui.components.FeedbackAction
import com.matrix.smartpixel.ui.components.buttonRow
import com.matrix.smartpixel.ui.components.checkRow
import com.matrix.smartpixel.ui.components.dropdownRow
import com.matrix.smartpixel.ui.components.feedbackActionsRow
import com.matrix.smartpixel.ui.components.feedbackButtonRow
import com.matrix.smartpixel.ui.components.fieldRow
import com.matrix.smartpixel.ui.components.rememberActionFeedback
import com.matrix.smartpixel.ui.components.rememberPageStack
import com.matrix.smartpixel.ui.components.sliderRow
import com.matrix.smartpixel.ui.components.stepperRow
import com.matrix.smartpixel.ui.components.switchRow
import com.matrix.smartpixel.ui.components.tabsRow
import com.matrix.smartpixel.ui.components.valueRow
import com.matrix.smartpixel.ui.theme.Gray
import com.matrix.smartpixel.ui.theme.Indigo
import com.matrix.smartpixel.ui.theme.Orange
import com.matrix.smartpixel.ui.theme.Sym
import com.matrix.smartpixel.ui.theme.ThemeChoice
import com.matrix.smartpixel.ui.theme.TileBlue
import com.matrix.smartpixel.ui.theme.TileGreen

@Composable
fun SettingsScreen(c: Controller) {
    val stack = rememberPageStack()
    PageHost(stack) { path ->
        when (path.lastOrNull()) {
            null -> Root(c, stack::push)
            "display" -> DisplayPage(c, stack::pop, stack::push)
            "wiring" -> WiringPage(c, stack::pop)
            "wifi" -> WifiPage(c, stack::pop)
            "security" -> SecurityPage(c, stack::pop)
            "connection" -> ConnectionPage(c, stack::pop)
            "easing" -> EasingPage(c, stack::pop)
        }
    }
}

@Composable
fun AppSection(c: Controller) {
    Section(header = "App") {
        dropdownRow("Theme", ThemeChoice.entries.map { it.label }, c.theme.ordinal) { c.chooseTheme(ThemeChoice.entries[it]) }
    }
}

@Composable
private fun Root(c: Controller, open: (String) -> Unit) {
    val info = c.info
    val device = c.current
    var confirmReset by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    var name by remember(info?.name) { mutableStateOf(info?.name ?: device?.name.orEmpty()) }

    IosPage(title = "Settings") {
        val current = info?.name ?: device?.name.orEmpty()
        val changed = name.trim() != current && name.isNotBlank()
        Section(footer = "The name this device shows when you look for devices. Up to 23 characters.") {
            fieldRow("Name", name, { name = it.take(23) }, placeholder = "Device name")
            feedbackButtonRow(
                "Rename",
                {
                    focus.clearFocus()
                    val clean = name.trim()
                    name = clean
                    c.attempt { c.rename(clean) }
                },
                glyph = Sym.PENCIL_SIMPLE,
                doneText = "Renamed",
                enabled = c.isOnline && changed
            )
        }

        if (info != null) {
            Section(header = "About") {
                valueRow("Firmware", info.firmware)
                valueRow("Identifier", info.id)
                valueRow("Grid", "${info.columns} x ${info.rows}")
                valueRow("LED strip", "pin ${info.pin}, ${COLOR_ORDERS.getOrElse(info.colorOrder) { "RGB" }}${if (info.rgbw) "W" else ""}")
                c.telemetry?.let { t ->
                    valueRow("Signal", "${t.rssi} dBm")
                    valueRow("Free memory", "${t.freeHeap / 1024} KB")
                    valueRow("Up for", "${t.uptimeSeconds / 3600} h ${t.uptimeSeconds / 60 % 60} min")
                    valueRow("Apps connected", t.clients.toString())
                }
            }
        }

        Section {
            valueRow("Display", tile = Sym.SUN to Indigo, chevron = true) { open("display") }
            valueRow("Panel wiring", tile = Sym.GRID_FOUR to Orange, chevron = true) { open("wiring") }
            valueRow("Wi-Fi", tile = Sym.WIFI_HIGH to TileBlue, chevron = true) { open("wifi") }
            valueRow("Connection", device?.transport?.label, tile = Sym.BROADCAST to TileGreen, chevron = true) { open("connection") }
            valueRow("Security", tile = Sym.LOCK_KEY to Gray, chevron = true) { open("security") }
        }

        AppSection(c)

        Section(footer = "Changes are saved on the device a few seconds after you make them.") {
            feedbackActionsRow(
                FeedbackAction("Save now", Sym.FLOPPY_DISK, "Saved") { c.attempt { c.saveNow() } },
                FeedbackAction("Restart", Sym.ARROWS_CLOCKWISE, "Restarting") { c.attempt { c.reboot() } },
                enabled = c.isOnline
            )
            buttonRow("Factory reset", { confirmReset = true }, destructive = true, enabled = c.isOnline)
        }
    }

    if (confirmReset) {
        IosAlert(
            "Factory reset?",
            "The device forgets its settings, its Wi-Fi network and every paired phone, and shows a new PIN.",
            "Reset",
            onAction = { confirmReset = false; c.factoryReset() },
            onCancel = { confirmReset = false }
        )
    }
}

@Composable
private fun DisplayPage(c: Controller, back: () -> Unit, open: (String) -> Unit) {
    val s = c.state
    IosPage(title = "Display", back = "Settings", onBack = back) {
        Section {
            dropdownRow("Rotation", listOf("0°", "90°", "180°", "270°"), s.rotation) { c.set(Param.ROTATION, it) }
        }
        Section(header = "Mirror") {
            switchRow("Left to right", s.mirror and 1 != 0, { c.set(Param.MIRROR, if (it) s.mirror or 1 else s.mirror and 1.inv()) })
            switchRow("Top to bottom", s.mirror and 2 != 0, { c.set(Param.MIRROR, if (it) s.mirror or 2 else s.mirror and 2.inv()) })
        }
        Section(footer = "Gamma correction makes dim colors look right on LEDs.") {
            switchRow("Gamma correction", s.gamma, { c.set(Param.GAMMA, if (it) 1 else 0) })
            sliderRow(s.fps, 1..100, { c.slide(Param.FPS, it) }, label = "Frame rate", valueText = { "$it fps" })
        }
        Section {
            valueRow("Easing of motion", EASING_NAMES.getOrElse(s.easing) { "" }, chevron = true) { open("easing") }
        }
    }
}

@Composable
private fun EasingPage(c: Controller, back: () -> Unit) {
    IosPage(title = "Easing", back = "Display", onBack = back) {
        Section { EASING_NAMES.forEachIndexed { i, n -> checkRow(n, c.state.easing == i) { c.set(Param.EASING, i) } } }
    }
}

@Composable
fun PanelSizeSection(form: PanelForm, onForm: (PanelForm) -> Unit, header: String? = null, apply: (suspend () -> Boolean)? = null) {
    fun digits(t: String) = t.filter { it in '0'..'9' }.take(5)
    Section(
        header = header,
        footer = when {
            form.fits -> "${form.width * form.height} LEDs. How many can run depends on the memory of the board."
            form.width == 0 || form.height == 0 -> if (form.strip) "Enter how many LEDs the strip has." else "Enter the number of columns and rows."
            else -> "There can be up to ${GridLimits.MAX_LEDS} LEDs, and ${GridLimits.MAX_SIDE} in one line."
        }
    ) {
        tabsRow(listOf("Strip", "Grid"), if (form.strip) 0 else 1) { onForm(form.copy(strip = it == 0)) }
        if (form.strip) {
            fieldRow("LEDs", form.count, { onForm(form.copy(count = digits(it))) }, placeholder = "0", numeric = true)
            dropdownRow("Runs", PanelForm.DIRECTIONS, form.direction) { onForm(form.copy(direction = it)) }
        } else {
            fieldRow("Columns", form.columns, { onForm(form.copy(columns = digits(it))) }, placeholder = "0", numeric = true)
            fieldRow("Rows", form.rows, { onForm(form.copy(rows = digits(it))) }, placeholder = "0", numeric = true)
        }
        if (apply != null) feedbackButtonRow("Set size", apply, enabled = form.fits)
    }
}

@Composable
private fun WiringPage(c: Controller, back: () -> Unit) {
    val info = c.info
    val s = c.state
    val saved = PanelForm.from(info?.columns ?: s.width, info?.rows ?: s.height, info?.layout ?: 0)
    var form by remember(saved) { mutableStateOf(saved) }
    var pin by remember(info?.pin) { mutableIntStateOf(info?.pin ?: 5) }
    var order by remember(info?.colorOrder) { mutableIntStateOf(info?.colorOrder ?: 0) }
    var white by remember(info?.rgbw) { mutableStateOf(info?.rgbw ?: false) }
    val canChangeLeds = info?.canChangeLeds != false
    val panelChanged = form != saved
    val ledsChanged = info != null && canChangeLeds && (pin != info.pin || order != info.colorOrder || white != info.rgbw)

    val applying = rememberActionFeedback()
    IosPage(
        title = "Panel wiring", back = "Settings", onBack = back,
        trailing = {
            NavGlassTextButton(
                "Apply",
                {
                    applying.run {
                        c.attempt {
                            if (ledsChanged) c.setLeds(pin, order, white)
                            if (panelChanged) c.setGrid(form.width, form.height, form.layout)
                        }
                    }
                },
                enabled = c.isOnline && form.fits && (panelChanged || ledsChanged),
                feedback = applying.state
            )
        }
    ) {
        PanelSizeSection(form, { form = it }, header = "Type")
        if (!form.strip) {
            Section(header = "Wiring") {
                dropdownRow("First LED is at", listOf("Top left", "Top right", "Bottom left", "Bottom right"), form.start) { form = form.copy(start = it) }
                dropdownRow("LEDs are wired in", listOf("Rows", "Columns"), if (form.columnMajor) 1 else 0) { form = form.copy(columnMajor = it == 1) }
                switchRow("Zigzag", form.zigzag, { form = form.copy(zigzag = it) }, subtitle = "Every second line is reversed")
            }
        }
        if (canChangeLeds) {
            Section(header = "LEDs") {
                stepperRow("Data pin (GPIO)", pin, 0..33) { pin = it }
                dropdownRow("Color order", COLOR_ORDERS, order) { order = it }
                switchRow("RGBW", white, { white = it }, subtitle = "The LEDs have a separate white")
            }
        }
    }
}

@Composable
private fun WifiPage(c: Controller, back: () -> Unit) {
    var ssid by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    IosPage(title = "Wi-Fi", back = "Settings", onBack = back) {
        Section(header = "Network", footer = "The device restarts and joins this network. Use it to move a device to your home Wi-Fi.") {
            fieldRow("Name", ssid, { ssid = it.take(32) }, placeholder = "Network name")
            fieldRow("Password", pass, { pass = it.take(64) }, placeholder = "Required", password = true)
            feedbackButtonRow(
                "Join this network", { c.attempt { c.setWifi(ssid, pass) } }, doneText = "Sent",
                enabled = c.isOnline && ssid.isNotBlank() && (pass.isEmpty() || pass.length >= 8)
            )
        }
    }
}

@Composable
private fun ConnectionPage(c: Controller, back: () -> Unit) {
    val device = c.current
    IosPage(title = "Connection", back = "Settings", onBack = back) {
        Section(footer = "UDP is fastest for live drawing. TCP is reliable and the device pushes changes to it.") {
            if (device != null) {
                dropdownRow("Protocol", Transport.entries.map { it.label }, device.transport.ordinal) { c.changeTransport(Transport.entries[it]) }
            }
            valueRow("Address", device?.host)
            valueRow("Delay", "${c.latency} ms")
        }
    }
}

@Composable
private fun SecurityPage(c: Controller, back: () -> Unit) {
    val device = c.current
    var confirmKey by remember { mutableStateOf(false) }
    IosPage(title = "Security", back = "Settings", onBack = back) {
        Section(
            header = "Other phones",
            footer = "The device shows a new 6 digit PIN for 2 minutes, on its serial monitor and, on a panel, as scrolling text. Enter it on the other phone."
        ) {
            feedbackButtonRow("Pair another phone", { c.attempt { c.pairAnotherPhone() } }, Sym.PLUS, doneText = "PIN shown", enabled = c.isOnline)
        }
        Section(footer = "Everything between the phone and the device is encrypted with a key that only paired phones have. Make a new key if a phone should lose access. Every other phone then has to pair again.") {
            buttonRow("Make a new key", { confirmKey = true }, Sym.KEY, enabled = c.isOnline)
        }
    }
    if (confirmKey) {
        IosAlert(
            "Make a new key?",
            "Other phones paired with this device will have to pair again with a PIN.",
            "Make new key",
            onAction = { confirmKey = false; c.rotateKey() },
            onCancel = { confirmKey = false }
        )
    }
}
