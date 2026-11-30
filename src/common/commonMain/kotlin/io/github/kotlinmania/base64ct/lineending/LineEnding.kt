// port-lint: source line_ending.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.base64ct.lineending

// Line endings.

/**
 * Carriage return
 */
public val CHAR_CR: UByte = 0x0du.toUByte()

/**
 * Line feed
 */
public val CHAR_LF: UByte = 0x0au.toUByte()

/**
 * Line endings: variants of newline characters that can be used with Base64.
 *
 * Use [LineEnding.default] to get an appropriate line ending for the
 * current operating system.
 */
public sealed class LineEnding {
    /**
     * Carriage return: `\r` (Pre-OS X Macintosh)
     */
    public data object CR : LineEnding()
    /**
     * Line feed: `\n` (Unix OSes)
     */
    public data object LF : LineEnding()
    /**
     * Carriage return + line feed: `\r\n` (Windows)
     */
    public data object Crlf : LineEnding()

    public fun rustEquals(other: LineEnding): Boolean = this == other

    private fun kmDiscriminant(): Int =
        when (this) {
        CR -> 0
        LF -> 1
        Crlf -> 2
        }

    public fun toByte(): Byte = kmDiscriminant().toByte()

    public fun toUByte(): UByte = kmDiscriminant().toUByte()

    public fun toShort(): Short = kmDiscriminant().toShort()

    public fun toUShort(): UShort = kmDiscriminant().toUShort()

    public fun toInt(): Int = kmDiscriminant()

    public fun toUInt(): UInt = kmDiscriminant().toUInt()

    public fun toLong(): Long = kmDiscriminant().toLong()

    public fun toULong(): ULong = kmDiscriminant().toULong()

    /**
     * Get the byte serialization of this [LineEnding].
     */
    public open fun asBytes(): List<UByte> =
        when (this) {
            LineEnding.CR -> ubyteArrayOf(CHAR_CR)
            LineEnding.LF -> ubyteArrayOf(CHAR_LF)
            LineEnding.Crlf -> ubyteArrayOf(CHAR_CR, CHAR_LF)
        }

    /**
     * Get the encoded length of this [LineEnding].
     */
    public open fun len(): Int = this.asBytes().size

    public companion object {
        // Default line ending matches conventions for target OS
        public fun default(): LineEnding = LineEnding.Crlf
    }
}
