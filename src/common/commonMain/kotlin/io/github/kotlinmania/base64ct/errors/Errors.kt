// port-lint: source errors.rs
package io.github.kotlinmania.base64ct.errors

import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.str.error.Utf8Error

// Error types

internal const val INVALID_ENCODING_MSG: String = "invalid Base64 encoding"
internal const val INVALID_LENGTH_MSG: String = "invalid Base64 length"

/**
 * Insufficient output buffer length.
 */
public data object InvalidLengthError {
    override fun toString(): String = INVALID_LENGTH_MSG

    public fun fmt(): String = INVALID_LENGTH_MSG

    public fun fmt(f: StringBuilder): StringBuilder = f.append(INVALID_LENGTH_MSG)

    public fun debugFmt(f: StringBuilder) {
        DebugStruct(f, "InvalidLengthError").finish()
    }

    public fun toError(): Error = Error.InvalidLength
}

/**
 * Invalid encoding of provided Base64 string.
 */
public data object InvalidEncodingError {
    override fun toString(): String = INVALID_ENCODING_MSG

    public fun fmt(): String = INVALID_ENCODING_MSG

    public fun fmt(f: StringBuilder): StringBuilder = f.append(INVALID_ENCODING_MSG)

    public fun debugFmt(f: StringBuilder) {
        DebugStruct(f, "InvalidEncodingError").finish()
    }

    public fun toError(): Error = Error.InvalidEncoding
}

/**
 * Generic error, union of [InvalidLengthError] and [InvalidEncodingError].
 */
public enum class Error {
    /**
     * Invalid encoding of provided Base64 string.
     */
    InvalidEncoding,

    /**
     * Insufficient output buffer length.
     */
    InvalidLength,
    ;

    override fun toString(): String =
        when (this) {
            InvalidEncoding -> INVALID_ENCODING_MSG
            InvalidLength -> INVALID_LENGTH_MSG
        }

    public fun fmt(): String = toString()

    public fun fmt(f: StringBuilder): StringBuilder {
        val s =
            when (this) {
                InvalidEncoding -> INVALID_ENCODING_MSG
                InvalidLength -> INVALID_LENGTH_MSG
            }
        return f.append(s)
    }

    public fun debugFmt(f: StringBuilder) {
        DebugStruct(f, name).finish()
    }

    public companion object {
        public fun from(error: InvalidEncodingError): Error = InvalidEncoding

        public fun from(error: InvalidLengthError): Error = InvalidLength

        internal fun fromUtf8Error(error: Utf8Error): Error = InvalidEncoding
    }
}
