// port-lint: source alphabet/url.rs
package io.github.kotlinmania.base64ct.alphabet.url

import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep
import io.github.kotlinmania.base64ct.encoding.Encoding

// URL-safe Base64 encoding.

internal typealias Unpadded = Base64UrlUnpadded

/**
 * URL-safe Base64 encoding with `=` padding.
 *
 * ```text
 * [A-Z]      [a-z]      [0-9]      -     _
 * 0x41-0x5a, 0x61-0x7a, 0x30-0x39, 0x2d, 0x5f
 * ```
 */
public data object Base64Url : Encoding {
    override val BASE: Int = 'A'.code
    override val DECODER: List<DecodeStep>
        get() = io.github.kotlinmania.base64ct.alphabet.url.DECODER
    override val ENCODER: List<EncodeStep>
        get() = io.github.kotlinmania.base64ct.alphabet.url.ENCODER
    override val PADDED: Boolean = true
    override val unpadded: Encoding
        get() = Base64UrlUnpadded
}

/**
 * URL-safe Base64 encoding *without* padding.
 *
 * ```text
 * [A-Z]      [a-z]      [0-9]      -     _
 * 0x41-0x5a, 0x61-0x7a, 0x30-0x39, 0x2d, 0x5f
 * ```
 */
public data object Base64UrlUnpadded : Encoding {
    override val BASE: Int = 'A'.code
    override val DECODER: List<DecodeStep>
        get() = io.github.kotlinmania.base64ct.alphabet.url.DECODER
    override val ENCODER: List<EncodeStep>
        get() = io.github.kotlinmania.base64ct.alphabet.url.ENCODER
    override val PADDED: Boolean = false
    override val unpadded: Encoding
        get() = this
}

/**
 * URL-safe Base64 decoder.
 */
private val DECODER: List<DecodeStep> =
    listOf(
        DecodeStep.Range('A'.code, 'Z'.code, -64),
        DecodeStep.Range('a'.code, 'z'.code, -70),
        DecodeStep.Range('0'.code, '9'.code, 5),
        DecodeStep.Eq('-'.code, 63),
        DecodeStep.Eq('_'.code, 64),
    )

/**
 * URL-safe Base64 encoder.
 */
private val ENCODER: List<EncodeStep> =
    listOf(
        EncodeStep.Diff(25, 6),
        EncodeStep.Diff(51, -75),
        EncodeStep.Diff(61, -('-'.code - 0x20)),
        EncodeStep.Diff(62, '_'.code - '-'.code - 1),
    )
