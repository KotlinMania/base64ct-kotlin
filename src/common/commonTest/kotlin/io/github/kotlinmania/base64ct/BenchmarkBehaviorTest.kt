package io.github.kotlinmania.base64ct

import io.github.kotlinmania.base64.engine.generalpurpose.STANDARD_NO_PAD
import io.github.kotlinmania.base64ct.alphabet.standard.Base64Unpadded
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * Behavioral parity suite for `tmp/base64ct/benches/mod.rs` (`B64_LEN = 100_000`).
 */
class BenchmarkBehaviorTest {
    private val b64Len = 100_000
    private val rawLen = (3 * b64Len) / 4

    private fun getRawData(): ByteArray = ByteArray(rawLen) { it.toByte() }

    private fun getB64Data(): String =
        buildString(b64Len) {
            for (i in 0 until b64Len) {
                val v = i % 64
                val ch =
                    when (v) {
                        in 0..25 -> ('A'.code + v).toChar()
                        in 26..51 -> ('a'.code + (v - 26)).toChar()
                        in 52..61 -> ('0'.code + (v - 52)).toChar()
                        62 -> '+'
                        else -> '/'
                    }
                append(ch)
            }
        }

    @Test
    fun decodeBenchBehavior() {
        val b64Data = getB64Data()
        val buf = getRawData()
        val decoded = Base64Unpadded.decode(b64Data, buf).unwrap().toByteArray()
        val expected = STANDARD_NO_PAD.decode(b64Data.encodeToByteArray()).getOrNull()
        assertContentEquals(expected, decoded)
    }

    @Test
    fun decodeInPlaceBenchBehavior() {
        val b64Data = getB64Data()
        val buf = b64Data.encodeToByteArray()
        val decoded = Base64Unpadded.decodeInPlace(buf).unwrap().toByteArray()
        val expected = STANDARD_NO_PAD.decode(b64Data.encodeToByteArray()).getOrNull()
        assertContentEquals(expected, decoded)
    }

    @Test
    fun encodeBenchBehavior() {
        val rawData = getRawData()
        val buf = ByteArray(b64Len)
        val encoded = Base64Unpadded.encode(rawData, buf).unwrap()
        assertEquals(STANDARD_NO_PAD.encode(rawData), encoded)
    }
}
