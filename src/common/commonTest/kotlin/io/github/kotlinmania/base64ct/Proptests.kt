// port-lint: tests tests/proptests.rs
package io.github.kotlinmania.base64ct

import io.github.kotlinmania.base64.engine.generalpurpose.STANDARD_NO_PAD
import io.github.kotlinmania.base64ct.alphabet.standard.Base64
import io.github.kotlinmania.base64ct.alphabet.standard.Base64Unpadded
import io.github.kotlinmania.base64ct.decoder.Decoder
import io.github.kotlinmania.base64ct.encoder.Encoder
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import io.github.kotlinmania.base64.decode as refDecode
import io.github.kotlinmania.base64.encode as refEncode

class Proptests {
    @Test
    fun decodeEquiv() {
        val random = Random(103)
        for (size in 0..256) {
            val bytes = random.nextBytes(size)
            val encoded = refEncode(bytes)
            val decoded = Base64.decodeVec(encoded).unwrap()
            assertContentEquals(bytes, decoded)
        }
    }

    @Test
    fun decodeIncremental() {
        val random = Random(104)
        for (size in 1..256) {
            val bytes = random.nextBytes(size)
            val encoded = refEncode(bytes)
            val chunkSize =
                when (val rem = random.nextInt(1, 256) % bytes.size) {
                    0 -> 1
                    else -> rem
                }
            val decoder = Decoder.new(encoded.encodeToByteArray(), Base64).unwrap()
            checkChunks(bytes, chunkSize, decoder)
        }
    }

    @Test
    fun decodeIncrementalWrapped() {
        val random = Random(105)
        for (lineWidth in 4 until 128) {
            val bytes = random.nextBytes(random.nextInt(1, 257))
            checkWrappedCase(bytes, lineWidth, random.nextInt(1, 256))
        }
    }

    @Test
    fun savedRegressionSeeds() {
        // Regression 1 from tests/proptests.proptest-regressions: base64ish = ""
        assertContentEquals(refDecode(ByteArray(0)).getOrNull(), Base64.decodeVec("").getOrNull())

        // Regression 2: line_width = 10, chunk_size = 163
        val reg2 =
            hex(
                "f0908080f0908080202020c2a130616141c2a12061c2a120f0908080c2a13020" +
                    "61c2a1f090808020e0a08061e0a0803030c2a120f09080800b4161304141610b" +
                    "f0908080f090808030e0a080c2a12020c2a1203061f0908080e0a080f0908080" +
                    "00e0a08020f090808000202061f0908080f0908080f0908080f09080800000f0" +
                    "90808020f09080802030410b204130304141c2a120e0a080f0908080e0a08000" +
                    "41004120c2a1f0908080204120006120610b0b306161f090808041f0908080c2a1",
            )
        checkWrappedCase(reg2, 10, 163)

        // Regression 3: line_width = 24, chunk_size = 240
        val reg3 = ByteArray(352) { ((it * 37 + 240) and 0xFF).toByte() }
        checkWrappedCase(reg3, 24, 240)

        // Regression 4: line_width = 118, chunk_size = 147
        val reg4 = ByteArray(418) { ((it * 53 + 32) and 0xFF).toByte() }
        checkWrappedCase(reg4, 118, 147)
    }

    @Test
    fun decodeRandom() {
        val random = Random(106)
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        repeat(1024) {
            val base64ish = randomText(random, alphabet)
            val padded =
                when (val rem = base64ish.length % 4) {
                    0 -> base64ish
                    else -> base64ish + "=".repeat(4 - rem)
                }
            val decodedCt = Base64.decodeVec(padded).getOrNull()
            val decodedRef = refDecode(padded.encodeToByteArray()).getOrNull()
            assertContentEquals(decodedRef, decodedCt)
        }
    }

    @Test
    fun encodeEquiv() {
        val random = Random(107)
        for (size in 0..256) {
            val bytes = random.nextBytes(size)
            assertEquals(refEncode(bytes), Base64.encodeString(bytes))
        }
    }

    @Test
    fun encodeIncremental() {
        val random = Random(108)
        for (size in 1..256) {
            val bytes = random.nextBytes(size)
            val expected = refEncode(bytes)
            val chunkSize =
                when (val rem = random.nextInt(1, 256) % bytes.size) {
                    0 -> 1
                    else -> rem
                }
            val buffer = ByteArray(1024)
            val encoder = Encoder.new(buffer, Base64).unwrap()
            for (offset in bytes.indices step chunkSize) {
                val chunk = bytes.copyOfRange(offset, minOf(bytes.size, offset + chunkSize))
                encoder.encode(chunk).unwrap()
            }
            assertEquals(expected, encoder.finish().unwrap())
        }
    }

    @Test
    fun decodeArbitraryPadded() {
        val random = Random(109)
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789/+=?"
        repeat(1024) {
            val text = randomText(random, alphabet)
            val actual = Base64.decodeVec(text).getOrNull()
            val expected = refDecode(text.encodeToByteArray()).getOrNull()
            assertContentEquals(expected, actual)
        }
    }

    @Test
    fun decodeArbitraryUnpadded() {
        val random = Random(110)
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789/+=?"
        repeat(1024) {
            val text = randomText(random, alphabet)
            val actual = Base64Unpadded.decodeVec(text).getOrNull()
            val expected = STANDARD_NO_PAD.decode(text.encodeToByteArray()).getOrNull()
            assertContentEquals(expected, actual)
        }
    }

    private fun checkWrappedCase(bytes: ByteArray, lineWidth: Int, rawChunkSize: Int) {
        val encoded = refEncode(bytes)
        val chunkSize =
            when (val rem = rawChunkSize % bytes.size) {
                0 -> 1
                else -> rem
            }
        for (lineEnding in listOf("\r", "\n", "\r\n")) {
            val wrapped = encoded.chunked(lineWidth).joinToString(lineEnding).encodeToByteArray()
            val decoder = Decoder.newWrapped(wrapped, lineWidth, Base64).unwrap()
            checkChunks(bytes, chunkSize, decoder)
        }
    }

    private fun randomText(random: Random, alphabet: String): String =
        buildString {
            repeat(random.nextInt(257)) {
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }

    private fun checkChunks(bytes: ByteArray, chunkSize: Int, decoder: Decoder<Base64>) {
        val buffer = ByteArray(maxOf(384, chunkSize))
        var remaining = decoder.remainingLen()
        for (offset in bytes.indices step chunkSize) {
            val chunk = bytes.copyOfRange(offset, minOf(bytes.size, offset + chunkSize))
            assertFalse(decoder.isFinished())
            val outBuf = buffer.copyOfRange(0, chunk.size)
            val decoded = decoder.decode(outBuf).unwrap().toByteArray()
            assertContentEquals(chunk, decoded)
            remaining -= decoded.size
            assertEquals(remaining, decoder.remainingLen())
        }
        assertTrue(decoder.isFinished())
        assertEquals(0, decoder.remainingLen())
    }
}
