package com.monuk7735.nope.remote

import com.monuk7735.nope.remote.cursor.AdbKey
import com.monuk7735.nope.remote.cursor.TvCursor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import javax.crypto.Cipher
import java.security.KeyFactory
import java.security.spec.RSAPublicKeySpec

class TvCursorTest {
    private val key = AdbKey.generate()

    @Test
    fun base64MatchesJava() {
        for (n in 0..7) {
            val data = ByteArray(n * 7 + n) { (it * 37 + n).toByte() }
            assertEquals(Base64.getEncoder().encodeToString(data), AdbKey.base64(data))
        }
    }

    @Test
    fun signatureIsPkcs1OverSha1DigestInfo() {
        val token = ByteArray(20) { it.toByte() }
        val sig = key.sign(token)
        val pub = KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(key.modulus, key.publicExponent))
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.DECRYPT_MODE, pub)
        val plain = cipher.doFinal(sig)
        val prefix = byteArrayOf(0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14)
        assertArrayEquals(prefix + token, plain)
    }

    @Test
    fun publicKeyUsesAndroidLayout() {
        val raw = AdbKey.androidPublicKey(key.modulus, key.publicExponent.toInt())
        assertEquals(524, raw.size)
        val b = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(64, b.int)
        val n0inv = b.int.toLong() and 0xFFFFFFFFL
        val nWords = IntArray(64) { b.int }
        val rrWords = IntArray(64) { b.int }
        assertEquals(65537, b.int)
        fun fromWords(w: IntArray) = w.foldIndexed(BigInteger.ZERO) { i, acc, x ->
            acc.or(BigInteger.valueOf(x.toLong() and 0xFFFFFFFFL).shiftLeft(32 * i))
        }
        assertEquals(key.modulus, fromWords(nWords))
        assertEquals(BigInteger.ONE.shiftLeft(4096).mod(key.modulus), fromWords(rrWords))
        // n0inv * n[0] == -1 (mod 2^32)
        val n0 = nWords[0].toLong() and 0xFFFFFFFFL
        assertEquals(0xFFFFFFFFL, (n0inv * n0) and 0xFFFFFFFFL)
    }

    @Test
    fun publicKeyPayloadIsBase64NameNul() {
        val payload = String(key.publicKeyPayload("Better Nope Remote@Pixel"))
        assertTrue(payload.endsWith(" Better Nope Remote@Pixel\u0000"))
        assertEquals(524, Base64.getDecoder().decode(payload.substringBefore(' ')).size)
    }

    @Test
    fun keyRoundTripsThroughPkcs8() {
        val again = AdbKey.fromPkcs8(key.encoded())
        assertEquals(key.modulus, again.modulus)
    }

    @Test
    fun coalesceMergesMovesButKeepsClicksInOrder() {
        val r = { b: Int, x: Int, y: Int, w: Int -> TvCursor.Report(b, x, y, w) }
        val out = TvCursor.HidMouseScript.coalesce(
            listOf(r(0, 5, 0, 0), r(0, 5, -2, 0), r(1, 0, 0, 0), r(1, 3, 3, 0), r(0, 0, 0, 0), r(0, 0, 0, 2), r(0, 100, 0, 0), r(0, 100, 0, 0)),
        )
        assertEquals(
            listOf(r(0, 10, -2, 0), r(1, 0, 0, 0), r(1, 3, 3, 0), r(0, 0, 0, 0), r(0, 0, 0, 2), r(0, 100, 0, 0), r(0, 100, 0, 0)),
            out,
        )
    }

    @Test
    fun reportsAreUnsignedBytes() {
        val line = TvCursor.HidMouseScript.reports(listOf(TvCursor.Report(1, -1, -127, 1)))
        assertEquals("{\"id\":1,\"command\":\"report\",\"report\":[1,255,129,1]}\n", line)
        assertTrue(TvCursor.HidMouseScript.register().startsWith("{\"id\":1,\"command\":\"register\""))
    }
}
