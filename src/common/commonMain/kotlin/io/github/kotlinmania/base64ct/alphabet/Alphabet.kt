// port-lint: source alphabet.rs
package io.github.kotlinmania.base64ct.alphabet

import io.github.kotlinmania.rustlang.core.ops.range.RangeInclusive
import kotlin.experimental.and
import kotlin.experimental.or

// Base64 alphabets.

/**
 * Core encoder/decoder functions for a particular Base64 alphabet.
 */
public interface Alphabet<out Unpadded> {
    /**
     * First character in this Base64 alphabet.
     */
    public val BASE: UByte

    /**
     * Decoder passes
     */
    public val DECODER: List<DecodeStep>

    /**
     * Encoder passes
     */
    public val ENCODER: List<EncodeStep>

    /**
     * Is this encoding padded?
     */
    public val PADDED: Boolean

    /**
     * Decode 3 bytes of a Base64 message.
     */
    public fun decode3bytes(src: List<UByte>, dst: MutableList<UByte>): Short {
        check(src.size == 4)
        check(dst.size >= 3) { "dst too short: ${dst.size}" }
        val c0 = this.decode6bits(src[0])
        val c1 = this.decode6bits(src[1])
        val c2 = this.decode6bits(src[2])
        val c3 = this.decode6bits(src[3])
        dst[0] = ((((c0.toInt() shl 2).toShort()).toInt() or ((c1.toInt() shr 4).toShort()).toInt()).toShort()).toUByte()
        dst[1] = ((((c1.toInt() shl 4).toShort()).toInt() or ((c2.toInt() shr 2).toShort()).toInt()).toShort()).toUByte()
        dst[2] = ((((c2.toInt() shl 6).toShort()).toInt() or c3.toInt()).toShort()).toUByte()
        return (((((((((c0.toInt() or c1.toInt()).toShort()).toInt() or c2.toInt()).toShort()).toInt() or c3.toInt()).toShort()).toInt() shr 8).toShort()).toInt() and (1.toShort()).toInt()).toShort()
    }

    /**
     * Decode 6-bits of a Base64 message.
     */
    public fun decode6bits(src: UByte): Short {
        var ret: Short = (-1).toShort()
        for (step in Alphabet.DECODER) {
            ret +=
                when (step) {
                    is DecodeStep.Range -> {
                        val (range, offset) = step
                        // Compute exclusive range from inclusive one
                        val start = range.start().toShort() - 1
                        val end = range.end().toShort() + 1
                        ((((((start - src.toShort()).toInt() and (src.toShort() - end).toInt()).toShort()).toInt() shr 8).toShort()).toInt() and (src.toShort() + offset).toInt()).toShort()
                    }
                    is DecodeStep.Eq -> {
                        val (value, offset1) = step
                        val start1 = value.toShort() - 1
                        val end1 = value.toShort() + 1
                        ((((((start1 - src.toShort()).toInt() and (src.toShort() - end1).toInt()).toShort()).toInt() shr 8).toShort()).toInt() and offset1.toInt()).toShort()
                    }
                }
        }
        return ret
    }

    /**
     * Encode 3-bytes of a Base64 message.
     */
    public fun encode3bytes(src: List<UByte>, dst: MutableList<UByte>) {
        check(src.size == 3)
        check(dst.size >= 4) { "dst too short: ${dst.size}" }
        val b0 = src[0].toShort()
        val b1 = src[1].toShort()
        val b2 = src[2].toShort()
        dst[0] = this.encode6bits((b0.toInt() shr 2).toShort())
        dst[1] = this.encode6bits((((((b0.toInt() shl 4).toShort()).toInt() or ((b1.toInt() shr 4).toShort()).toInt()).toShort()).toInt() and (63.toShort()).toInt()).toShort())
        dst[2] = this.encode6bits((((((b1.toInt() shl 2).toShort()).toInt() or ((b2.toInt() shr 6).toShort()).toInt()).toShort()).toInt() and (63.toShort()).toInt()).toShort())
        dst[3] = this.encode6bits((b2.toInt() and (63.toShort()).toInt()).toShort())
    }

    /**
     * Encode 6-bits of a Base64 message.
     */
    public fun encode6bits(src: Short): UByte {
        var diff = src + Alphabet.BASE.toShort()
        for (step in Alphabet.ENCODER) {
            diff +=
                when (step) {
                    is EncodeStep.Apply -> {
                        val (threshold, offset) = step
                        ((((threshold.toShort() - diff).toInt() shr 8).toShort()).toInt() and offset.toInt()).toShort()
                    }
                    is EncodeStep.Diff -> {
                        val (threshold1, offset1) = step
                        ((((threshold1.toShort() - src).toInt() shr 8).toShort()).toInt() and offset1.toInt()).toShort()
                    }
                }
        }
        return diff.toUByte()
    }
}

/**
 * Constant-time decoder step.
 */
public sealed class DecodeStep {
    /**
     * Match the given range, offsetting the input on match.
     */
    public class Range internal constructor(field0CtorArg: RangeInclusive<UByte>, public var field1: Short) : DecodeStep() {
        public var field0: RangeInclusive<UByte> = field0CtorArg
            internal set

        public operator fun component1(): RangeInclusive<UByte> = this.field0

        public operator fun component2(): Short = this.field1

        public fun copy(field0: RangeInclusive<UByte> = this.field0, field1: Short = this.field1): Range = Range(field0CtorArg = field0, field1 = field1)

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Range) return false
            if (this.field0 != other.field0) return false
            if (this.field1 != other.field1) return false
            return true
        }

        override fun hashCode(): Int {
            var result = this.field0.hashCode()
            result = 31 * result + this.field1.hashCode()
            return result
        }

        public companion object {
            public operator fun invoke(
                field0: RangeInclusive<UByte>,
                field1: Short,
            ): Range = Range(
                field0CtorArg = field0,
                field1 = field1,
            )
        }
    }
    /**
     * Match the given value, returning the associated offset on match.
     */
    public data class Eq(public var field0: UByte, public var field1: Short) : DecodeStep()
}

/**
 * Constant-time encoder step.
 */
public sealed class EncodeStep {
    /**
     * Apply the given offset to the cumulative result on match.
     */
    public data class Apply(public var field0: UByte, public var field1: Short) : EncodeStep()
    /**
     * Compute a difference using the given offset on match.
     */
    public data class Diff(public var field0: UByte, public var field1: Short) : EncodeStep()
}
