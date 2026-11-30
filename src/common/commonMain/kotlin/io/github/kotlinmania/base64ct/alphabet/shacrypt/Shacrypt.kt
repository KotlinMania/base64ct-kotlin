// port-lint: source alphabet/shacrypt.rs
package io.github.kotlinmania.base64ct.alphabet.shacrypt

import io.github.kotlinmania.base64ct.ByteSlice
import io.github.kotlinmania.base64ct.alphabet.DecodeStep
import io.github.kotlinmania.base64ct.alphabet.EncodeStep
import io.github.kotlinmania.base64ct.encoding.Encoding

// `crypt(3)` Base64 encoding for sha* family.

internal typealias Unpadded = Base64ShaCrypt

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
public data object Base64ShaCrypt : Encoding {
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

    override fun decode3bytes(src: ByteSlice, dst: ByteSlice): Int {
        check(src.size == 4) { "expected 4 source bytes, got ${src.size}" }
        check(dst.size >= 3) { "dst too short: ${dst.size}" }

        val c0 = decode6bits(src[0])
        val c1 = decode6bits(src[1])
        val c2 = decode6bits(src[2])
        val c3 = decode6bits(src[3])

        dst[0] = (c0 or ((c1 and 0x3) shl 6)).toByte()
        dst[1] = ((c1 shr 2) or ((c2 and 0xF) shl 4)).toByte()
        dst[2] = ((c2 shr 4) or (c3 shl 2)).toByte()

        return ((c0 or c1 or c2 or c3) shr 8) and 1
    }

    override fun encode3bytes(src: ByteSlice, dst: ByteSlice) {
        check(src.size == 3) { "expected 3 source bytes, got ${src.size}" }
        check(dst.size >= 4) { "dst too short: ${dst.size}" }

        val b0 = src[0].toInt() and 0xFF
        val b1 = src[1].toInt() and 0xFF
        val b2 = src[2].toInt() and 0xFF

        dst[0] = encode6bits(b0 and 63)
        dst[1] = encode6bits(((b1 shl 2) or (b0 shr 6)) and 63)
        dst[2] = encode6bits(((b2 shl 4) or (b1 shr 4)) and 63)
        dst[3] = encode6bits(b2 shr 2)
    }
}
