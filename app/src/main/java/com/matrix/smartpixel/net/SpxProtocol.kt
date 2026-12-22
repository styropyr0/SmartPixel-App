package com.matrix.smartpixel.net

import com.matrix.smartpixel.data.Stop
import com.matrix.smartpixel.data.TextImage
import com.matrix.smartpixel.data.UserPalette

object Msg {
    const val PING = 0x01
    const val GET_INFO = 0x02
    const val GET_STATE = 0x03
    const val GET_EFFECTS = 0x04
    const val GET_PALETTES = 0x05
    const val GET_PLAYLIST = 0x06
    const val GET_USER_PALETTES = 0x07
    const val SET = 0x10
    const val SET_COLORS = 0x11
    const val SET_BACKGROUND = 0x12
    const val SET_TEXT = 0x13
    const val SET_PLAYLIST = 0x14
    const val SAVE = 0x15
    const val SET_NAME = 0x16
    const val SET_WIFI = 0x17
    const val REBOOT = 0x18
    const val SET_KEY = 0x19
    const val FACTORY_RESET = 0x1A
    const val SET_GRID = 0x1B
    const val SET_LEDS = 0x1C
    const val OPEN_PAIRING = 0x1D
    const val SET_PALETTE = 0x1E
    const val SET_TEXT_IMAGE = 0x1F
    const val PIXELS = 0x20
    const val FILL = 0x21
    const val STREAM_END = 0x22

    const val PONG = 0x81
    const val INFO = 0x82
    const val STATE = 0x83
    const val EFFECTS = 0x84
    const val PALETTES = 0x85
    const val PLAYLIST = 0x86
    const val USER_PALETTES = 0x87
    const val ACK = 0x8F
}

object Param {
    const val POWER = 1
    const val BRIGHTNESS = 2
    const val MODE = 3
    const val EFFECT = 4
    const val SPEED = 5
    const val INTENSITY = 6
    const val PALETTE = 7
    const val REVERSE = 8
    const val FPS = 9
    const val EASING = 10
    const val GAMMA = 11
    const val ROTATION = 12
    const val MIRROR = 13
    const val SHUFFLE = 14
    const val TRANSITION = 15
    const val STREAM_TIMEOUT = 16
    const val NEXT = 17
    const val PREVIOUS = 18
    const val RANDOM = 19
}

object Mode {
    const val EFFECT = 0
    const val PLAYLIST = 1
    const val STREAM = 2
    const val TEXT = 3
}

object Layout {
    const val COL_MAJOR = 4
    const val ZIGZAG = 8
    const val START_MASK = 3

    fun make(start: Int, columnMajor: Boolean, zigzag: Boolean) =
        (start and START_MASK) or (if (columnMajor) COL_MAJOR else 0) or (if (zigzag) ZIGZAG else 0)
}

object GridLimits {
    const val MAX_LEDS = 65535
    const val MAX_SIDE = 32767

    fun fits(columns: Int, rows: Int) =
        columns in 1..MAX_SIDE && rows in 1..MAX_SIDE && columns.toLong() * rows <= MAX_LEDS
}

val EASING_NAMES = listOf(
    "Linear", "In quad", "Out quad", "In-out quad", "In cubic", "Out cubic", "In-out cubic", "In sine", "Out sine",
    "In-out sine", "In expo", "Out expo", "In-out expo", "In back", "Out back", "In-out back", "In elastic", "Out elastic",
    "In-out elastic", "In bounce", "Out bounce", "In-out bounce"
)

val COLOR_ORDERS = listOf("GRB", "RGB", "BRG", "RBG", "GBR", "BGR")

data class NamedItem(val id: Int, val name: String)

data class PlaylistItem(val effect: Int, val seconds: Int, val speed: Int, val intensity: Int, val palette: Int)

data class DeviceState(
    val mode: Int = 0,
    val power: Boolean = true,
    val brightness: Int = 128,
    val effect: Int = 0,
    val speed: Int = 128,
    val intensity: Int = 128,
    val palette: Int = 0,
    val fps: Int = 30,
    val flags: Int = 0,
    val easing: Int = 0,
    val rotation: Int = 0,
    val mirror: Int = 0,
    val colors: List<Int> = emptyList(),
    val background: Int = 0,
    val transitionMs: Int = 800,
    val streamTimeout: Int = 2,
    val playlistCount: Int = 0,
    val playlistIndex: Int = 0,
    val width: Int = 16,
    val height: Int = 16
) {
    val reverse get() = flags and 1 != 0
    val gamma get() = flags and 2 != 0
    val shuffle get() = flags and 4 != 0
}

data class DeviceInfo(
    val protocol: Int,
    val columns: Int,
    val rows: Int,
    val layout: Int,
    val rgbw: Boolean,
    val canChangeLeds: Boolean,
    val id: String,
    val firmware: String,
    val name: String,
    val effectCount: Int,
    val enabledEffects: Set<Int>,
    val paletteCount: Int,
    val easingCount: Int,
    val maxPlaylist: Int,
    val pin: Int,
    val colorOrder: Int,
    val userPalettes: Int = 0,
    val paletteStops: Int = 0,
    val textImage: Int = 0
) {
    val needsSize get() = columns == 1 && rows == 1
}

