// port-lint: source alphabet/url.rs
package io.github.kotlinmania.base64ct.alphabet.url

import io.github.kotlinmania.base64ct.alphabet.Alphabet
import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep

// URL-safe Base64 encoding.

/**
 * URL-safe Base64 encoding with `=` padding.
 *
 * ```text
 * [A-Z]      [a-z]      [0-9]      -     _
 * 0x41-0x5a, 0x61-0x7a, 0x30-0x39, 0x2d, 0x5f
 * ```
 */
public open class Base64Url : Alphabet<Base64UrlUnpadded> {
    public open fun clone(): Base64Url = Base64Url()

    public companion object {
        public val BASE: UByte = 65u.toUByte()

        public val DECODER: List<DecodeStep> = DECODER

        public val ENCODER: List<EncodeStep> = ENCODER

        public val PADDED: Boolean = true
    }
}

/**
 * URL-safe Base64 encoding *without* padding.
 *
 * ```text
 * [A-Z]      [a-z]      [0-9]      -     _
 * 0x41-0x5a, 0x61-0x7a, 0x30-0x39, 0x2d, 0x5f
 * ```
 */
public open class Base64UrlUnpadded : Alphabet<Base64UrlUnpadded> {
    public open fun clone(): Base64UrlUnpadded = Base64UrlUnpadded()

    public companion object {
        public val BASE: UByte = 65u.toUByte()

        public val DECODER: List<DecodeStep> = DECODER

        public val ENCODER: List<EncodeStep> = ENCODER

        public val PADDED: Boolean = false
    }
}

/**
 * URL-safe Base64 decoder
 */
public val DECODER: List<DecodeStep> = listOf(DecodeStep.Range(65u.toUByte()..90u.toUByte(), -64), DecodeStep.Range(97u.toUByte()..122u.toUByte(), -70), DecodeStep.Range(48u.toUByte()..57u.toUByte(), 5), DecodeStep.Eq(45u.toUByte(), 63), DecodeStep.Eq(95u.toUByte(), 64))

/**
 * URL-safe Base64 encoder
 */
public val ENCODER: List<EncodeStep> = listOf(EncodeStep.Diff(25, 6), EncodeStep.Diff(51, -75), EncodeStep.Diff(61, -((45u.toUByte()).toShort() - 0x20)), EncodeStep.Diff(62, (95u.toUByte()).toShort() - (45u.toUByte()).toShort() - 1))
