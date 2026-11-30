// port-lint: tests decoder.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.base64ct.decoder

import io.github.kotlinmania.base64ct.alphabet.Alphabet
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.chunks
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

// Buffered Base64 decoder.

/**
 * Core functionality of a decoding test
 */
public fun <Unpadded, V> decodeTest(expected: List<UByte>, f: () -> Decoder<V>) where V : Alphabet<Unpadded> {
    for (chunkSize in 1 until expected.size) {
        val decoder = f()
        var remainingLen = decoder.remainingLen()
        val buffer = UByteArray(1024) { 0u.toUByte() }
        for (chunk in expected.chunks(chunkSize)) {
            check(!decoder.isFinished())
            val decoded = run { val subSlice0 = buffer.sliceArray(0 until chunk.len()); val subCall0 = decoder.decode(subSlice0); subSlice0.copyInto(buffer, destinationOffset = 0); subCall0 }.unwrap()
            check(chunk == decoded)
            val dlen = decoded.len()
            remainingLen -= dlen
            check(remainingLen == decoder.remainingLen())
        }
        check(decoder.isFinished())
        check(decoder.remainingLen() == 0)
    }
}

public class DecoderInlineTests {
    @kotlin.test.Test
    public fun decodePadded() {
        decodeTest(PADDED_BIN, {
            Decoder.new(PADDED_BASE64.encodeToByteArray().map { it.toUByte() }).unwrap()
        })
    }

    @kotlin.test.Test
    public fun decodeUnpadded() {
        decodeTest(UNPADDED_BIN, {
            Decoder.new(UNPADDED_BASE64.encodeToByteArray().map { it.toUByte() }).unwrap()
        })
    }

    @kotlin.test.Test
    public fun decodeMultilinePadded() {
        decodeTest(MULTILINE_PADDED_BIN, {
            Decoder.newWrapped(MULTILINE_PADDED_BASE64.encodeToByteArray().map { it.toUByte() }, 70).unwrap()
        })
    }

    @kotlin.test.Test
    public fun decodeMultilineUnpadded() {
        decodeTest(MULTILINE_UNPADDED_BIN, {
            Decoder.newWrapped(MULTILINE_UNPADDED_BASE64.encodeToByteArray().map { it.toUByte() }, 70).unwrap()
        })
    }

    @kotlin.test.Test
    public fun readMultilinePadded() {
        val decoder = Decoder.newWrapped(MULTILINE_PADDED_BASE64.encodeToByteArray().map { it.toUByte() }, 70).unwrap()
        val buf = mutableListOf()
        val len = decoder.readToEnd(buf).unwrap()
        check(len == MULTILINE_PADDED_BIN.len())
        check(buf.asSlice() == MULTILINE_PADDED_BIN)
    }

    @kotlin.test.Test
    public fun decodeEmptyAtEnd() {
        val decoder = Decoder.new("AAAA".encodeToByteArray().map { it.toUByte() }).unwrap()
        // Strip initial bytes
        val buf = MutableList(3) { 0u.toUByte() }
        check((decoder.decode(buf)).rustEquals(Result.Ok(MutableList(3) { 0u.toUByte() })))
        // Now try to read nothing from the end
        val buf1: List<UByte> = mutableListOf()
        check((decoder.decode(buf1)).rustEquals(Result.Ok(listOf())))
    }
}
