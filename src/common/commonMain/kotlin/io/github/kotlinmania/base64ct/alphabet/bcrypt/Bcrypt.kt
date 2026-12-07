// port-lint: source alphabet/bcrypt.rs
package io.github.kotlinmania.base64ct.alphabet.bcrypt

import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep
import io.github.kotlinmania.base64ct.encoding.Encoding

// bcrypt Base64 encoding.

internal typealias Unpadded = Base64Bcrypt

/**
 * bcrypt Base64 encoding.
 *
 * ```text
 * ./         [A-Z]      [a-z]     [0-9]
 * 0x2e-0x2f, 0x41-0x5a, 0x61-0x7a, 0x30-0x39
 * ```
 */
public data object Base64Bcrypt : Encoding {
    override val BASE: Int = '.'.code

    override val DECODER: List<DecodeStep> =
        listOf(
            DecodeStep.Range('.'.code, '/'.code, -45),
            DecodeStep.Range('A'.code, 'Z'.code, -62),
            DecodeStep.Range('a'.code, 'z'.code, -68),
            DecodeStep.Range('0'.code, '9'.code, 7),
        )

    override val ENCODER: List<EncodeStep> =
        listOf(
            EncodeStep.Apply('/'.code, 17),
            EncodeStep.Apply('Z'.code, 6),
            EncodeStep.Apply('z'.code, -75),
        )

    override val PADDED: Boolean = false

    override val unpadded: Encoding
        get() = this
}