data class Telemetry(val uptimeSeconds: Long, val rssi: Int, val freeHeap: Int, val clients: Int, val latencyMs: Int)

data class Announcement(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val unpaired: Boolean,
    val rgbw: Boolean,
    val accessPoint: Boolean,
    val pairing: Boolean,
    val host: String
)

class Reader(private val data: ByteArray, private var at: Int = 0) {
    var ok = true
        private set

    val left get() = data.size - at

    fun u8(): Int {
        if (at >= data.size) {
            ok = false
            return 0
        }
        return data[at++].toInt() and 255
    }

    fun u16() = (u8() shl 8) or u8()

    fun u32() = (u16().toLong() shl 16) or u16().toLong()

    fun bytes(n: Int): ByteArray {
        if (left < n) {
            ok = false
            return ByteArray(n)
        }
        return data.copyOfRange(at, at + n).also { at += n }
    }

    fun str(): String {
        val n = u8()
        return String(bytes(n), Charsets.UTF_8)
    }

    fun rgb(): Int = (u8() shl 16) or (u8() shl 8) or u8()
}

class Builder(type: Int) {
    private val out = java.io.ByteArrayOutputStream()

    init {
        out.write(type)
    }

    fun u8(v: Int) = apply { out.write(v and 255) }

    fun u16(v: Int) = apply {
        out.write((v ushr 8) and 255)
        out.write(v and 255)
    }

    fun rgb(v: Int) = apply {
        out.write((v ushr 16) and 255)
        out.write((v ushr 8) and 255)
        out.write(v and 255)
    }

    fun str(s: String, max: Int = 255) = apply {
        val b = s.toByteArray(Charsets.UTF_8).let { if (it.size > max) it.copyOf(max) else it }
        out.write(b.size)
        out.write(b)
    }

    fun bytes(b: ByteArray) = apply { out.write(b) }

    fun build(): ByteArray = out.toByteArray()
}

object Messages {
    fun simple(type: Int) = Builder(type).build()

    fun ping(token: Int) = Builder(Msg.PING).u16(token ushr 16).u16(token).build()

    fun set(param: Int, value: Int): ByteArray {
        val b = Builder(Msg.SET).u8(param)
        if (param == Param.TRANSITION) b.u16(value) else b.u8(value)
        return b.build()
    }

    fun colors(colors: List<Int>): ByteArray {
        val b = Builder(Msg.SET_COLORS).u8(colors.size.coerceAtMost(3))
        colors.take(3).forEach { b.rgb(it) }
        return b.build()
    }

    fun background(color: Int) = Builder(Msg.SET_BACKGROUND).rgb(color).build()

    fun text(text: String, color: Int, background: Int, size: Int, speed: Int, loop: Boolean) =
        Builder(Msg.SET_TEXT).u8(if (loop) 1 else 0).u8(size).u8(speed).rgb(color).rgb(background).str(text, 63).build()

    fun textImage(text: String, color: Int, background: Int, size: Int, speed: Int, loop: Boolean, image: TextImage) =
        Builder(Msg.SET_TEXT_IMAGE).u8(if (loop) 1 else 0).u8(size).u8(speed).rgb(color).rgb(background).str(text, 63)
            .u8(image.scale).u8(image.height).u16(image.width).bytes(image.bits).build()

    fun playlist(items: List<PlaylistItem>): ByteArray {
        val b = Builder(Msg.SET_PLAYLIST).u8(items.size)
        items.forEach { b.u8(it.effect).u16(it.seconds).u8(it.speed).u8(it.intensity).u8(it.palette) }
        return b.build()
    }

    fun palette(slot: Int, name: String, stops: List<Stop>): ByteArray {
        val b = Builder(Msg.SET_PALETTE).u8(slot).u8(stops.size)
        if (stops.isEmpty()) return b.build()
        stops.forEach { b.u8(it.position).rgb(it.color) }
        return b.str(name, 19).build()
    }

    fun name(name: String) = Builder(Msg.SET_NAME).str(name, 23).build()

    fun wifi(ssid: String, password: String) = Builder(Msg.SET_WIFI).str(ssid, 32).str(password, 64).build()

    fun key(key: ByteArray) = Builder(Msg.SET_KEY).bytes(key).build()

    fun grid(columns: Int, rows: Int, layout: Int) = Builder(Msg.SET_GRID).u16(columns).u16(rows).u8(layout).build()

    fun leds(pin: Int, order: Int, white: Boolean) = Builder(Msg.SET_LEDS).u8(pin).u8(order).u8(if (white) 1 else 0).build()

    fun fill(color: Int, show: Boolean = true) = Builder(Msg.FILL).u8(if (show) 1 else 0).rgb(color).build()

