package com.matrix.smartpixel.net

import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class Transport(val label: String) { UDP("UDP"), TCP("TCP") }

enum class LinkState {
    IDLE,
    CONNECTING,
    ONLINE,
    RECONNECTING,

    WRONG_CODE,
    UNREACHABLE
}

const val UDP_PORT = 4210
const val TCP_PORT = 4211

private class KeyRejected : IOException("The pairing code was not accepted")

private interface PacketPipe : AutoCloseable {
    fun send(packet: ByteArray)

    fun receive(): ByteArray?
}

private class UdpPipe(host: String, private val port: Int) : PacketPipe {
    private val address: InetAddress = InetAddress.getByName(host)
    private val socket = DatagramSocket().apply { soTimeout = 200 }
    private val buffer = ByteArray(2048)

    override fun send(packet: ByteArray) {
        socket.send(DatagramPacket(packet, packet.size, address, port))
    }

    override fun receive(): ByteArray? {
        val dp = DatagramPacket(buffer, buffer.size)
        try {
            socket.receive(dp)
        } catch (e: SocketTimeoutException) {
            return null
        }
        if (dp.address != address) return null
        return buffer.copyOf(dp.length)
    }

    override fun close() = socket.close()
}

private class TcpPipe(host: String, port: Int) : PacketPipe {
    private val socket = Socket()
    private val input by lazy { socket.getInputStream() }
    private val output by lazy { socket.getOutputStream() }
    private var pending = ByteArray(0)
    private val chunk = ByteArray(2048)

    init {
        socket.tcpNoDelay = true
        socket.connect(InetSocketAddress(host, port), 3000)
        socket.soTimeout = 200
    }

    @Synchronized
    override fun send(packet: ByteArray) {
        val framed = ByteArray(packet.size + 2)
        framed[0] = (packet.size ushr 8).toByte()
        framed[1] = packet.size.toByte()
        System.arraycopy(packet, 0, framed, 2, packet.size)
        output.write(framed)
        output.flush()
    }

    override fun receive(): ByteArray? {
        frame()?.let { return it }
        val n = try {
            input.read(chunk)
        } catch (e: SocketTimeoutException) {
            return null
        }
        if (n < 0) throw IOException("The device closed the connection")
        pending += chunk.copyOf(n)
        return frame()
    }

    private fun frame(): ByteArray? {
        if (pending.size < 2) return null
        val len = ((pending[0].toInt() and 255) shl 8) or (pending[1].toInt() and 255)
        if (len == 0 || len > 1400) throw IOException("Bad frame from the device")
        if (pending.size < 2 + len) return null
        val packet = pending.copyOfRange(2, 2 + len)
        pending = pending.copyOfRange(2 + len, pending.size)
        return packet
    }

    override fun close() = socket.close()
}

