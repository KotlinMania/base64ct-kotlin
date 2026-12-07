// port-lint: source line_ending.rs
package io.github.kotlinmania.base64ct.lineending

// Line endings.

/**
 * Carriage return.
 */
internal const val CHAR_CR: Byte = 0x0d

/**
 * Line feed.
 */
internal const val CHAR_LF: Byte = 0x0a

/**
 * Line endings: variants of newline characters that can be used with Base64.
 *
 * Use [LineEnding.default] to get an appropriate line ending for the
 * current operating system.
 */
public enum class LineEnding {
    /**
     * Carriage return: `\r` (Pre-OS X Macintosh).
     */
    CR,

    /**
     * Line feed: `\n` (Unix OSes).
     */
    LF,

    /**
     * Carriage return + line feed: `\r\n` (Windows).
     */
    CRLF,
    ;

    /**
     * Get the byte serialization of this [LineEnding].
     */
    public fun asBytes(): ByteArray =
        when (this) {
            CR -> byteArrayOf(CHAR_CR)
            LF -> byteArrayOf(CHAR_LF)
            CRLF -> byteArrayOf(CHAR_CR, CHAR_LF)
        }

    /**
     * Get the encoded length of this [LineEnding].
     */
    public fun len(): Int = asBytes().size

    public companion object {
        /**
         * Default line ending matching conventions for the target OS.
         */
        public fun default(): LineEnding = platformLineEnding()
    }
}

internal expect fun platformLineEnding(): LineEnding
