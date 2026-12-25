package com.matrix.smartpixel.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.matrix.smartpixel.data.Clip
import com.matrix.smartpixel.data.ClipReader
import com.matrix.smartpixel.data.DeviceStore
import com.matrix.smartpixel.data.PALETTE_AUTO
import com.matrix.smartpixel.data.Placement
import com.matrix.smartpixel.data.PlaylistEntry
import com.matrix.smartpixel.data.SavedDevice
import com.matrix.smartpixel.data.Stop
import com.matrix.smartpixel.data.TextFont
import com.matrix.smartpixel.data.TextForm
import com.matrix.smartpixel.data.UserPalette
import com.matrix.smartpixel.data.matchNames
import com.matrix.smartpixel.data.render
import com.matrix.smartpixel.net.Announcement
import com.matrix.smartpixel.net.DeviceInfo
import com.matrix.smartpixel.net.DeviceState
import com.matrix.smartpixel.net.Discovery
import com.matrix.smartpixel.net.LinkState
import com.matrix.smartpixel.net.Messages
import com.matrix.smartpixel.net.Mode
import com.matrix.smartpixel.net.Msg
import com.matrix.smartpixel.net.NamedItem
import com.matrix.smartpixel.net.PairResult
import com.matrix.smartpixel.net.Pairing
import com.matrix.smartpixel.net.Param
import com.matrix.smartpixel.net.Parsers
import com.matrix.smartpixel.net.PlaylistItem
import com.matrix.smartpixel.net.SpxCrypto
import com.matrix.smartpixel.net.SpxLink
import com.matrix.smartpixel.net.Telemetry
import com.matrix.smartpixel.net.Transport
import com.matrix.smartpixel.ui.components.SavedColors
import com.matrix.smartpixel.ui.theme.ThemeChoice
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class Controller(app: Application) : AndroidViewModel(app) {
    private val store = DeviceStore(app)
    private val link = SpxLink(viewModelScope)

    var theme by mutableStateOf(store.theme)
        private set

    fun chooseTheme(choice: ThemeChoice) {
        theme = choice
        store.theme = choice
    }

    val devices = mutableStateListOf<SavedDevice>()
    val found = mutableStateListOf<Announcement>()
    var scanning by mutableStateOf(false)
        private set
    var scanned by mutableStateOf(false)
        private set

    var current by mutableStateOf<SavedDevice?>(null)
        private set
    var linkState by mutableStateOf(LinkState.IDLE)
        private set
    var linkError by mutableStateOf<String?>(null)
        private set
    var latency by mutableIntStateOf(0)
        private set

    var info by mutableStateOf<DeviceInfo?>(null)
        private set
    var state by mutableStateOf(DeviceState())
        private set
    var effects by mutableStateOf<List<NamedItem>>(emptyList())
        private set
    var builtInPalettes by mutableStateOf<List<NamedItem>>(emptyList())
        private set
    var userPalettes by mutableStateOf<List<UserPalette>>(emptyList())
        private set

    val palettes get() = builtInPalettes + userPalettes.map { NamedItem(it.id, it.name) }

    val savedColors = object : SavedColors {
        override var colors by mutableStateOf(store.savedColors)
            private set

        override fun add(color: Int) = keep((colors - color + color).takeLast(30))
        override fun remove(color: Int) = keep(colors - color)

        private fun keep(list: List<Int>) {
            colors = list
            store.savedColors = list
        }
    }
    var telemetry by mutableStateOf<Telemetry?>(null)
        private set

    val playlist = mutableStateListOf<PlaylistEntry>()

    var playlistChanged by mutableStateOf(false)
        private set
    private var nextEntryId = 1L
    var message by mutableStateOf<String?>(null)
        private set

    val paint = PaintModel()
    var live by mutableStateOf(false)
        private set

    private val touched = ConcurrentHashMap<Int, Long>()
    private val pending = ConcurrentHashMap<Int, Int>()

    @Volatile
    private var pendingColors: List<Int>? = null

    @Volatile
    private var pendingBackground: Int? = null
    private val effectParts = HashMap<Int, NamedItem>()
    private var playlistLoaded = false
    private var userPalettesLoaded = false
    private var liveJob: Job? = null
    private var liveAgain = false
    private var loadJob: Job? = null
    private var rescanAt = 0L
    private var messageJob: Job? = null
    private val refusals = MutableSharedFlow<Int>(extraBufferCapacity = 8)

    val isOnline get() = linkState == LinkState.ONLINE

    init {
        devices.addAll(store.load())
        viewModelScope.launch {
            link.state.collect { s ->
                linkState = s
                if (s == LinkState.ONLINE) {
                    loadEverything()
                    if (liveAgain) startLive()
                }
                if (s == LinkState.UNREACHABLE) rescanForCurrent()
                if (s != LinkState.ONLINE && live) {
                    pauseLive()
                    liveAgain = true
                }
            }
        }
        viewModelScope.launch { link.error.collect { linkError = it } }
        viewModelScope.launch { link.latencyMs.collect { latency = it } }
        viewModelScope.launch { link.incoming.collect { onMessage(it) } }
        viewModelScope.launch {
            while (true) {
                delay(60)
                if (isOnline) {
                    for (p in pending.keys.toList()) pending.remove(p)?.let { link.send(Messages.set(p, it)) }
                    pendingColors?.let { pendingColors = null; link.send(Messages.colors(it)) }
                    pendingBackground?.let { pendingBackground = null; link.send(Messages.background(it)) }
                }
            }
        }
        val last = store.lastDevice
        devices.firstOrNull { it.id == last }?.let { connect(it) }
    }

    /**
     * Runs [action] and tells whether it went through: false if the device is not online or it refuses
     * the change within a moment. The refusal itself is explained by a toast.
     */
    suspend fun attempt(action: () -> Unit): Boolean {
        if (!isOnline) {
            toast("Not connected to the device.")
            return false
        }
        return coroutineScope {
            val refused = async(start = CoroutineStart.UNDISPATCHED) { withTimeoutOrNull(700) { refusals.first() } }
            action()
            refused.await() == null
        }
    }

    fun toast(text: String) {
        message = text
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(3200)
            message = null
        }
    }

    fun connect(device: SavedDevice) {
        leftOnPurpose = false
        current = device
        store.lastDevice = device.id
        info = null
        effects = emptyList()
        builtInPalettes = emptyList()
        userPalettes = emptyList()
        shownText = null
        userPalettesLoaded = false
        telemetry = null
        playlistLoaded = false
        playlistChanged = false
        playlist.clear()
        link.connect(device.host, device.transport, device.key)
    }

    /** Set when the person disconnects on purpose, so looking for devices does not quietly connect again. */
    private var leftOnPurpose = false

    /** Whether each saved device answered the last check: true, false, or missing before the first one. */
    val reachable = mutableStateMapOf<String, Boolean>()
    private var checking = false

    /**
     * Asks every saved device directly, by its own address, whether it is there. Nothing is broadcast, so it is
     * cheap enough to repeat while the list is on screen, and it reconnects the device that dropped once it is back.
     */
    fun checkDevices() {
        if (checking || devices.isEmpty()) return
        checking = true
        viewModelScope.launch {
            try {
                val saved = devices.toList()
                val answers = Discovery.probe(getApplication<Application>(), saved.map { it.host }.distinct())
                for (d in saved) reachable[d.id] = answers.any { it.id == d.id }
                val cur = current
                val back = cur != null && reachable[cur.id] == true && (linkState == LinkState.IDLE || linkState == LinkState.UNREACHABLE)
                if (back) connect(devices.firstOrNull { it.id == cur?.id } ?: cur!!)
                else if (cur == null && !leftOnPurpose) saved.firstOrNull { reachable[it.id] == true }?.let { connect(it) }
            } finally {
                checking = false
            }
        }
    }

    /** The refresh button: reconnect now instead of waiting for the next check. */
    fun refresh() {
        val cur = current
        if (cur != null && (linkState == LinkState.IDLE || linkState == LinkState.UNREACHABLE)) connect(cur)
        checkDevices()
    }

    fun disconnect() {
        leftOnPurpose = true
        stopLive(sendEnd = false)
        link.close()
        current = null
        store.lastDevice = null
        info = null
    }

    fun scan() {
        if (scanning) return
        scanning = true
        viewModelScope.launch {
            try {
                val ctx = getApplication<Application>()
                val results = coroutineScope {
                    val mdns = async { Discovery.mdnsHosts(ctx, 1500) }
                    val hosts = mdns.await()
                    Discovery.scan(ctx, 2200, hosts)
                }
                found.clear()
                found.addAll(results)
                updateKnownHosts(results)
                if (results.isEmpty()) toast("No devices found. Check that the phone and the device are on the same Wi-Fi.")
                scanned = true
            } finally {
                scanning = false
            }
        }
    }

    private fun updateKnownHosts(results: List<Announcement>) {
        var changed = false
        for (a in results) {
            val i = devices.indexOfFirst { it.id == a.id }
            if (i >= 0 && devices[i].host != a.host) {
                devices[i] = devices[i].copy(host = a.host)
                changed = true
                if (current?.id == a.id) connect(devices[i])
            }
        }
        if (changed) store.save(devices.toList())
    }

    private fun rescanForCurrent() {
        val now = SystemClock.uptimeMillis()
        val cur = current ?: return
        if (now - rescanAt < 12000) return
        rescanAt = now
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val results = Discovery.scan(ctx, 2200, Discovery.mdnsHosts(ctx, 1000))
            if (results.any { it.id == cur.id }) updateKnownHosts(results)
        }
    }

    suspend fun pair(host: String, pin: String, transport: Transport, announcement: Announcement?): String? {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) return "Enter the address of the device."
        if (pin.length != Pairing.PIN_DIGITS || !pin.all { it in '0'..'9' }) return "The PIN has 6 digits."
        val key = when (val r = Pairing.run(cleanHost, pin)) {
            is PairResult.Success -> r.key
            is PairResult.WrongPin -> return if (r.left == 1) "Wrong PIN. 1 try left." else "Wrong PIN. ${r.left} tries left."
            PairResult.NewPin -> return "Wrong PIN. The device made a new one, read it again."
            PairResult.NotOpen -> return "The device is not waiting to be paired. Restart it, or choose Pair another phone on a phone that is already paired."
            PairResult.NoAnswer -> return "No answer from $cleanHost. Is it on the same Wi-Fi?"
            PairResult.Bad -> return "The device sent an answer that does not fit. Try again."
        }
        val device = SavedDevice(
            announcement?.id ?: cleanHost, announcement?.name ?: cleanHost, cleanHost, transport, key,
            announcement?.width ?: 16, announcement?.height ?: 16
        )
        val i = devices.indexOfFirst { it.id == device.id }
        if (i >= 0) devices[i] = device else devices.add(device)
        store.save(devices.toList())
        connect(device)
        return null
    }

    fun pairAnotherPhone() {
        link.send(Messages.simple(Msg.OPEN_PAIRING))
        toast("The device shows a new PIN on its serial monitor and, on a panel, as scrolling text. It works for 2 minutes.")
    }

    fun forget(device: SavedDevice) {
        if (current?.id == device.id) disconnect()
        devices.removeAll { it.id == device.id }
        store.forgetPlaylistNames(device.id)
        store.save(devices.toList())
    }

    fun changeTransport(transport: Transport) {
        val cur = current ?: return
        val updated = cur.copy(transport = transport)
        val i = devices.indexOfFirst { it.id == cur.id }
        if (i >= 0) devices[i] = updated
        store.save(devices.toList())
        connect(updated)
    }

    private fun loadEverything() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            repeat(8) {
                val own = userPalettesLoaded || info?.userPalettes == 0
                if (info != null && effects.isNotEmpty() && builtInPalettes.isNotEmpty() && playlistLoaded && own) return@launch
                if (info == null) link.send(Messages.simple(Msg.GET_INFO))
                link.send(Messages.simple(Msg.GET_STATE))
                if (effects.isEmpty()) {
                    effectParts.clear()
                    link.send(Messages.simple(Msg.GET_EFFECTS))
                }
                if (builtInPalettes.isEmpty()) link.send(Messages.simple(Msg.GET_PALETTES))
                if (!playlistLoaded) link.send(Messages.simple(Msg.GET_PLAYLIST))
                if (!own && info != null) link.send(Messages.simple(Msg.GET_USER_PALETTES))
                delay(1200)
            }
        }
    }

    private fun onMessage(m: ByteArray) {
        if (m.isEmpty()) return
        when (m[0].toInt() and 255) {
            Msg.STATE -> Parsers.state(m)?.let {
                state = merge(it)
                if (it.width != paint.width || it.height != paint.height) {
                    paint.resize(it.width, it.height)
                    refit()
                }
                if (live && it.mode != Mode.STREAM) paint.dirty = true
            }
            Msg.INFO -> Parsers.info(m)?.let {
                info = it
                if (it.userPalettes > 0 && !userPalettesLoaded) link.send(Messages.simple(Msg.GET_USER_PALETTES))
                rememberSize(it.columns, it.rows)
            }
            Msg.EFFECTS -> {
                Parsers.namedList(m).forEach { effectParts[it.id] = it }
                effects = effectParts.values.sortedBy { it.id }
            }
            Msg.PALETTES -> builtInPalettes = Parsers.namedList(m)
            Msg.USER_PALETTES -> {
                userPalettes = Parsers.userPalettes(m)
                userPalettesLoaded = true
            }
            Msg.PLAYLIST -> if (!playlistLoaded) {
                val items = Parsers.playlist(m)
                val names = matchNames(items, current?.let { store.playlistNames(it.id) }.orEmpty())
                playlist.clear()
                items.forEachIndexed { i, item -> playlist.add(PlaylistEntry(nextEntryId++, item, names[i])) }
                playlistLoaded = true
            }
            Msg.PONG -> Parsers.pong(m)?.let { telemetry = it.second }
            Msg.ACK -> if (m.size >= 3 && m[2].toInt() != 0) {
                refusals.tryEmit(m[1].toInt() and 255)
                toast(
                    when (m[2].toInt()) {
                        1 if (m[1].toInt() == Msg.SET_GRID) -> "The device refused that size. Firmware before 1.1.0 stops at 1024 LEDs, update it for more."
                        3 -> "The device does not have enough memory for that many LEDs."
                        1 -> "The device did not accept that value."
                        2 -> "The device does not support that."
                        else -> "The device refused (error ${m[2]})."
                    }
                )
            }
        }
    }

    private fun rememberSize(columns: Int, rows: Int) {
        val cur = current ?: return
        if (cur.width == columns && cur.height == rows) return
        val updated = cur.copy(width = columns, height = rows)
        current = updated
        val i = devices.indexOfFirst { it.id == cur.id }
        if (i >= 0) devices[i] = updated
        store.save(devices.toList())
    }

    private fun merge(new: DeviceState): DeviceState {
        val now = SystemClock.uptimeMillis()
        fun recent(p: Int) = now - (touched[p] ?: 0L) < 900
        var s = new
        if (recent(Param.BRIGHTNESS)) s = s.copy(brightness = state.brightness)
        if (recent(Param.SPEED)) s = s.copy(speed = state.speed)
        if (recent(Param.INTENSITY)) s = s.copy(intensity = state.intensity)
        if (recent(Param.FPS)) s = s.copy(fps = state.fps)
        if (recent(Param.TRANSITION)) s = s.copy(transitionMs = state.transitionMs)
        if (recent(Param.STREAM_TIMEOUT)) s = s.copy(streamTimeout = state.streamTimeout)
        if (recent(COLORS_KEY)) s = s.copy(colors = state.colors)
        if (recent(BACKGROUND_KEY)) s = s.copy(background = state.background)
        return s
    }

    private fun applyLocal(param: Int, value: Int) {
        val s = state
        fun flag(bit: Int, on: Boolean) = if (on) s.flags or bit else s.flags and bit.inv()
        state = when (param) {
            Param.POWER -> s.copy(power = value != 0)
            Param.BRIGHTNESS -> s.copy(brightness = value)
            Param.MODE -> s.copy(mode = value)
            Param.EFFECT -> s.copy(effect = value, mode = Mode.EFFECT)
            Param.SPEED -> s.copy(speed = value)
            Param.INTENSITY -> s.copy(intensity = value)
            Param.PALETTE -> s.copy(palette = value, colors = emptyList())
            Param.REVERSE -> s.copy(flags = flag(1, value != 0))
            Param.FPS -> s.copy(fps = value)
            Param.EASING -> s.copy(easing = value)
            Param.GAMMA -> s.copy(flags = flag(2, value != 0))
            Param.ROTATION -> s.copy(rotation = value)
            Param.MIRROR -> s.copy(mirror = value)
            Param.SHUFFLE -> s.copy(flags = flag(4, value != 0))
            Param.TRANSITION -> s.copy(transitionMs = value)
            Param.STREAM_TIMEOUT -> s.copy(streamTimeout = value)
            else -> s
        }
    }

    fun set(param: Int, value: Int) {
        if (param == Param.MODE && value == Mode.PLAYLIST && state.playlistCount == 0) {
            // The device would fall straight back to effect mode, so say why instead.
            toast(
                if (playlist.isEmpty()) "The playlist is empty. Add effects on the Playlist tab, then send it to the device."
                else "The playlist is not on the device yet. Open the Playlist tab and tap Send to device."
            )
            return
        }
        if (param == Param.EFFECT || param == Param.MODE || param == Param.PALETTE) stopLive(sendEnd = true)
        applyLocal(param, value)
        touched[param] = SystemClock.uptimeMillis()
        pending.remove(param)
        link.send(Messages.set(param, value))
    }

    fun slide(param: Int, value: Int) {
        applyLocal(param, value)
        touched[param] = SystemClock.uptimeMillis()
        pending[param] = value
    }

    fun action(param: Int) {
        stopLive(sendEnd = true)
        link.send(Messages.set(param, 0))
    }

    fun slideColors(colors: List<Int>) {
        stopLive(sendEnd = true)
        state = state.copy(colors = colors.take(3))
        touched[COLORS_KEY] = SystemClock.uptimeMillis()
        pendingColors = colors.take(3)
    }

    fun slideBackground(color: Int) {
        stopLive(sendEnd = true)
        state = state.copy(background = color)
        touched[BACKGROUND_KEY] = SystemClock.uptimeMillis()
        pendingBackground = color
    }

    var textForm by mutableStateOf(TextForm())
        private set
    private var shownText: String? = null
    private var textJob: Job? = null

    fun editText(form: TextForm) {
        val restyled = form.copy(text = textForm.text) != textForm
        textForm = form
        val words = shownText ?: return
        if (!restyled || state.mode != Mode.TEXT) return
        textJob?.cancel()
        textJob = viewModelScope.launch {
            delay(150)
            if (state.mode == Mode.TEXT) sendText(textForm.copy(text = words))
        }
    }

    fun showText(form: TextForm = textForm) {
        textJob?.cancel()
        shownText = form.text
        sendText(form)
    }

    private fun sendText(form: TextForm) {
        stopLive(sendEnd = false)
        val speed = form.speed * 255 / 100
        val room = info?.textImage ?: 0
        link.send(
            if (form.font == TextFont.CLASSIC || room == 0) Messages.text(form.text, form.color, form.background, form.size, speed, form.loop)
            else Messages.textImage(form.text, form.color, form.background, form.size, speed, form.loop, form.draw(room))
        )
    }

    fun sendPlaylist() {
        stopLive(sendEnd = true)
        link.send(Messages.playlist(playlist.map { it.item }))
        playlistChanged = false
    }

    fun putPlaylistEntry(id: Long?, item: PlaylistItem, name: String) {
        val i = playlist.indexOfFirst { it.id == id }
        val changed = if (i >= 0) playlist[i].item != item else true
        if (i >= 0) playlist[i] = PlaylistEntry(playlist[i].id, item, name) else playlist.add(PlaylistEntry(nextEntryId++, item, name))
        playlistEdited(changed)
    }

    fun movePlaylistEntry(from: Int, to: Int) {
        if (from !in playlist.indices || to !in playlist.indices) return
        playlist.add(to, playlist.removeAt(from))
        playlistEdited(true)
    }

    fun removePlaylistEntry(id: Long) {
        if (playlist.removeAll { it.id == id }) playlistEdited(true)
    }

    private fun playlistEdited(needsSending: Boolean) {
        if (needsSending) playlistChanged = true
        current?.let { store.savePlaylistNames(it.id, playlist.map { e -> e.item to e.name }) }
    }

    fun savePalette(slot: Int?, name: String, stops: List<Stop>): Boolean {
        val room = info?.userPalettes ?: 0
        val at = slot ?: (0 until room).firstOrNull { s -> userPalettes.none { it.slot == s } }
        if (at == null) {
            toast(if (room == 0) "Update the firmware of the device to 1.2.0 to make palettes." else "The device holds $room palettes. Remove one first.")
            return false
        }
        val palette = UserPalette(at, name, stops)
        userPalettes = (userPalettes.filter { it.slot != at } + palette).sortedBy { it.slot }
        link.send(Messages.palette(at, name, stops))
        if (slot == null) set(Param.PALETTE, palette.id)
        link.send(Messages.simple(Msg.GET_USER_PALETTES))
        return true
    }

    fun deletePalette(slot: Int) {
        val id = UserPalette.FIRST_ID + slot
        userPalettes = userPalettes.filter { it.slot != slot }
        for (i in playlist.indices) if (playlist[i].item.palette == id) playlist[i] = playlist[i].copy(item = playlist[i].item.copy(palette = PALETTE_AUTO))
        link.send(Messages.palette(slot, "", emptyList()))
        link.send(Messages.simple(Msg.GET_USER_PALETTES))
    }

    fun rename(name: String) {
        val name = name.trim()
        link.send(Messages.name(name))
        link.send(Messages.simple(Msg.GET_INFO))
        current?.let { cur ->
            val updated = cur.copy(name = name)
            val i = devices.indexOfFirst { it.id == cur.id }
            if (i >= 0) devices[i] = updated
            current = updated
            store.save(devices.toList())
        }
    }

    fun setGrid(columns: Int, rows: Int, layout: Int) {
        link.send(Messages.grid(columns, rows, layout))
        link.send(Messages.simple(Msg.GET_INFO))
    }

    fun setLeds(pin: Int, order: Int, white: Boolean) {
        link.send(Messages.leds(pin, order, white))
        link.send(Messages.simple(Msg.GET_INFO))
    }

    fun saveNow() {
        link.send(Messages.simple(Msg.SAVE))
    }

    fun reboot() {
        link.send(Messages.simple(Msg.REBOOT))
    }

    fun setWifi(ssid: String, password: String) {
        link.send(Messages.wifi(ssid, password))
        toast("The device is restarting to join $ssid. It will be found again once the phone is on that network.")
    }

    fun rotateKey() {
        val cur = current ?: return
        val key = SpxCrypto.randomKey()
        link.send(Messages.key(key))
        viewModelScope.launch {
            delay(600)
            val updated = cur.copy(key = key)
            val i = devices.indexOfFirst { it.id == cur.id }
            if (i >= 0) devices[i] = updated
            store.save(devices.toList())
            connect(updated)
            toast("New key made. Other phones must pair again.")
        }
    }

    fun factoryReset() {
        link.send(Messages.simple(Msg.FACTORY_RESET))
        current?.let { forget(it) }
        toast("The device was reset and shows a new PIN")
    }

    fun streamLive(on: Boolean) {
        followStrokes = on
        if (on) startLive() else stopLive(sendEnd = true)
    }

    fun painted() {
        stopPlaying()
        if (followStrokes) startLive()
    }

    private var followStrokes = true
    private val frameLock = Any()

    private fun startLive() {
        if (live) return
        if (!isOnline) {
            liveAgain = true
            return
        }
        liveAgain = false
        live = true
        paint.dirty = true
        liveJob = viewModelScope.launch(Dispatchers.Default) {
            var last = 0L
            while (live) {
                val now = SystemClock.uptimeMillis()
                if (paint.dirty || now - last > minOf(900, state.streamTimeout * 250)) {
                    paint.dirty = false
                    last = now
                    sendFrame { live }
                }
                val rest = maxOf(25L, paint.pixels.size / 25L) - (SystemClock.uptimeMillis() - last)
                delay(rest.coerceAtLeast(4))
            }
        }
    }

    private fun stopLive(sendEnd: Boolean) {
        stopPlaying()
        liveAgain = false
        if (!live) return
        pauseLive()
        if (sendEnd && isOnline) link.send(Messages.simple(Msg.STREAM_END))
    }

    private fun pauseLive() {
        synchronized(frameLock) { live = false }
        liveJob?.cancel()
    }

    fun leaveStream() {
        if (live) stopLive(sendEnd = true) else if (isOnline) link.send(Messages.simple(Msg.STREAM_END))
    }

    fun sendPictureOnce() {
        if (isOnline) viewModelScope.launch(Dispatchers.Default) { sendFrame { true } }
    }

    private suspend fun sendFrame(wanted: () -> Boolean) {
        val px = paint.pixels.copyOf()
        var at = 0
        var sent = 0
        while (at < px.size) {
            val n = minOf(400, px.size - at)
            val packet = Messages.pixels(at, px, at, n, show = at + n >= px.size)
            synchronized(frameLock) {
                if (!wanted()) return
                link.send(packet)
            }
            at += n
            if (++sent % 3 == 0 && at < px.size) delay(5)
        }
    }

    fun fillAll(color: Int) {
        paint.fill(color)
        painted()
        if (!live && isOnline) link.send(Messages.fill(color))
    }

    var importing by mutableStateOf(false)
        private set

    var clip by mutableStateOf<Clip?>(null)
        private set
    var clipProgress by mutableFloatStateOf(0f)
        private set

    var playing by mutableStateOf(false)
        private set
    private var clipJob: Job? = null
    private var playJob: Job? = null

    fun openClip(uri: Uri) {
        cancelImport()
        importing = true
        clipJob = viewModelScope.launch {
            val read = try {
                ClipReader(getApplication()).read(uri) { clipProgress = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            clip = read
            if (read == null) {
                importing = false
                toast("Could not read that file")
            }
        }
    }

    fun cancelImport() {
        clipJob?.cancel()
        importing = false
        clip = null
        clipProgress = 0f
    }

    fun useClip(placement: Placement) {
        val chosen = Placed(clip ?: return, placement)
        cancelImport()
        stopPlaying()
        placed = chosen
        if (!chosen.clip.animated) {
            refit()
            if (followStrokes) startLive()
            return
        }
        playing = true
        startLive()
        playJob = viewModelScope.launch {
            var i = 0
            var next = SystemClock.uptimeMillis()
            while (true) {
                paint.show(chosen.render(i))
                next = maxOf(next + chosen.clip.delays[i], SystemClock.uptimeMillis())
                delay(next - SystemClock.uptimeMillis())
                i = (i + 1) % chosen.clip.frames.size
            }
        }
    }

    private class Placed(val clip: Clip, val placement: Placement)

    private var placed: Placed? = null

    private suspend fun Placed.render(frame: Int): IntArray {
        val w = paint.width
        val h = paint.height
        val background = paint.background
        return withContext(Dispatchers.Default) { clip.render(frame, w, h, placement, background) }
    }

    private fun refit() {
        val still = placed?.takeIf { !it.clip.animated } ?: return
        playJob?.cancel()
        playJob = viewModelScope.launch { paint.show(still.render(0)) }
    }

    fun changeBackground(color: Int) {
        paint.changeBackground(color)
        if (placed == null) painted() else {
            refit()
            if (followStrokes) startLive()
        }
    }

    fun stopPlaying() {
        playJob?.cancel()
        playing = false
        placed = null
    }

    override fun onCleared() {
        link.close()
    }

    private companion object {
        const val COLORS_KEY = 100
        const val BACKGROUND_KEY = 101
    }
}
