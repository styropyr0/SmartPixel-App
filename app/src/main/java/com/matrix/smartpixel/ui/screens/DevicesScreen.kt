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
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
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
import com.matrix.smartpixel.ui.components.Loader
import com.matrix.smartpixel.ui.components.NavGlassButton
import com.matrix.smartpixel.ui.components.NavGlassTextButton
import com.matrix.smartpixel.ui.components.RowBase
import com.matrix.smartpixel.ui.components.RowsScope
import com.matrix.smartpixel.ui.components.Section
import com.matrix.smartpixel.ui.components.buttonRow
import com.matrix.smartpixel.ui.components.dropdownRow
import com.matrix.smartpixel.ui.components.fieldRow
import com.matrix.smartpixel.ui.theme.Accent
import com.matrix.smartpixel.ui.theme.Amber
import com.matrix.smartpixel.ui.theme.Bad
import com.matrix.smartpixel.ui.theme.Cell
import com.matrix.smartpixel.ui.theme.Fill
import com.matrix.smartpixel.ui.theme.Good
import com.matrix.smartpixel.ui.theme.Gray
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.Snow
import com.matrix.smartpixel.ui.theme.Sym
import com.matrix.smartpixel.ui.theme.Symbol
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
    // The network is searched once when the list opens. After that only my own devices are asked, one by one, so
    // their availability stays current without a scan.
    LaunchedEffect(Unit) { if (c.found.isEmpty()) c.scan() }
    LaunchedEffect(Unit) {
        while (true) {
            c.checkDevices()
            delay(4_000)
        }
    }
    var forgetting by remember { mutableStateOf<SavedDevice?>(null) }

    // Link failures are told with the toast, never inside the layout.
    var previous by remember { mutableStateOf(c.linkState) }
    // Retrying in the background must not repeat the same complaint, so tell it once until the device is back.
    var toldUnreachable by remember { mutableStateOf(false) }
    LaunchedEffect(c.linkState) {
        val name = c.current?.name ?: "The device"
        if (c.linkState == LinkState.ONLINE) toldUnreachable = false
        if (c.linkState != previous) {
            when (c.linkState) {
                LinkState.UNREACHABLE -> if (!toldUnreachable) {
                    toldUnreachable = true
                    c.toast("Can't reach $name. Check that it is on and on the same Wi-Fi.")
                }
                LinkState.WRONG_CODE -> c.toast("$name does not accept this phone any more. Pair it again.")
                else -> {}
            }
        }
        previous = c.linkState
    }

    val fresh = c.found.filter { f -> f.pairing || c.devices.none { it.id == f.id } }
    val empty = c.devices.isEmpty() && fresh.isEmpty()

    IosPage(
        title = "Devices",
        bottomPadding = 40.dp,
        headingGap = 2.dp,
        trailing = {
            NavGlassButton(Sym.ARROWS_CLOCKWISE, Accent, { c.refresh() })
            NavGlassButton(if (c.scanning) Sym.LOADING else Sym.MAGNIFYING_GLASS, Accent, { if (!c.scanning) c.scan() })
            NavGlassButton(Sym.PLUS, Accent, { onAdd(null) })
        }
    ) {
        if (empty) {
            EmptyDevices(c.scanning)
            Section {
                buttonRow(if (c.scanning) "Looking..." else "Scan for devices", { c.scan() }, Sym.MAGNIFYING_GLASS, enabled = !c.scanning)
                buttonRow("Add by address", { onAdd(null) }, Sym.PLUS)
            }
        } else {
            if (c.devices.isNotEmpty()) {
                Section(header = "My devices") {
                    for (d in c.devices) {
                        deviceRow(
                            c, d,
                            onOpen = {
                                if (!(c.current?.id == d.id && c.isOnline)) c.connect(d)
                                onDone()
                            },
                            onForget = { forgetting = d }
                        )
                    }
                }
            }
            if (fresh.isNotEmpty() || c.scanning) {
                Section(header = "On this network") {
                    if (fresh.isEmpty()) searchingRow()
                    for (a in fresh) nearbyRow(a) { onAdd(a) }
                }
            }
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
private fun EmptyDevices(scanning: Boolean) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(88.dp).clip(CircleShape).background(Cell), contentAlignment = Alignment.Center) {
            if (scanning) Loader(size = 44.dp) else Symbol(Sym.LIGHTBULB, size = 40.dp, tint = Mist)
        }
        Spacer(Modifier.height(20.dp))
        Text(
            if (scanning) "Looking for devices" else "No devices yet",
            color = Snow, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (scanning) "Make sure the device is on and on the same Wi-Fi as this phone."
            else "Scan to find SmartPixel devices on your Wi-Fi, or add one by its address.",
            color = Mist, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

private class Status(val label: String, val color: Color, val busy: Boolean = false)

@Composable
private fun statusOf(c: Controller, d: SavedDevice): Status {
    val chosen = c.current?.id == d.id
    val nearby = c.found.any { it.id == d.id }
    return when {
        chosen && c.linkState == LinkState.ONLINE -> Status("Connected", Good)
        chosen && c.linkState == LinkState.CONNECTING -> Status("Connecting...", Amber, busy = true)
        chosen && c.linkState == LinkState.RECONNECTING -> Status("Reconnecting...", Amber, busy = true)
        chosen && c.linkState == LinkState.UNREACHABLE -> Status("Unreachable", Bad)
        chosen && c.linkState == LinkState.WRONG_CODE -> Status("Needs pairing", Bad)
        nearby || c.reachable[d.id] == true -> Status("Available", Accent)
        c.reachable[d.id] == false -> Status("Not in range", Gray)
        else -> Status("Saved", Gray)
    }
}

private val IconSide = 30.dp
private val IconGap = 12.dp
private val TextStart = 16.dp + IconSide * (1f - 2 * BulbInset) + IconGap

/** The glyph has ~16% empty space on each side; trim it so the visible bulb starts at the row's own inset. */
private const val BulbInset = 0.156f

/** A bare light bulb, tinted by the device's state. */
@Composable
private fun DeviceIcon(color: Color, modifier: Modifier = Modifier) {
    val tint by animateColorAsState(color, tween(300), label = "tint")
    Symbol(
        Sym.LIGHTBULB,
        modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val inset = (placeable.width * BulbInset).roundToInt()
            layout(placeable.width - 2 * inset, placeable.height) { placeable.place(-inset, 0) }
        },
        size = IconSide, tint = tint, filled = true
    )
}

@Composable
private fun StatusLine(label: String, color: Color, busy: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp), contentAlignment = Alignment.Center) {
            if (busy) Loader(size = 12.dp, color = color) else Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        }
        Spacer(Modifier.width(6.dp))
        Text(label, color = if (color == Gray) Mist else color, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private fun RowsScope.deviceRow(c: Controller, d: SavedDevice, onOpen: () -> Unit, onForget: () -> Unit) = row(TextStart) {
    val status = statusOf(c, d)
    RowBase(onOpen) {
        DeviceIcon(status.color, Modifier.align(Alignment.Top).offset(y = 3.dp))
        Spacer(Modifier.width(IconGap))
        Column(Modifier.weight(1f)) {
            Text(d.name, color = Snow, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            StatusLine(status.label, status.color, status.busy)
            Text("${d.host} \u00B7 ${d.width} \u00D7 ${d.height} \u00B7 ${d.transport.label}", color = Mist, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier.size(40.dp).clip(CircleShape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onForget),
            contentAlignment = Alignment.Center
        ) { Symbol(Sym.TRASH, size = 22.dp, tint = Bad) }
    }
}

private fun RowsScope.nearbyRow(a: Announcement, onPair: () -> Unit) = row(TextStart) {
    RowBase(onPair) {
        DeviceIcon(Accent, Modifier.align(Alignment.Top).offset(y = 3.dp))
        Spacer(Modifier.width(IconGap))
        Column(Modifier.weight(1f)) {
            Text(a.name, color = Snow, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            StatusLine(if (a.unpaired || a.pairing) "Ready to pair" else "New device", Accent, busy = false)
            Text(
                "${a.host} \u00B7 ${a.width} \u00D7 ${a.height}" + if (a.accessPoint) " \u00B7 Own network" else "",
                color = Mist, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            "Pair", color = Accent, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(CircleShape).background(Fill).padding(horizontal = 16.dp, vertical = 6.dp)
        )
    }
}

private fun RowsScope.searchingRow() = row {
    RowBase(null) {
        Loader(size = 20.dp)
        Spacer(Modifier.width(12.dp))
        Text("Looking for devices...", color = Mist, fontSize = 17.sp, lineHeight = 22.sp)
    }
}

@Composable
private fun AddDevicePage(c: Controller, found: Announcement?, back: () -> Unit, onDone: () -> Unit) {
    var host by remember { mutableStateOf(found?.host.orEmpty()) }
    var pin by remember { mutableStateOf("") }
    var transport by remember { mutableStateOf(Transport.UDP) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun save() {
        if (busy) return
        busy = true
        scope.launch {
            val error = c.pair(host, pin, transport, found)
            busy = false
            if (error == null) onDone() else c.toast(error)
        }
    }

    IosPage(
        title = if (found != null) "Pair ${found.name}" else "Add Device",
        onBack = back,
        trailing = { NavGlassTextButton(if (busy) "Pairing..." else "Save", ::save, enabled = !busy && host.isNotBlank() && pin.length == Pairing.PIN_DIGITS, loading = busy) }
    ) {
        Section(
            footer = "Enter the 6 digit PIN that the device shows on its serial monitor (115200) and, on a panel, as scrolling text. UDP is fastest for live drawing, TCP is reliable."
        ) {
            if (found == null) fieldRow("Address", host, { host = it }, placeholder = "192.168.1.50")
            fieldRow("PIN", pin, { pin = it.filter { ch -> ch in '0'..'9' }.take(Pairing.PIN_DIGITS) }, placeholder = "000000", numeric = true)
            dropdownRow("Connection", Transport.entries.map { it.label }, transport.ordinal) { transport = Transport.entries[it] }
        }
    }
}
