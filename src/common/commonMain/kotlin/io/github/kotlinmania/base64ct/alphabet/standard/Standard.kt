// port-lint: source alphabet/standard.rs
package io.github.kotlinmania.base64ct.alphabet.standard

import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep
import io.github.kotlinmania.base64ct.encoding.Encoding

// Standard Base64 encoding.

internal typealias Unpadded = Base64Unpadded

/**
 * Standard Base64 encoding with `=` padding.
 *
 * ```text
 * [A-Z]      [a-z]      [0-9]      +     /
 * 0x41-0x5a, 0x61-0x7a, 0x30-0x39, 0x2b, 0x2f
 * ```
 */
public data object Base64 : Encoding {
    override val BASE: Int = 'A'.code
    override val DECODER: List<DecodeStep>
        get() = io.github.kotlinmania.base64ct.alphabet.standard.DECODER
    override val ENCODER: List<EncodeStep>
        get() = io.github.kotlinmania.base64ct.alphabet.standard.ENCODER
    override val PADDED: Boolean = true
    override val unpadded: Encoding
        get() = Base64Unpadded
}

/**
 * Standard Base64 encoding *without* padding.
 *
 * ```text
 * [A-Z]      [a-z]      [0-9]      +     /
 * 0x41-0x5a, 0x61-0x7a, 0x30-0x39, 0x2b, 0x2f
 * ```
 */
public data object Base64Unpadded : Encoding {
    override val BASE: Int = 'A'.code
    override val DECODER: List<DecodeStep>
        get() = io.github.kotlinmania.base64ct.alphabet.standard.DECODER
    override val ENCODER: List<EncodeStep>
        get() = io.github.kotlinmania.base64ct.alphabet.standard.ENCODER
    override val PADDED: Boolean = false
    override val unpadded: Encoding
        get() = this
}

/**
 * Standard Base64 decoder.
 */
private val DECODER: List<DecodeStep> =
    listOf(
        DecodeStep.Range('A'.code, 'Z'.code, -64),
        DecodeStep.Range('a'.code, 'z'.code, -70),
        DecodeStep.Range('0'.code, '9'.code, 5),
        DecodeStep.Eq('+'.code, 63),
        DecodeStep.Eq('/'.code, 64),
    )

/**
 * Standard Base64 encoder.
 */
private val ENCODER: List<EncodeStep> =
    listOf(
        EncodeStep.Diff(25, 6),
        EncodeStep.Diff(51, -75),
        EncodeStep.Diff(61, -('+'.code - 0x1c)),
        EncodeStep.Diff(62, '/'.code - '+'.code - 1),
    )
