// port-lint: source alphabet/shacrypt.rs
package io.github.kotlinmania.base64ct.alphabet.shacrypt

import io.github.kotlinmania.base64ct.alphabet.Alphabet
import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep
import kotlin.experimental.and
import kotlin.experimental.or

// `crypt(3)` Base64 encoding for sha* family.

public typealias Unpadded = Any

/**
 * `crypt(3)` Base64 encoding.
 *
 * This is the standard Base64 encoding used by password hashes for the following schemes:
 * - MD5-Crypt
 * - scrypt
 * - SHA1-Crypt
 * - SHA256-Crypt
 * - SHA512-Crypt
 * - yescrypt
 *
 * ```text
 * [.-9]      [A-Z]      [a-z]
 * 0x2e-0x39, 0x41-0x5a, 0x61-0x7a
 * ```
 */
public open class Base64ShaCrypt : Alphabet<Base64ShaCrypt> {
    public open fun clone(): Base64ShaCrypt = Base64ShaCrypt()

    public companion object {
        public val BASE: UByte = 46u.toUByte()

        public val DECODER: List<DecodeStep> = listOf(DecodeStep.Range(46u.toUByte()..57u.toUByte(), -45), DecodeStep.Range(65u.toUByte()..90u.toUByte(), -52), DecodeStep.Range(97u.toUByte()..122u.toUByte(), -58))

        public val ENCODER: List<EncodeStep> = listOf(EncodeStep.Apply(57u.toUByte(), 7), EncodeStep.Apply(90u.toUByte(), 6))

        public val PADDED: Boolean = false

        public fun decode3bytes(src: List<UByte>, dst: MutableList<UByte>): Short {
            check(src.size == 4)
            check(dst.size >= 3) { "dst too short: ${dst.size}" }
            val c0 = Base64ShaCrypt.decode6bits(src[0])
            val c1 = Base64ShaCrypt.decode6bits(src[1])
            val c2 = Base64ShaCrypt.decode6bits(src[2])
            val c3 = Base64ShaCrypt.decode6bits(src[3])
            dst[0] = (c0 or ((c1 and 0x3) shl 6)).toUByte()
            dst[1] = ((c1 shr 2) or ((c2 and 0xF) shl 4)).toUByte()
            dst[2] = ((c2 shr 4) or (c3 shl 2)).toUByte()
            return (((((((((c0.toInt() or c1.toInt()).toShort()).toInt() or c2.toInt()).toShort()).toInt() or c3.toInt()).toShort()).toInt() shr 8).toShort()).toInt() and 1.toInt()).toShort()
        }

        public fun encode3bytes(src: List<UByte>, dst: MutableList<UByte>) {
            check(src.size == 3)
            check(dst.size >= 4) { "dst too short: ${dst.size}" }
            val b0 = src[0].toShort()
            val b1 = src[1].toShort()
            val b2 = src[2].toShort()
            dst[0] = Base64ShaCrypt.encode6bits((b0.toInt() and (63.toShort()).toInt()).toShort())
            dst[1] = Base64ShaCrypt.encode6bits((((((b1.toInt() shl 2).toShort()).toInt() or ((b0.toInt() shr 6).toShort()).toInt()).toShort()).toInt() and (63.toShort()).toInt()).toShort())
            dst[2] = Base64ShaCrypt.encode6bits((((((b2.toInt() shl 4).toShort()).toInt() or ((b1.toInt() shr 4).toShort()).toInt()).toShort()).toInt() and (63.toShort()).toInt()).toShort())
            dst[3] = Base64ShaCrypt.encode6bits((b2.toInt() shr 2).toShort())
        }
    }
}
