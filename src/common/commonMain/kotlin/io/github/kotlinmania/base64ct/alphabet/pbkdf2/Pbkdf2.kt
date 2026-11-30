// port-lint: source alphabet/pbkdf2.rs
package io.github.kotlinmania.base64ct.alphabet.pbkdf2

import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep
import io.github.kotlinmania.base64ct.encoding.Encoding

internal typealias Unpadded = Base64Pbkdf2

/**
 * PBKDF2 Base64: variant of unpadded standard Base64 with `.` instead of `+`.
 *
 * ```text
 * [A-Z]      [a-z]      [0-9]      .     /
 * 0x41-0x5a, 0x61-0x7a, 0x30-0x39, 0x2e, 0x2f
 * ```
 */
public data object Base64Pbkdf2 : Encoding {
    override val BASE: Int = 'A'.code
    override val DECODER: List<DecodeStep>
        get() = io.github.kotlinmania.base64ct.alphabet.pbkdf2.DECODER
    override val ENCODER: List<EncodeStep>
        get() = io.github.kotlinmania.base64ct.alphabet.pbkdf2.ENCODER
    override val PADDED: Boolean = false
    override val unpadded: Encoding
        get() = this
}

private val DECODER: List<DecodeStep> =
    listOf(
        DecodeStep.Range('A'.code, 'Z'.code, -64),
        DecodeStep.Range('a'.code, 'z'.code, -70),
        DecodeStep.Range('0'.code, '9'.code, 5),
        DecodeStep.Eq('.'.code, 63),
        DecodeStep.Eq('/'.code, 64),
    )

private val ENCODER: List<EncodeStep> =
    listOf(
        EncodeStep.Diff(25, 6),
        EncodeStep.Diff(51, -75),
        EncodeStep.Diff(61, -('.'.code - 0x22)),
        EncodeStep.Diff(62, '/'.code - '.'.code - 1),
    )
