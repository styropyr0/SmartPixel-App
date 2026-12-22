package com.matrix.smartpixel.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matrix.smartpixel.data.SavedDevice
import com.matrix.smartpixel.net.Announcement
import com.matrix.smartpixel.net.LinkState
import com.matrix.smartpixel.net.Pairing
import com.matrix.smartpixel.net.Transport
import com.matrix.smartpixel.ui.Controller
import com.matrix.smartpixel.ui.components.IosAlert
import com.matrix.smartpixel.ui.components.IosPage
import com.matrix.smartpixel.ui.components.NavGlassTextButton
import com.matrix.smartpixel.ui.components.Section
import com.matrix.smartpixel.ui.components.actionsRow
import com.matrix.smartpixel.ui.components.dropdownRow
import com.matrix.smartpixel.ui.components.fieldRow
import com.matrix.smartpixel.ui.components.valueRow
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.Sym
import com.matrix.smartpixel.ui.theme.TileBlue
import com.matrix.smartpixel.ui.theme.TileGreen
import kotlinx.coroutines.launch

private sealed interface DevicesPage {
    data object List : DevicesPage
    data class Add(val found: Announcement?) : DevicesPage
}

@Composable
fun DevicesScreen(c: Controller, onDone: () -> Unit) {
    var page by remember { mutableStateOf<DevicesPage>(DevicesPage.List) }
    BackHandler(enabled = page != DevicesPage.List) { page = DevicesPage.List }

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val spec = tween<IntOffset>(350, easing = FastOutSlowInEasing)
            if (targetState != DevicesPage.List) {
                (slideInHorizontally(spec) { it } + fadeIn(tween(350))) togetherWith (slideOutHorizontally(spec) { -it / 3 } + fadeOut(tween(350)))
            } else {
                (slideInHorizontally(spec) { -it / 3 } + fadeIn(tween(350))) togetherWith (slideOutHorizontally(spec) { it } + fadeOut(tween(350)))
            }
        },
        label = "devices"
    ) { current ->
        when (current) {
            DevicesPage.List -> DeviceList(c, onDone) { page = DevicesPage.Add(it) }
            is DevicesPage.Add -> AddDevicePage(c, current.found, { page = DevicesPage.List }, onDone)
        }
    }
}

@Composable
private fun DeviceList(c: Controller, onDone: () -> Unit, onAdd: (Announcement?) -> Unit) {
    LaunchedEffect(Unit) { if (c.found.isEmpty()) c.scan() }
    var forgetting by remember { mutableStateOf<SavedDevice?>(null) }

    IosPage(
        title = "Devices",
        bottomPadding = 40.dp,
        headingGap = 2.dp
    ) {
        if (c.devices.isEmpty()) {
            Text("No device is paired yet. Scan below, or add one by its address.", color = Mist, fontSize = 13.sp, lineHeight = 18.sp)
        }
        for (d in c.devices) {
            val chosen = c.current?.id == d.id
            val here = chosen && c.isOnline
            val status = when {
                here -> "Connected"
                chosen && (c.linkState == LinkState.CONNECTING || c.linkState == LinkState.RECONNECTING) -> "Connecting..."
                else -> null
            }
            Section(header = if (d === c.devices.first()) "My devices" else null) {
                valueRow(
                    d.name, status,
                    subtitle = "${d.host}, ${d.width} x ${d.height}, ${d.transport.label}",
                    tile = Sym.GRID_FOUR to (if (here) TileGreen else TileBlue)
                )
                actionsRow(
                    Triple(if (here) "Open" else "Connect", null) {
                        if (!here) c.connect(d)
                        onDone()
                    },
                    Triple("Forget", null) { forgetting = d }
                )
            }
        }

        val fresh = c.found.filter { f -> f.pairing || c.devices.none { it.id == f.id } }
        Section(
            header = "On this network",
            footer = if (fresh.isEmpty() && !c.scanning) "Nothing new found. A device that is not on your Wi-Fi opens its own network called SmartPixel-XXXX. Join it and scan again." else null
        ) {
            for (a in fresh) {
                valueRow(
                    a.name, if (a.unpaired || a.pairing) "Ready to pair" else null,
                    subtitle = "${a.host}, ${a.width} x ${a.height}" + if (a.accessPoint) ", own network" else "",
                    tile = Sym.GRID_FOUR to TileBlue, chevron = true
                ) { onAdd(a) }
            }
            actionsRow(
                Triple(if (c.scanning) "Looking..." else "Scan", if (c.scanning) Sym.LOADING else Sym.MAGNIFYING_GLASS) { if (!c.scanning) c.scan() },
                Triple("Add by address", Sym.PLUS) { onAdd(null) }
            )
        }

        AppSection(c)
    }

    forgetting?.let { d ->
        IosAlert(
            "Forget \"${d.name}\"?",
            "This phone can no longer control it. To pair again you need a new PIN: hold the BOOT or FLASH button on the board for 5 seconds.",
            "Forget",
            onAction = { forgetting = null; c.forget(d) },
            onCancel = { forgetting = null }
        )
    }
}

@Composable
private fun AddDevicePage(c: Controller, found: Announcement?, back: () -> Unit, onDone: () -> Unit) {
    var host by remember { mutableStateOf(found?.host.orEmpty()) }
    var pin by remember { mutableStateOf("") }
    var transport by remember { mutableStateOf(Transport.UDP) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun save() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            error = c.pair(host, pin, transport, found)
            busy = false
            if (error == null) onDone()
        }
    }

    IosPage(
        title = if (found != null) "Pair ${found.name}" else "Add Device",
        onBack = back,
        trailing = { NavGlassTextButton(if (busy) "Pairing..." else "Save", ::save, enabled = !busy && host.isNotBlank() && pin.length == Pairing.PIN_DIGITS, loading = busy) }
    ) {
        Section(
            footer = error ?: "Enter the 6 digit PIN that the device shows on its serial monitor (115200) and, on a panel, as scrolling text. UDP is fastest for live drawing, TCP is reliable."
        ) {
            if (found == null) fieldRow("Address", host, { host = it; error = null }, placeholder = "192.168.1.50")
            fieldRow("PIN", pin, { pin = it.filter { ch -> ch in '0'..'9' }.take(Pairing.PIN_DIGITS); error = null }, placeholder = "000000", numeric = true)
            dropdownRow("Connection", Transport.entries.map { it.label }, transport.ordinal) { transport = Transport.entries[it] }
        }
    }
}
