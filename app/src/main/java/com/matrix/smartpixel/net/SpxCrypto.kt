package com.matrix.smartpixel.net

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object SpxCrypto {
    const val KEY_SIZE = 16
    const val TAG_SIZE = 16
    const val HEADER_SIZE = 14
    const val MAGIC: Byte = 0x53

    const val HELLO: Byte = 1
    const val CHALLENGE: Byte = 2
    const val DATA_TO_DEVICE: Byte = 3
    const val DATA_TO_CLIENT: Byte = 4
    const val DISCOVER: Byte = 5
    const val ANNOUNCE: Byte = 6

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val CODE_CHARS = 26
    private val random = SecureRandom()

    fun randomBytes(n: Int): ByteArray = ByteArray(n).also { random.nextBytes(it) }

    fun randomKey(): ByteArray = randomBytes(KEY_SIZE)

    private fun hmac(key: ByteArray, vararg parts: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        for (p in parts) mac.update(p)
        return mac.doFinal()
    }

    fun deriveKey(master: ByteArray, label: String, clientNonce: ByteArray, serverNonce: ByteArray, sid: Int): ByteArray =
        hmac(master, label.toByteArray(Charsets.US_ASCII), clientNonce, serverNonce, intBytes(sid)).copyOf(KEY_SIZE)

    fun pairKey(shared: ByteArray, clientPublic: ByteArray, devicePublic: ByteArray): ByteArray =
        hmac(shared, "SPX1pair".toByteArray(Charsets.US_ASCII), clientPublic, devicePublic)

    fun pinMac(pairKey: ByteArray, label: String, pin: String, extra: ByteArray = ByteArray(0)): ByteArray =
        hmac(pairKey, label.toByteArray(Charsets.US_ASCII), pin.toByteArray(Charsets.US_ASCII), extra)

    fun intBytes(v: Int): ByteArray = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())

    fun readInt(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 255) shl 24) or ((b[at + 1].toInt() and 255) shl 16) or
            ((b[at + 2].toInt() and 255) shl 8) or (b[at + 3].toInt() and 255)

    fun readLong(b: ByteArray, at: Int): Long {
        var v = 0L
        for (i in 0 until 8) v = (v shl 8) or (b[at + i].toLong() and 255)
        return v
    }

    private fun header(type: Byte, sid: Int, counter: Long): ByteArray {
        val h = ByteArray(HEADER_SIZE)
        h[0] = MAGIC
        h[1] = type
        System.arraycopy(intBytes(sid), 0, h, 2, 4)
        for (i in 0 until 8) h[6 + i] = (counter ushr (56 - 8 * i)).toByte()
        return h
    }

    fun seal(key: ByteArray, type: Byte, sid: Int, counter: Long, message: ByteArray): ByteArray {
        val h = header(type, sid, counter)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_SIZE * 8, h.copyOfRange(2, 14)))
        cipher.updateAAD(h)
        return h + cipher.doFinal(message)
    }

    fun open(key: ByteArray, packet: ByteArray, length: Int = packet.size): ByteArray? {
        if (length < HEADER_SIZE + 1 + TAG_SIZE || packet[0] != MAGIC) return null
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_SIZE * 8, packet.copyOfRange(2, 14)))
            cipher.updateAAD(packet, 0, HEADER_SIZE)
            cipher.doFinal(packet, HEADER_SIZE, length - HEADER_SIZE)
        } catch (e: java.security.GeneralSecurityException) {
            null
        }
    }

    fun keyToCode(key: ByteArray): String {
        val sb = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in key) {
            buffer = (buffer shl 8) or (b.toInt() and 255)
            bits += 8
            while (bits >= 5) {
                sb.append(ALPHABET[(buffer ushr (bits - 5)) and 31])
                bits -= 5
            }
            buffer = buffer and ((1 shl bits) - 1)
        }
        if (bits > 0) sb.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return sb.chunked(4).joinToString("-")
    }

    fun codeToKey(code: String): ByteArray? {
        val clean = code.filter { it.isLetterOrDigit() }.uppercase()
        if (clean.length != CODE_CHARS) return null
        val out = ByteArray(KEY_SIZE)
        var buffer = 0
        var bits = 0
        var at = 0
        for (c in clean) {
            val v = ALPHABET.indexOf(c)
            if (v < 0) return null
            buffer = (buffer shl 5) or v
            bits += 5
            if (bits >= 8) {
                if (at < KEY_SIZE) out[at++] = (buffer ushr (bits - 8)).toByte()
                bits -= 8
                buffer = buffer and ((1 shl bits) - 1)
            }
        }
        return if (at == KEY_SIZE) out else null
    }
}

class ReplayWindow {
    private var newest = 0L
    private var seen = 0L

    @Synchronized
    fun accept(counter: Long): Boolean {
        if (counter <= 0) return false
        if (counter > newest) {
            val shift = counter - newest
            seen = if (shift >= 64) 1L else (seen shl shift.toInt()) or 1L
            newest = counter
            return true
        }
        val back = newest - counter
        if (back >= 64) return false
        val bit = 1L shl back.toInt()
        if (seen and bit != 0L) return false
        seen = seen or bit
        return true
    }
}
