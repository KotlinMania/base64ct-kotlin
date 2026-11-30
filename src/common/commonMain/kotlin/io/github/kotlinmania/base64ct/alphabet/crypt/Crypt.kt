// port-lint: source alphabet/crypt.rs
package io.github.kotlinmania.base64ct.alphabet.crypt

import io.github.kotlinmania.base64ct.alphabet.Alphabet
import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep

// `crypt(3)` Base64 encoding.

public typealias Unpadded = Any

/**
 * DEPRECATED: non-standard big endian variant of the `crypt(3)` Base64 encoding.
 *
 * ```text
 * [.-9]      [A-Z]      [a-z]
 * 0x2e-0x39, 0x41-0x5a, 0x61-0x7a
 * ```
 *
 * <div class="warning">
 * This encodes using a big endian variant of Base64. Most modern algorithms which can be
 * used via `crypt(3)` use the [`Base64ShaCrypt`][Base64ShaCrypt] encoding.
 * </div>
 */
public open class Base64Crypt : Alphabet<Base64Crypt> {
    public open fun clone(): Base64Crypt = Base64Crypt()

    public companion object {
        public val BASE: UByte = 46u.toUByte()

        public val DECODER: List<DecodeStep> = listOf(DecodeStep.Range(46u.toUByte()..57u.toUByte(), -45), DecodeStep.Range(65u.toUByte()..90u.toUByte(), -52), DecodeStep.Range(97u.toUByte()..122u.toUByte(), -58))

        public val ENCODER: List<EncodeStep> = listOf(EncodeStep.Apply(57u.toUByte(), 7), EncodeStep.Apply(90u.toUByte(), 6))

        public val PADDED: Boolean = false
    }
}