class SpxLink(private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(LinkState.IDLE)
    val state: StateFlow<LinkState> = _state.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _latency = MutableStateFlow(0)
    val latencyMs: StateFlow<Int> = _latency.asStateFlow()

    private val _incoming = MutableSharedFlow<ByteArray>(extraBufferCapacity = 128)
    val incoming: SharedFlow<ByteArray> = _incoming.asSharedFlow()

    private var outbox = Channel<ByteArray>(256, BufferOverflow.DROP_OLDEST)
    private var job: Job? = null

    fun connect(host: String, transport: Transport, key: ByteArray) {
        close()
        outbox = Channel(256, BufferOverflow.DROP_OLDEST)
        _state.value = LinkState.CONNECTING
        _error.value = null
        job = scope.launch(Dispatchers.IO) {
            var wasOnline = false
            var misses = 0
            while (isActive) {
                try {
                    session(host, transport, key) { wasOnline = true; misses = 0 }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: KeyRejected) {
                    _error.value = e.message
                    _state.value = LinkState.WRONG_CODE
                    return@launch
                } catch (e: Exception) {
                    _error.value = e.message ?: e.javaClass.simpleName
                }
                _state.value = if (wasOnline) LinkState.RECONNECTING else LinkState.UNREACHABLE
                misses++
                delay(if (wasOnline) 1000L else minOf(2500L * misses, 10000L))
            }
        }
    }

    fun send(message: ByteArray) {
        outbox.trySend(message)
    }

    fun close() {
        job?.cancel()
        job = null
        outbox.close()
        _state.value = LinkState.IDLE
    }

    private fun openPipe(host: String, transport: Transport): PacketPipe =
        if (transport == Transport.TCP) TcpPipe(host, TCP_PORT) else UdpPipe(host, UDP_PORT)

    private suspend fun session(host: String, transport: Transport, master: ByteArray, onOnline: () -> Unit) {
        openPipe(host, transport).use { pipe ->
            val clientNonce = SpxCrypto.randomBytes(8)
            val hello = byteArrayOf(SpxCrypto.MAGIC, SpxCrypto.HELLO) + clientNonce
            var challenge: ByteArray? = null
            for (attempt in 0 until 4) {
                pipe.send(hello)
                val until = System.currentTimeMillis() + 800
                while (System.currentTimeMillis() < until && challenge == null) {
                    val p = pipe.receive() ?: continue
                    if (p.size == 14 && p[0] == SpxCrypto.MAGIC && p[1] == SpxCrypto.CHALLENGE) challenge = p
                }
                if (challenge != null) break
            }
            val c = challenge ?: throw IOException("No answer from $host. Is it on the same network?")
            val serverNonce = c.copyOfRange(2, 10)
            val sid = SpxCrypto.readInt(c, 10)
            val toDevice = SpxCrypto.deriveKey(master, "SPX1c2s", clientNonce, serverNonce, sid)
            val toClient = SpxCrypto.deriveKey(master, "SPX1s2c", clientNonce, serverNonce, sid)
            val counter = AtomicLong(0)
            val replay = ReplayWindow()
            val firstValid = AtomicLong(0)
            val lastRx = AtomicLong(System.currentTimeMillis())
            val pingSent = HashMap<Int, Long>()

            fun sealed(message: ByteArray) =
                SpxCrypto.seal(toDevice, SpxCrypto.DATA_TO_DEVICE, sid, counter.incrementAndGet(), message)

            coroutineScope {
                val receiver = launch {
                    while (isActive) {
                        val p = pipe.receive() ?: continue
                        if (p.size < SpxCrypto.HEADER_SIZE + 1 + SpxCrypto.TAG_SIZE || p[1] != SpxCrypto.DATA_TO_CLIENT) continue
                        if (SpxCrypto.readInt(p, 2) != sid) continue
                        val message = SpxCrypto.open(toClient, p) ?: continue
                        if (!replay.accept(SpxCrypto.readLong(p, 6))) continue
                        lastRx.set(System.currentTimeMillis())
                        if (firstValid.compareAndSet(0, 1)) {
                            _state.value = LinkState.ONLINE
                            _error.value = null
                            onOnline()
                        }
                        if (message.isNotEmpty() && (message[0].toInt() and 255) == Msg.PONG) {
                            Parsers.pong(message)?.let { (token, _) ->
                                val sent = synchronized(pingSent) { pingSent.remove(token) }
                                if (sent != null) _latency.value = (System.currentTimeMillis() - sent).toInt()
                            }
                        }
                        _incoming.emit(message)
                    }
                }
                val sender = launch {
                    for (message in outbox) {
                        if (firstValid.get() == 0L && !isEarlyMessage(message)) continue
                        pipe.send(sealed(message))
                    }
                }
                val keeper = launch {
                    var token = 1
                    var tries = 0
                    while (isActive) {
                        val authenticated = firstValid.get() != 0L
                        val now = System.currentTimeMillis()
                        if (!authenticated) {
                            if (++tries > 5) throw KeyRejected()
                        } else if (now - lastRx.get() > 9000) {
                            throw IOException("Connection to the device lost")
                        }
                        token++
                        synchronized(pingSent) {
                            pingSent[token] = now
                            if (pingSent.size > 8) pingSent.remove(pingSent.keys.first())
                        }
                        pipe.send(sealed(Messages.ping(token)))
                        if (authenticated && token % 2 == 0) pipe.send(sealed(Messages.simple(Msg.GET_STATE)))
                        delay(if (authenticated) 2500 else 550)
                    }
                }
                try {
                    receiver.join()
                } finally {
                    sender.cancel()
                    keeper.cancel()
                }
            }
        }
    }

    private fun isEarlyMessage(message: ByteArray) = message.isNotEmpty() && (message[0].toInt() and 255) == Msg.PING
}
