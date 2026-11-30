// port-lint: source alphabet/standard.rs
package io.github.kotlinmania.base64ct.alphabet.standard

import io.github.kotlinmania.base64ct.alphabet.Alphabet
import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep

// Standard Base64 encoding.

/**
 * Standard Base64 encoding with `=` padding.
 *
 * ```text
 * [A-Z]      [a-z]      [0-9]      +     /
 * 0x41-0x5a, 0x61-0x7a, 0x30-0x39, 0x2b, 0x2f
 * ```
 */
public open class Base64 : Alphabet<Base64Unpadded> {
    public open fun clone(): Base64 = Base64()

    public companion object {
        public val BASE: UByte = 65u.toUByte()

        public val DECODER: List<DecodeStep> = DECODER

        public val ENCODER: List<EncodeStep> = ENCODER

        public val PADDED: Boolean = true
    }
}

/**
 * Standard Base64 encoding *without* padding.
 *
 * ```text
 * [A-Z]      [a-z]      [0-9]      +     /
 * 0x41-0x5a, 0x61-0x7a, 0x30-0x39, 0x2b, 0x2f
 * ```
 */
public open class Base64Unpadded : Alphabet<Base64Unpadded> {
    public open fun clone(): Base64Unpadded = Base64Unpadded()

    public companion object {
        public val BASE: UByte = 65u.toUByte()

        public val DECODER: List<DecodeStep> = DECODER

        public val ENCODER: List<EncodeStep> = ENCODER

        public val PADDED: Boolean = false
    }
}

/**
 * Standard Base64 decoder
 */
public val DECODER: List<DecodeStep> = listOf(DecodeStep.Range(65u.toUByte()..90u.toUByte(), -64), DecodeStep.Range(97u.toUByte()..122u.toUByte(), -70), DecodeStep.Range(48u.toUByte()..57u.toUByte(), 5), DecodeStep.Eq(43u.toUByte(), 63), DecodeStep.Eq(47u.toUByte(), 64))

/**
 * Standard Base64 encoder
 */
public val ENCODER: List<EncodeStep> = listOf(EncodeStep.Diff(25, 6), EncodeStep.Diff(51, -75), EncodeStep.Diff(61, -((43u.toUByte()).toShort() - 0x1c)), EncodeStep.Diff(62, (47u.toUByte()).toShort() - (43u.toUByte()).toShort() - 1))
