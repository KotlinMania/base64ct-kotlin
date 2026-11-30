// port-lint: source alphabet/bcrypt.rs
package io.github.kotlinmania.base64ct.alphabet.bcrypt

import io.github.kotlinmania.base64ct.alphabet.Alphabet
import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep

// bcrypt Base64 encoding.

public typealias Unpadded = Any

/**
 * bcrypt Base64 encoding.
 *
 * ```text
 * ./         [A-Z]      [a-z]     [0-9]
 * 0x2e-0x2f, 0x41-0x5a, 0x61-0x7a, 0x30-0x39
 * ```
 */
public open class Base64Bcrypt : Alphabet<Base64Bcrypt> {
    public open fun clone(): Base64Bcrypt = Base64Bcrypt()

    public companion object {
        public val BASE: UByte = 46u.toUByte()

        public val DECODER: List<DecodeStep> = listOf(DecodeStep.Range(46u.toUByte()..47u.toUByte(), -45), DecodeStep.Range(65u.toUByte()..90u.toUByte(), -62), DecodeStep.Range(97u.toUByte()..122u.toUByte(), -68), DecodeStep.Range(48u.toUByte()..57u.toUByte(), 7))

        public val ENCODER: List<EncodeStep> = listOf(EncodeStep.Apply(47u.toUByte(), 17), EncodeStep.Apply(90u.toUByte(), 6), EncodeStep.Apply(122u.toUByte(), -75))

        public val PADDED: Boolean = false
    }
}
