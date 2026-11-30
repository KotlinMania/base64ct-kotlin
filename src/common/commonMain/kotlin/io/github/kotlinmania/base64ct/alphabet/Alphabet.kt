// port-lint: source alphabet.rs
package io.github.kotlinmania.base64ct.alphabet

import io.github.kotlinmania.base64ct.ByteSlice
import io.github.kotlinmania.base64ct.encoding.Encoding

// Base64 alphabets.

/**
 * Core encoder/decoder functions for a particular Base64 alphabet.
 */
public interface Alphabet {
    /**
     * First character in this Base64 alphabet.
     */
    public val BASE: Int

    /**
     * Decoder passes.
     */
    public val DECODER: List<DecodeStep>

    /**
     * Encoder passes.
     */
    public val ENCODER: List<EncodeStep>

    /**
     * Is this encoding padded?
     */
    public val PADDED: Boolean

    /**
     * Unpadded equivalent of this alphabet.
     *
     * For alphabets that are unpadded to begin with, this should be `this`.
     */
    public val unpadded: Encoding

    /**
     * Decode 3 bytes of a Base64 message.
     */
    public fun decode3bytes(src: ByteSlice, dst: ByteSlice): Int {
        check(src.size == 4) { "expected 4 source bytes, got ${src.size}" }
        check(dst.size >= 3) { "dst too short: ${dst.size}" }

        val c0 = decode6bits(src[0])
        val c1 = decode6bits(src[1])
        val c2 = decode6bits(src[2])
        val c3 = decode6bits(src[3])

        dst[0] = ((c0 shl 2) or (c1 shr 4)).toByte()
        dst[1] = ((c1 shl 4) or (c2 shr 2)).toByte()
        dst[2] = ((c2 shl 6) or c3).toByte()

        return ((c0 or c1 or c2 or c3) shr 8) and 1
    }

    /**
     * Decode 6-bits of a Base64 message.
     */
    public fun decode6bits(src: Byte): Int {
        val srcVal = src.toInt() and 0xFF
        var ret = -1

        for (step in DECODER) {
            ret +=
                when (step) {
                    is DecodeStep.Range -> {
                        // Compute exclusive range from inclusive one
                        val start = step.start - 1
                        val end = step.endInclusive + 1
                        (((start - srcVal) and (srcVal - end)) shr 8) and (srcVal + step.offset)
                    }

                    is DecodeStep.Eq -> {
                        val start = step.value - 1
                        val end = step.value + 1
                        (((start - srcVal) and (srcVal - end)) shr 8) and step.offset
                    }
                }
        }

        return ret
    }

    /**
     * Encode 3-bytes of a Base64 message.
     */
    public fun encode3bytes(src: ByteSlice, dst: ByteSlice) {
        check(src.size == 3) { "expected 3 source bytes, got ${src.size}" }
        check(dst.size >= 4) { "dst too short: ${dst.size}" }

        val b0 = src[0].toInt() and 0xFF
        val b1 = src[1].toInt() and 0xFF
        val b2 = src[2].toInt() and 0xFF

        dst[0] = encode6bits(b0 shr 2)
        dst[1] = encode6bits(((b0 shl 4) or (b1 shr 4)) and 63)
        dst[2] = encode6bits(((b1 shl 2) or (b2 shr 6)) and 63)
        dst[3] = encode6bits(b2 and 63)
    }

    /**
     * Encode 6-bits of a Base64 message.
     */
    public fun encode6bits(src: Int): Byte {
        var diff = src + BASE

        for (step in ENCODER) {
            diff +=
                when (step) {
                    is EncodeStep.Apply -> ((step.threshold - diff) shr 8) and step.offset
                    is EncodeStep.Diff -> ((step.threshold - src) shr 8) and step.offset
                }
        }

        return diff.toByte()
    }
}

/**
 * Constant-time decoder step.
 */
public sealed class DecodeStep {
    /**
     * Match the given inclusive byte range, offsetting the input on match.
     */
    public data class Range(
        public val start: Int,
        public val endInclusive: Int,
        public val offset: Int,
    ) : DecodeStep()

    /**
     * Match the given byte value, returning the associated offset on match.
     */
    public data class Eq(
        public val value: Int,
        public val offset: Int,
    ) : DecodeStep()
}

/**
 * Constant-time encoder step.
 */
public sealed class EncodeStep {
    /**
     * Apply the given offset to the cumulative result on match.
     */
    public data class Apply(
        public val threshold: Int,
        public val offset: Int,
    ) : EncodeStep()

    /**
     * Compute a difference using the given offset on match.
     */
    public data class Diff(
        public val threshold: Int,
        public val offset: Int,
    ) : EncodeStep()
}
