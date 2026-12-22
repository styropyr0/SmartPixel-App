package com.matrix.smartpixel

import com.matrix.smartpixel.data.Stop
import com.matrix.smartpixel.data.TextImage
import com.matrix.smartpixel.data.UserPalette
import com.matrix.smartpixel.net.Announcement
import com.matrix.smartpixel.net.DeviceState
import com.matrix.smartpixel.net.LinkState
import com.matrix.smartpixel.net.Messages
import com.matrix.smartpixel.net.Mode
import com.matrix.smartpixel.net.Msg
import com.matrix.smartpixel.net.PairResult
import com.matrix.smartpixel.net.Pairing
import com.matrix.smartpixel.net.Param
import com.matrix.smartpixel.net.Parsers
import com.matrix.smartpixel.net.PlaylistItem
import com.matrix.smartpixel.net.SpxCrypto
import com.matrix.smartpixel.net.SpxLink
import com.matrix.smartpixel.net.Transport
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

class EndToEndTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var process: Process? = null
    private val stdout = LinkedBlockingQueue<String>()
    private val key = SpxCrypto.randomKey()
    private val inbox = ConcurrentLinkedQueue<ByteArray>()
    private var pin = ""

    @Before
    fun startHost() {
        val exe = System.getenv("SPX_HOST_EXE")
        assumeTrue("SPX_HOST_EXE is not set", exe != null && File(exe).exists())
        process = ProcessBuilder(exe, SpxCrypto.keyToCode(key)).redirectErrorStream(true).start()
        val reader = process!!.inputStream.bufferedReader()
        Thread { reader.forEachLine { stdout.add(it) } }.apply { isDaemon = true }.start()
        val pinLine = stdout.poll(10, TimeUnit.SECONDS)
        assertTrue("host did not print a PIN: $pinLine", pinLine != null && pinLine.startsWith("PIN "))
        pin = pinLine!!.removePrefix("PIN ").trim()
        assertEquals("READY", stdout.poll(10, TimeUnit.SECONDS))
    }

    @After
    fun stopHost() {
        scope.cancel()
        process?.destroy()
    }

    private fun await(what: String, timeoutMs: Long = 6000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError("Timed out waiting for $what")
    }

    private fun hostState(): List<Int> {
        process!!.outputStream.apply { write("state\n".toByteArray()); flush() }
        val line = stdout.poll(5, TimeUnit.SECONDS) ?: throw AssertionError("host did not answer")
        return line.removePrefix("STATE ").split(" ").map { it.toInt() }
    }

    private fun lastOf(type: Int): ByteArray? = inbox.toList().lastOrNull { (it[0].toInt() and 255) == type }

    private fun connected(transport: Transport, withKey: ByteArray = key): SpxLink {
        val link = SpxLink(scope)
        scope.launch { link.incoming.collect { inbox.add(it) } }
        link.connect("127.0.0.1", transport, withKey)
        await("the link to come online") { link.state.value == LinkState.ONLINE }
        return link
    }

    private fun exercise(transport: Transport) {
        inbox.clear()
        val link = connected(transport)

        link.send(Messages.simple(Msg.GET_INFO))
        link.send(Messages.simple(Msg.GET_STATE))
        link.send(Messages.simple(Msg.GET_EFFECTS))
        link.send(Messages.simple(Msg.GET_PALETTES))
        await("info, state, effects and palettes") {
            lastOf(Msg.INFO) != null && lastOf(Msg.STATE) != null && lastOf(Msg.EFFECTS) != null && lastOf(Msg.PALETTES) != null
        }
        val info = Parsers.info(lastOf(Msg.INFO)!!)!!
        assertEquals(16, info.columns)
        assertEquals(16, info.rows)
        assertTrue(info.enabledEffects.size > 10)
        val effects = inbox.filter { (it[0].toInt() and 255) == Msg.EFFECTS }.flatMap { Parsers.namedList(it) }
        assertEquals(info.enabledEffects, effects.map { it.id }.toSet())
        assertTrue(effects.all { it.name.isNotBlank() })
        val palettes = Parsers.namedList(lastOf(Msg.PALETTES)!!)
        assertEquals(info.paletteCount, palettes.size)
        val first: DeviceState = Parsers.state(lastOf(Msg.STATE)!!)!!
        assertTrue(first.power)
        assertEquals(16, first.width)

        link.send(Messages.set(Param.BRIGHTNESS, 77))
        await("the new brightness") { inbox.mapNotNull { if ((it[0].toInt() and 255) == Msg.STATE) Parsers.state(it) else null }.any { it.brightness == 77 } }
        assertEquals(77, hostState()[1])

        val effect = effects.last().id
        link.send(Messages.set(Param.EFFECT, effect))
        await("the effect") { inbox.mapNotNull { if ((it[0].toInt() and 255) == Msg.STATE) Parsers.state(it) else null }.any { it.effect == effect } }

        link.send(Messages.colors(listOf(0xFF0000, 0x00FF00)))
        await("the colors") {
            inbox.mapNotNull { if ((it[0].toInt() and 255) == Msg.STATE) Parsers.state(it) else null }.any { it.colors == listOf(0xFF0000, 0x00FF00) }
        }

        val items = listOf(PlaylistItem(effects.first().id, 5, 100, 120, 255), PlaylistItem(effect, 9, 30, 40, 1))
        link.send(Messages.playlist(items))
        await("the playlist mode") { inbox.mapNotNull { if ((it[0].toInt() and 255) == Msg.STATE) Parsers.state(it) else null }.any { it.mode == Mode.PLAYLIST && it.playlistCount == 2 } }
        link.send(Messages.simple(Msg.GET_PLAYLIST))
        await("the playlist") { lastOf(Msg.PLAYLIST) != null }
        assertEquals(items, Parsers.playlist(lastOf(Msg.PLAYLIST)!!))

        val mine = UserPalette(3, "Mine", listOf(Stop(0, 0xFF0000), Stop(90, 0x00FF00), Stop(255, 0x0000FF)))
        assertEquals(8, info.userPalettes)
        link.send(Messages.palette(mine.slot, mine.name, mine.stops))
        link.send(Messages.set(Param.PALETTE, mine.id))
        await("the palette to be used") { lastOf(Msg.STATE)?.let { Parsers.state(it) }?.palette == mine.id }
        link.send(Messages.simple(Msg.GET_USER_PALETTES))
        await("the palettes of the user") { lastOf(Msg.USER_PALETTES) != null }
        assertEquals(listOf(mine), Parsers.userPalettes(lastOf(Msg.USER_PALETTES)!!))

        link.send(Messages.text("HELLO", 0xFFFFFF, 0, 1, 128, true))
        await("text mode") { hostState()[2] == Mode.TEXT }

        assertEquals(1280, info.textImage)
        link.send(Messages.set(Param.EFFECT, effect))
        await("the effect again") { hostState()[2] == Mode.EFFECT }
        link.send(Messages.textImage("Hi", 0xFFFFFF, 0, 1, 255, true, TextImage.of(40, 8) { _, _ -> true }))
        await("the text in a font of the phone") { hostState().let { it[2] == Mode.TEXT && it[3] == 128 } }

        link.send(Messages.fill(0x123456))
        await("stream mode") { hostState().let { it[2] == Mode.STREAM && it[3] == 256 } }
        val pic = IntArray(256) { if (it % 2 == 0) 0xFF00FF else 0 }
        for (at in 0 until 256 step 100) link.send(Messages.pixels(at, pic, at, minOf(100, 256 - at), at + 100 >= 256))
        await("the picture") { hostState().let { it[2] == Mode.STREAM && it[3] == 128 } }

        link.send(Messages.simple(Msg.STREAM_END))
        await("the animation to return") { hostState()[2] != Mode.STREAM }

        link.send(Messages.set(Param.FPS, 0))
        await("the refusal") { lastOf(Msg.ACK) != null }
        assertEquals(1, lastOf(Msg.ACK)!![2].toInt())

        link.send(Messages.name("Kitchen"))
        link.send(Messages.simple(Msg.GET_INFO))
        await("the new name") { inbox.filter { (it[0].toInt() and 255) == Msg.INFO }.mapNotNull { Parsers.info(it) }.any { it.name == "Kitchen" } }
        link.close()
    }

    @Test
    fun everythingWorksOverUdp() = exercise(Transport.UDP)

    @Test
    fun everythingWorksOverTcp() = exercise(Transport.TCP)

    @Test
    fun aWrongCodeIsReported() {
        val link = SpxLink(scope)
        link.connect("127.0.0.1", Transport.UDP, SpxCrypto.randomKey())
        await("the wrong code to be noticed", 12000) { link.state.value == LinkState.WRONG_CODE }
        assertNotNull(link.error.value)
        link.close()
    }

    @Test
    fun theBoardAnswersDiscoveryWithoutAKey() {
        DatagramSocket().use { socket ->
            socket.soTimeout = 3000
            val nonce = SpxCrypto.randomBytes(8)
            val request = byteArrayOf(SpxCrypto.MAGIC, SpxCrypto.DISCOVER) + nonce
            socket.send(DatagramPacket(request, request.size, InetAddress.getByName("127.0.0.1"), 4210))
            val buf = ByteArray(512)
            val dp = DatagramPacket(buf, buf.size)
            socket.receive(dp)
            val a: Announcement = Parsers.announce(buf, dp.length, "127.0.0.1", nonce)!!
            assertEquals(16, a.width)
            assertEquals(16, a.height)
            assertTrue(a.unpaired)
            assertTrue(a.name.isNotBlank())
            assertEquals("DE:00:00:00:00:01", a.id)
        }
    }

    @Test
    fun pairingWithThePinGivesTheKeyThatWorks() {
        val result = runBlocking { Pairing.run("127.0.0.1", pin) }
        assertTrue("pairing failed: $result", result is PairResult.Success)
        val got = (result as PairResult.Success).key
        assertTrue(got.contentEquals(key))
        val link = connected(Transport.UDP, got)
        link.close()
    }

    @Test
    fun aWrongPinIsRefusedAndTheThirdOneMakesANewPin() {
        val wrong = if (pin.last() == '9') pin.dropLast(1) + "0" else pin.dropLast(1) + (pin.last() + 1)
        val first = runBlocking { Pairing.run("127.0.0.1", wrong) }
        assertTrue("first: $first", first is PairResult.WrongPin && first.left == 2)
        Thread.sleep(500)
        val second = runBlocking { Pairing.run("127.0.0.1", wrong) }
        assertTrue("second: $second", second is PairResult.WrongPin && second.left == 1)
        Thread.sleep(500)
        val third = runBlocking { Pairing.run("127.0.0.1", wrong) }
        assertTrue("third: $third", third == PairResult.NewPin)
        Thread.sleep(500)
        val old = runBlocking { Pairing.run("127.0.0.1", pin) }
        assertTrue("the old PIN must not work after a new one was made: $old", old !is PairResult.Success)
    }

    @Test
    fun pairingNobodyListensToTimesOut() {
        val r = runBlocking { Pairing.run("127.0.0.1", "123456", port = 4999, timeoutMs = 700) }
        assertEquals(PairResult.NoAnswer, r)
    }
}
