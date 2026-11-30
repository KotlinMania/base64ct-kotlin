// port-lint: tests decoder.rs
package io.github.kotlinmania.base64ct

import io.github.kotlinmania.base64ct.alphabet.standard.Base64
import io.github.kotlinmania.base64ct.alphabet.standard.Base64Unpadded
import io.github.kotlinmania.base64ct.decoder.Decoder
import io.github.kotlinmania.base64ct.encoding.Encoding
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DecoderTest {
    @Test
    fun decodePadded() {
        decodeTest(PADDED_BIN) {
            Decoder.new(PADDED_BASE64.encodeToByteArray(), Base64).unwrap()
        }
    }

    @Test
    fun decodeUnpadded() {
        decodeTest(UNPADDED_BIN) {
            Decoder.new(UNPADDED_BASE64.encodeToByteArray(), Base64Unpadded).unwrap()
        }
    }

    @Test
    fun decodeMultilinePadded() {
        decodeTest(MULTILINE_PADDED_BIN) {
            Decoder.newWrapped(MULTILINE_PADDED_BASE64.encodeToByteArray(), 70, Base64).unwrap()
        }
    }

    @Test
    fun decodeMultilineUnpadded() {
        decodeTest(MULTILINE_UNPADDED_BIN) {
            Decoder.newWrapped(MULTILINE_UNPADDED_BASE64.encodeToByteArray(), 70, Base64Unpadded).unwrap()
        }
    }

    @Test
    fun readMultilinePadded() {
        val decoder = Decoder.newWrapped(MULTILINE_PADDED_BASE64.encodeToByteArray(), 70, Base64).unwrap()
        val buf = ByteVec.new()
        val len = decoder.readToEnd(buf).unwrap()
        assertEquals(MULTILINE_PADDED_BIN.size, len)
        assertContentEquals(MULTILINE_PADDED_BIN, buf.toByteArray())
    }

    @Test
    fun decodeEmptyAtEnd() {
        val decoder = Decoder.new("AAAA".encodeToByteArray(), Base64).unwrap()
        val buf = ByteArray(3)
        assertContentEquals(ByteArray(3), decoder.decode(buf).unwrap().toByteArray())
        val emptyBuf = ByteArray(0)
        assertContentEquals(ByteArray(0), decoder.decode(emptyBuf).unwrap().toByteArray())
    }
}

internal fun <E : Encoding> decodeTest(expected: ByteArray, factory: () -> Decoder<E>) {
    for (chunkSize in 1 until expected.size) {
        val decoder = factory()
        var remainingLen = decoder.remainingLen()

        for (offset in expected.indices step chunkSize) {
            val chunk = expected.copyOfRange(offset, minOf(offset + chunkSize, expected.size))
            assertFalse(decoder.isFinished())
            val chunkBuf = ByteArray(chunk.size)
            val decoded = decoder.decode(chunkBuf).unwrap().toByteArray()
            assertContentEquals(chunk, decoded)

            remainingLen -= decoded.size
            assertEquals(remainingLen, decoder.remainingLen())
        }

        assertTrue(decoder.isFinished())
        assertEquals(0, decoder.remainingLen())
    }
}
