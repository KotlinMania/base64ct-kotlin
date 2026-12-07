package io.github.kotlinmania.base64ct

import io.github.kotlinmania.base64ct.alphabet.standard.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 *Crate-root rustdoc examples from `tmp/base64ct/src/lib.rs`.
 */
class UsageExampleTest {
    @Test
    fun allocatingExample() {
        val bytes = "example bytestring!".encodeToByteArray()
        val encoded = Base64.encodeString(bytes)
        assertEquals("ZXhhbXBsZSBieXRlc3RyaW5nIQ==", encoded)

        val decoded = Base64.decodeVec(encoded).unwrap()
        assertContentEquals(bytes, decoded)
    }

    @Test
    fun heaplessCallerProvidedBufferExample() {
        val bufSize = 128
        val bytes = "example bytestring!".encodeToByteArray()
        assertTrue(Base64.encodedLen(bytes) <= bufSize)

        val encBuf = ByteArray(bufSize)
        val encoded = Base64.encode(bytes, encBuf).unwrap()
        assertEquals("ZXhhbXBsZSBieXRlc3RyaW5nIQ==", encoded)

        val decBuf = ByteArray(bufSize)
        val decoded = Base64.decode(encoded, decBuf).unwrap()
        assertContentEquals(bytes, decoded.toByteArray())
    }
}
