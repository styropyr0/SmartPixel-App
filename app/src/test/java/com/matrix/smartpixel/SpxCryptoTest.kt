package com.matrix.smartpixel

import com.matrix.smartpixel.net.ReplayWindow
import com.matrix.smartpixel.net.SpxCrypto
import com.matrix.smartpixel.net.X25519
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpxCryptoTest {
    private fun hex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    private val master = hex("000102030405060708090a0b0c0d0e0f")
    private val clientNonce = hex("1011121314151617")
    private val serverNonce = hex("2021222324252627")
    private val sid = 0x01020304

    @Test
    fun derivedKeysMatchTheReference() {
        assertEquals("8309e2f4a88414246447488604773e2c", SpxCrypto.deriveKey(master, "SPX1c2s", clientNonce, serverNonce, sid).hex())
        assertEquals("a864c3db7906a839d0709d0ffb1e25a2", SpxCrypto.deriveKey(master, "SPX1s2c", clientNonce, serverNonce, sid).hex())
    }

    @Test
    fun sealedPacketsMatchTheReference() {
        val toDevice = SpxCrypto.deriveKey(master, "SPX1c2s", clientNonce, serverNonce, sid)
        val toClient = SpxCrypto.deriveKey(master, "SPX1s2c", clientNonce, serverNonce, sid)
        val ping = SpxCrypto.seal(toDevice, SpxCrypto.DATA_TO_DEVICE, sid, 1, hex("01aabbccdd"))
        assertEquals("53030102030400000000000000016efa13b6308b85b1211978f183c7657b50aa483daa", ping.hex())
        val pong = SpxCrypto.seal(toClient, SpxCrypto.DATA_TO_CLIENT, sid, 7, hex("81aabbccdd00000005c8300002"))
        assertEquals("5304010203040000000000000007deb75797f601bc3f18e6b137d5d5a0df9232839136cd5bd7e1620f7bf4", pong.hex())
        assertEquals("81aabbccdd00000005c8300002", SpxCrypto.open(toClient, pong)!!.hex())
    }

    @Test
    fun anyChangedByteIsRejected() {
        val key = SpxCrypto.randomKey()
        val packet = SpxCrypto.seal(key, SpxCrypto.DATA_TO_DEVICE, 5, 9, byteArrayOf(1, 2, 3, 4, 5, 6, 7))
        assertNotNull(SpxCrypto.open(key, packet))
        for (i in packet.indices) {
            val bad = packet.copyOf()
            bad[i] = (bad[i].toInt() xor 1).toByte()
            assertNull("byte $i", SpxCrypto.open(key, bad))
        }
        assertNull(SpxCrypto.open(SpxCrypto.randomKey(), packet))
        assertNull(SpxCrypto.open(key, packet.copyOf(20)))
    }

    @Test
    fun pairingCodeMatchesTheFirmware() {
        assertEquals("AAAQ-EAYE-AUDA-OCAJ-BIFQ-YDIO-B4", SpxCrypto.keyToCode(master))
        assertArrayEquals(master, SpxCrypto.codeToKey("aaaq eaye-AUDA-ocaj-BIFQ-YDIO-b4"))
        assertNull(SpxCrypto.codeToKey("AAAQ-EAYE"))
        assertNull(SpxCrypto.codeToKey("AAAQ-EAYE-AUDA-OCAJ-BIFQ-YDIO-B1"))
        repeat(200) {
            val key = SpxCrypto.randomKey()
            assertArrayEquals(key, SpxCrypto.codeToKey(SpxCrypto.keyToCode(key)))
        }
    }

    @Test
    fun replayWindowFollowsTheBoardsRules() {
        val w = ReplayWindow()
        assertFalse(w.accept(0))
        assertTrue(w.accept(10))
        assertFalse(w.accept(10))
        assertTrue(w.accept(5))
        assertFalse(w.accept(5))
        assertTrue(w.accept(80))
        assertFalse(w.accept(10))
        assertTrue(w.accept(81))
        assertTrue(w.accept(1000))
        assertFalse(w.accept(900))
    }

    @Test
    fun x25519MatchesRfc7748() {
        val alice = hex("77076d0a7318a57d3c16c17251b26645df4c2f87ebc0992ab177fba51db92c2a")
        val bob = hex("5dab087e624a8a4b79e17f8b83800ee66f3bb1292618b6fd1c2f8b27ff88e0eb")
        assertEquals("8520f0098930a754748b7ddcb43ef75a0dbf3a0d26381af4eba4a98eaa9b4e6a", X25519.publicKey(alice).hex())
        assertEquals("de9edb7d7b7dc1b4d35b61c2ece435373f8343c85b78674dadfc7e146f882b4f", X25519.publicKey(bob).hex())
        val shared = X25519.shared(alice, X25519.publicKey(bob))
        assertEquals("4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742", shared.hex())
        assertEquals(shared.hex(), X25519.shared(bob, X25519.publicKey(alice)).hex())
    }

    @Test
    fun pinValuesMatchTheFirmwareVectors() {
        val shared = hex("4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742")
        val cpub = hex("8520f0098930a754748b7ddcb43ef75a0dbf3a0d26381af4eba4a98eaa9b4e6a")
        val dpub = hex("de9edb7d7b7dc1b4d35b61c2ece435373f8343c85b78674dadfc7e146f882b4f")
        val pk = SpxCrypto.pairKey(shared, cpub, dpub)
        assertEquals("2ba17e9a5287bfbe770a18ecd50a3d35ce8b3ed9dbc5f2025662d49064c528a9", pk.hex())
        assertEquals("4e6b6f6f74a01e6f7cb10c453e6a613a675be1b5417576f6b59823ea0575f8a5", SpxCrypto.pinMac(pk, "SPX1app", "042517").hex())
        assertEquals("5764adacd9ec9ef263c9f6368d8a8bd26d56a16d670004560ad82990c3535380", SpxCrypto.pinMac(pk, "SPX1mask", "042517").hex())
        assertEquals(
            "3bc05f463ce6f1260f34f507016e468992412b0643f2a5c006b25194764e5cbd",
            SpxCrypto.pinMac(pk, "SPX1dev", "042517", ByteArray(16) { it.toByte() }).hex()
        )
    }
}
