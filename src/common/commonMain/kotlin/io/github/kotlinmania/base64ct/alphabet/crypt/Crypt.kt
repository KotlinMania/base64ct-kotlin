// port-lint: source alphabet/crypt.rs
package io.github.kotlinmania.base64ct.alphabet.crypt

import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep
import io.github.kotlinmania.base64ct.encoding.Encoding

// `crypt(3)` Base64 encoding.

internal typealias Unpadded = Base64Crypt

/**
 * DEPRECATED: non-standard big endian variant of the `crypt(3)` Base64 encoding.
 *
 * ```text
 * [.-9]      [A-Z]      [a-z]
 * 0x2e-0x39, 0x41-0x5a, 0x61-0x7a
 * ```
 *
 * This encodes using a big endian variant of Base64. Most modern algorithms which can be
 * used via `crypt(3)` use the [io.github.kotlinmania.base64ct.alphabet.shacrypt.Base64ShaCrypt] encoding.
 */
public data object Base64Crypt : Encoding {
    override val BASE: Int = '.'.code

    override val DECODER: List<DecodeStep> =
        listOf(
            DecodeStep.Range('.'.code, '9'.code, -45),
            DecodeStep.Range('A'.code, 'Z'.code, -52),
            DecodeStep.Range('a'.code, 'z'.code, -58),
        )

    override val ENCODER: List<EncodeStep> =
        listOf(
            EncodeStep.Apply('9'.code, 7),
            EncodeStep.Apply('Z'.code, 6),
        )

    override val PADDED: Boolean = false

    override val unpadded: Encoding
        get() = this
}
