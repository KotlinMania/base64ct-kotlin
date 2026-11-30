// port-lint: source alphabet/pbkdf2.rs
package io.github.kotlinmania.base64ct.alphabet.pbkdf2

import io.github.kotlinmania.base64ct.alphabet.Alphabet
import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep

public typealias Unpadded = Any

/**
 * PBKDF2 Base64: variant of unpadded standard Base64 with `.` instead of `+`.
 *
 * ```text
 * [A-Z]      [a-z]      [0-9]      .     /
 * 0x41-0x5a, 0x61-0x7a, 0x30-0x39, 0x2e, 0x2f
 * ```
 */
public open class Base64Pbkdf2 : Alphabet<Base64Pbkdf2> {
    public open fun clone(): Base64Pbkdf2 = Base64Pbkdf2()

    public companion object {
        public val BASE: UByte = 65u.toUByte()

        public val DECODER: List<DecodeStep> = DECODER

        public val ENCODER: List<EncodeStep> = ENCODER

        public val PADDED: Boolean = false
    }
}

public val DECODER: List<DecodeStep> = listOf(DecodeStep.Range(65u.toUByte()..90u.toUByte(), -64), DecodeStep.Range(97u.toUByte()..122u.toUByte(), -70), DecodeStep.Range(48u.toUByte()..57u.toUByte(), 5), DecodeStep.Eq(46u.toUByte(), 63), DecodeStep.Eq(47u.toUByte(), 64))

public val ENCODER: List<EncodeStep> = listOf(EncodeStep.Diff(25, 6), EncodeStep.Diff(51, -75), EncodeStep.Diff(61, -((46u.toUByte()).toShort() - 0x22)), EncodeStep.Diff(62, (47u.toUByte()).toShort() - (46u.toUByte()).toShort() - 1))
