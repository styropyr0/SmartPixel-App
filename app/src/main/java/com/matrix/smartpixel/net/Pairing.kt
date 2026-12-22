package com.matrix.smartpixel.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface PairResult {
    class Success(val key: ByteArray) : PairResult

    class WrongPin(val left: Int) : PairResult

    data object NewPin : PairResult

    data object NotOpen : PairResult

    data object NoAnswer : PairResult

    data object Bad : PairResult
}

object Pairing {
    private const val PAIR_INIT: Byte = 7
    private const val PAIR_REPLY: Byte = 8
    private const val PAIR_PROOF: Byte = 9
    private const val PAIR_DONE: Byte = 10
    const val PIN_DIGITS = 6

    suspend fun run(host: String, pin: String, port: Int = 4210, timeoutMs: Int = 6000): PairResult = withContext(Dispatchers.IO) {
        if (pin.length != PIN_DIGITS || !pin.all { it in '0'..'9' }) return@withContext PairResult.Bad
        try {
            val address = InetAddress.getByName(host)
            DatagramSocket().use { socket ->
                val private = SpxCrypto.randomBytes(32)
                val public = X25519.publicKey(private)
                send(socket, address, port, byteArrayOf(SpxCrypto.MAGIC, PAIR_INIT) + public)
                val reply = receive(socket, address, PAIR_REPLY, timeoutMs) ?: return@use PairResult.NoAnswer
                if (reply.size != 34) return@use PairResult.Bad
                val devicePublic = reply.copyOfRange(2, 34)
                val shared = X25519.shared(private, devicePublic)
                if (shared.all { it == 0.toByte() }) return@use PairResult.Bad
                val pairKey = SpxCrypto.pairKey(shared, public, devicePublic)

                val proof = SpxCrypto.pinMac(pairKey, "SPX1app", pin).copyOf(SpxCrypto.TAG_SIZE)
                send(socket, address, port, byteArrayOf(SpxCrypto.MAGIC, PAIR_PROOF) + proof)
                val done = receive(socket, address, PAIR_DONE, timeoutMs) ?: return@use PairResult.NoAnswer
                when (done[2].toInt() and 255) {
                    0 -> openKey(done, pairKey, pin)
                    1 -> if (done.size >= 4) PairResult.WrongPin(done[3].toInt() and 255) else PairResult.Bad
                    2 -> PairResult.NewPin
                    3 -> PairResult.NotOpen
                    else -> PairResult.Bad
                }
            }
        } catch (_: java.io.IOException) {
            PairResult.NoAnswer
        }
    }

    private fun openKey(done: ByteArray, pairKey: ByteArray, pin: String): PairResult {
        if (done.size != 3 + SpxCrypto.KEY_SIZE + SpxCrypto.TAG_SIZE) return PairResult.Bad
        val masked = done.copyOfRange(3, 3 + SpxCrypto.KEY_SIZE)
        val tag = done.copyOfRange(3 + SpxCrypto.KEY_SIZE, done.size)
        val expected = SpxCrypto.pinMac(pairKey, "SPX1dev", pin, masked).copyOf(SpxCrypto.TAG_SIZE)
        if (!MessageDigest.isEqual(expected, tag)) return PairResult.Bad
        val mask = SpxCrypto.pinMac(pairKey, "SPX1mask", pin)
        return PairResult.Success(ByteArray(SpxCrypto.KEY_SIZE) { (masked[it].toInt() xor mask[it].toInt()).toByte() })
    }

    private fun send(socket: DatagramSocket, address: InetAddress, port: Int, data: ByteArray) {
        socket.send(DatagramPacket(data, data.size, address, port))
    }

    private fun receive(socket: DatagramSocket, address: InetAddress, type: Byte, timeoutMs: Int): ByteArray? {
        val deadline = System.currentTimeMillis() + timeoutMs
        val buffer = ByteArray(128)
        while (true) {
            val left = (deadline - System.currentTimeMillis()).toInt()
            if (left <= 0) return null
            socket.soTimeout = left
            val dp = DatagramPacket(buffer, buffer.size)
            try {
                socket.receive(dp)
            } catch (_: java.net.SocketTimeoutException) {
                return null
            }
            if (dp.address != address || dp.length < 3 || buffer[0] != SpxCrypto.MAGIC || buffer[1] != type) continue
            return buffer.copyOf(dp.length)
        }
    }
}