    fun pixels(start: Int, colors: IntArray, from: Int, count: Int, show: Boolean): ByteArray {
        val b = Builder(Msg.PIXELS).u8(if (show) 1 else 0).u16(start).u16(count)
        for (i in from until from + count) b.rgb(colors[i])
        return b.build()
    }
}

object Parsers {
    fun state(m: ByteArray): DeviceState? {
        val r = Reader(m, 1)
        val mode = r.u8()
        val power = r.u8()
        val brightness = r.u8()
        val effect = r.u8()
        val speed = r.u8()
        val intensity = r.u8()
        val palette = r.u8()
        val fps = r.u8()
        val flags = r.u8()
        val easing = r.u8()
        val rotation = r.u8()
        val mirror = r.u8()
        val count = r.u8()
        val all = List(3) { r.rgb() }
        val bg = r.rgb()
        val transition = r.u16()
        val timeout = r.u8()
        val playlistCount = r.u8()
        val playlistIndex = r.u8()
        val w = r.u16()
        val h = r.u16()
        if (!r.ok || w == 0 || h == 0) return null
        return DeviceState(
            mode, power != 0, brightness, effect, speed, intensity, palette, fps, flags, easing, rotation, mirror,
            all.take(count.coerceAtMost(3)), bg, transition, timeout, playlistCount, playlistIndex, w, h
        )
    }

    fun info(m: ByteArray): DeviceInfo? {
        val r = Reader(m, 1)
        val proto = r.u8()
        val cols = r.u16()
        val rows = r.u16()
        val layout = r.u8()
        val flags = r.u8()
        val id = r.bytes(6).joinToString(":") { "%02X".format(it) }
        val firmware = r.str()
        val name = r.str()
        val effectCount = r.u8()
        val bitmap = r.bytes(8)
        val palettes = r.u8()
        val easings = r.u8()
        val maxPlaylist = r.u8()
        val pin = r.u8()
        val order = r.u8()
        if (!r.ok) return null
        val userPalettes = if (r.left >= 2) r.u8() else 0
        val paletteStops = if (userPalettes > 0) r.u8() else 0
        val textImage = if (r.left >= 2) r.u16() else 0
        val enabled = (0 until effectCount.coerceAtMost(64)).filter { bitmap[it shr 3].toInt() and (1 shl (it and 7)) != 0 }.toSet()
        return DeviceInfo(proto, cols, rows, layout, flags and 1 != 0, flags and 2 != 0, id, firmware, name, effectCount, enabled, palettes, easings, maxPlaylist, pin, order, userPalettes, paletteStops, textImage)
    }

    fun namedList(m: ByteArray, hasCountFirst: Boolean = true): List<NamedItem> {
        val r = Reader(m, 1)
        val n = if (hasCountFirst) r.u8() else 0
        val out = ArrayList<NamedItem>()
        for (i in 0 until n) {
            val id = r.u8()
            val name = r.str()
            if (!r.ok) break
            out += NamedItem(id, name)
        }
        return out
    }

    fun playlist(m: ByteArray): List<PlaylistItem> {
        val r = Reader(m, 1)
        val n = r.u8()
        val out = ArrayList<PlaylistItem>()
        for (i in 0 until n) {
            val item = PlaylistItem(r.u8(), r.u16(), r.u8(), r.u8(), r.u8())
            if (!r.ok) break
            out += item
        }
        return out
    }

    fun userPalettes(m: ByteArray): List<UserPalette> {
        val r = Reader(m, 1)
        val out = ArrayList<UserPalette>()
        for (i in 0 until r.u8()) {
            val slot = r.u8()
            val stops = List(r.u8()) { Stop(r.u8(), r.rgb()) }
            val name = r.str()
            if (!r.ok) break
            out += UserPalette(slot, name, stops)
        }
        return out
    }

    fun pong(m: ByteArray): Pair<Int, Telemetry>? {
        val r = Reader(m, 1)
        val token = ((r.u16() shl 16) or r.u16())
        val uptime = r.u32()
        val rssi = r.u8().toByte().toInt()
        val heap = r.u16()
        val clients = r.u8()
        if (!r.ok) return null
        return token to Telemetry(uptime, rssi, heap, clients, 0)
    }

    fun announce(packet: ByteArray, length: Int, host: String, nonce: ByteArray): Announcement? {
        if (length < 2 + 8 + 6 + 1 + 4 + 1 + 1 || packet[0] != SpxCrypto.MAGIC || packet[1] != SpxCrypto.ANNOUNCE) return null
        if (!packet.copyOfRange(2, 10).contentEquals(nonce)) return null
        val r = Reader(packet.copyOf(length), 10)
        val id = r.bytes(6).joinToString(":") { "%02X".format(it) }
        r.u8()
        val w = r.u16()
        val h = r.u16()
        val flags = r.u8()
        val name = r.str()
        if (!r.ok) return null
        return Announcement(id, name, w, h, flags and 1 != 0, flags and 2 != 0, flags and 4 != 0, flags and 8 != 0, host)
    }
}
