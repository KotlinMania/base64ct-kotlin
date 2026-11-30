// port-lint: source errors.rs
package io.github.kotlinmania.base64ct.errors

import io.github.kotlinmania.rustlang.core.result.Result

// Error types

public val INVALID_ENCODING_MSG: String = "invalid Base64 encoding"

public val INVALID_LENGTH_MSG: String = "invalid Base64 length"

/**
 * Insufficient output buffer length.
 */
public open class InvalidLengthError : Error {
    public open fun clone(): InvalidLengthError = InvalidLengthError()

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> = run { f.append(INVALID_LENGTH_MSG); Result.Ok<Unit, Unit>(Unit) }

    public companion object
}

/**
 * Invalid encoding of provided Base64 string.
 */
public open class InvalidEncodingError : Error {
    public open fun clone(): InvalidEncodingError = InvalidEncodingError()

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> = run { f.append(INVALID_ENCODING_MSG); Result.Ok<Unit, Unit>(Unit) }

    public companion object
}

/**
 * Generic error, union of [InvalidLengthError] and [InvalidEncodingError].
 */
public sealed class Error {
    /**
     * Invalid encoding of provided Base64 string.
     */
    public data object InvalidEncoding : Error()
    /**
     * Insufficient output buffer length.
     */
    public data object InvalidLength : Error()

    public fun rustEquals(other: Error): Boolean = this == other

    private fun kmDiscriminant(): Int =
        when (this) {
        InvalidEncoding -> 0
        InvalidLength -> 1
        }

    public fun toByte(): Byte = kmDiscriminant().toByte()

    public fun toUByte(): UByte = kmDiscriminant().toUByte()

    public fun toShort(): Short = kmDiscriminant().toShort()

    public fun toUShort(): UShort = kmDiscriminant().toUShort()

    public fun toInt(): Int = kmDiscriminant()

    public fun toUInt(): UInt = kmDiscriminant().toUInt()

    public fun toLong(): Long = kmDiscriminant().toLong()

    public fun toULong(): ULong = kmDiscriminant().toULong()

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> {
        val s =
            when (this) {
                Error.InvalidEncoding -> INVALID_ENCODING_MSG
                Error.InvalidLength -> INVALID_LENGTH_MSG
            }
        return run { f.append(s); Result.Ok<Unit, Unit>(Unit) }
    }

    public companion object {
        public fun from(arg0: InvalidEncodingError): Error = Error.InvalidEncoding

        public fun from(arg0: InvalidLengthError): Error = Error.InvalidLength

        public fun from(arg0: Utf8Error): Error = Error.InvalidEncoding
    }
}

public fun fromError(err: Error): Error {
    // Note(tarcieri): better customize `ErrorKind`?
    return Error.new(ErrorKind.InvalidData, err)
}
