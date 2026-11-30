// port-lint: tests encoder.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.base64ct.encoder

import io.github.kotlinmania.base64ct.alphabet.Alphabet
import io.github.kotlinmania.base64ct.alphabet.standard.Base64
import io.github.kotlinmania.base64ct.alphabet.standard.Base64Unpadded
import io.github.kotlinmania.base64ct.lineending.LineEnding
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.chunks

// Buffered Base64 encoder.

/**
 * Core functionality of an encoding test.
 */
public fun <Unpadded, V : Alphabet<Unpadded>> encodeTest(input: List<UByte>, expected: String, wrapped: Int?) {
    val buffer = MutableList(1024) { 0u.toUByte() }
    for (chunkSize in 1 until input.size) {
        var encoder =
            when (wrapped) {
                null -> Encoder.new(buffer)
                else -> {
                    val lineWidth = wrapped
                    Encoder.newWrapped(buffer, lineWidth, LineEnding.LF)
                }
            }.unwrap()
        for (chunk in input.chunks(chunkSize)) {
            encoder.encode(chunk).unwrap()
        }
        check(expected == encoder.finish().unwrap())
    }
}

public class EncoderInlineTests {
    @kotlin.test.Test
    public fun encodePadded() {
        encodeTest<Base64>(PADDED_BIN, PADDED_BASE64, null)
    }

    @kotlin.test.Test
    public fun encodeUnpadded() {
        encodeTest<Base64Unpadded>(UNPADDED_BIN, UNPADDED_BASE64, null)
    }

    @kotlin.test.Test
    public fun encodeMultilinePadded() {
        encodeTest<Base64>(MULTILINE_PADDED_BIN, MULTILINE_PADDED_BASE64, 70)
    }

    @kotlin.test.Test
    public fun encodeMultilineUnpadded() {
        encodeTest<Base64Unpadded>(MULTILINE_UNPADDED_BIN, MULTILINE_UNPADDED_BASE64, 70)
    }

    @kotlin.test.Test
    public fun noTrailingNewlineWhenAligned() {
        val buffer = MutableList(64) { 0u.toUByte() }
        val encoder = Encoder.newWrapped(buffer, 64, LineEnding.LF).unwrap()
        encoder.encode(UByteArray(48) { 0u.toUByte() }).unwrap()
        // Ensure no newline character is present in this case
        check("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" == encoder.finish().unwrap())
    }
}
