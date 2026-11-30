package io.github.kotlinmania.base64ct

import io.github.kotlinmania.base64ct.decoder.Decoder
import io.github.kotlinmania.base64ct.encoder.EncodedOutput
import io.github.kotlinmania.base64ct.encoder.Encoder
import io.github.kotlinmania.base64ct.encoding.Encoding
import io.github.kotlinmania.base64ct.errors.Error
import io.github.kotlinmania.base64ct.errors.InvalidEncodingError
import io.github.kotlinmania.base64ct.errors.InvalidLengthError

/**
 * Shared diagnostic base for fallible Base64 operations whose error type is [Error].
 */
public abstract class Base64Result internal constructor(
    public val error: Error?,
) {
    public val isSuccess: Boolean
        get() = error == null

    public val isFailure: Boolean
        get() = error != null

    public fun isOk(): Boolean = error == null

    public fun isErr(): Boolean = error != null

    public fun errorOrNull(): Error? = error
}

/** Outcome of decoding Base64 into a [ByteSlice] view. */
public class DecodeResult internal constructor(
    public val value: ByteSlice?,
    error: Error?,
) : Base64Result(error) {
    init {
        require((value == null) != (error == null))
    }

    public fun getOrNull(): ByteSlice? = value

    public fun unwrap(): ByteSlice =
        value ?: throw IllegalStateException("called unwrap on Err(${checkNotNull(error)})")

    public fun unwrapErr(): Error =
        error ?: throw IllegalStateException("called unwrapErr on Ok($value)")

    override fun equals(other: Any?): Boolean =
        this === other || (other is DecodeResult && value == other.value && error == other.error)

    override fun hashCode(): Int = 31 * (value?.hashCode() ?: 0) + (error?.hashCode() ?: 0)

    override fun toString(): String = if (value != null) "Ok($value)" else "Err($error)"

    public companion object {
        public fun ok(value: ByteSlice): DecodeResult = DecodeResult(value, null)

        public fun failure(error: Error): DecodeResult = DecodeResult(null, error)
    }
}

/** Outcome of in-place Base64 decoding with [InvalidEncodingError] diagnostics. */
public class DecodeInPlaceResult internal constructor(
    public val value: ByteSlice?,
    public val error: InvalidEncodingError?,
) {
    init {
        require((value == null) != (error == null))
    }

    public val isSuccess: Boolean
        get() = error == null

    public val isFailure: Boolean
        get() = error != null

    public fun isOk(): Boolean = error == null

    public fun isErr(): Boolean = error != null

    public fun getOrNull(): ByteSlice? = value

    public fun errorOrNull(): InvalidEncodingError? = error

    public fun unwrap(): ByteSlice =
        value ?: throw IllegalStateException("called unwrap on Err(${checkNotNull(error)})")

    public fun unwrapErr(): InvalidEncodingError =
        error ?: throw IllegalStateException("called unwrapErr on Ok($value)")

    override fun equals(other: Any?): Boolean =
        this === other || (other is DecodeInPlaceResult && value == other.value && error == other.error)

    override fun hashCode(): Int = 31 * (value?.hashCode() ?: 0) + (error?.hashCode() ?: 0)

    override fun toString(): String = if (value != null) "Ok($value)" else "Err($error)"

    public companion object {
        public fun ok(value: ByteSlice): DecodeInPlaceResult = DecodeInPlaceResult(value, null)

        public fun failure(error: InvalidEncodingError): DecodeInPlaceResult = DecodeInPlaceResult(null, error)
    }
}

/** Outcome of allocating Base64 decode into a [ByteArray]. */
public class DecodeVectorResult internal constructor(
    public val value: ByteArray?,
    error: Error?,
) : Base64Result(error) {
    init {
        require((value == null) != (error == null))
    }

    public fun getOrNull(): ByteArray? = value

    public fun unwrap(): ByteArray =
        value ?: throw IllegalStateException("called unwrap on Err(${checkNotNull(error)})")

    public fun unwrapErr(): Error =
        error ?: throw IllegalStateException("called unwrapErr on Ok(${value?.contentToString()})")

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DecodeVectorResult) return false
        val bytesMatch =
            when {
                value != null && other.value != null -> value.contentEquals(other.value)
                else -> value === other.value
            }
        return bytesMatch && error == other.error
    }

    override fun hashCode(): Int = 31 * (value?.contentHashCode() ?: 0) + (error?.hashCode() ?: 0)

    override fun toString(): String = if (value != null) "Ok(${value.contentToString()})" else "Err($error)"

    public companion object {
        public fun ok(value: ByteArray): DecodeVectorResult = DecodeVectorResult(value, null)

        public fun failure(error: Error): DecodeVectorResult = DecodeVectorResult(null, error)
    }
}

/** Outcome of slice-based Base64 encoding with [InvalidLengthError] diagnostics. */
public class EncodeSliceResult internal constructor(
    public val value: String?,
    public val error: InvalidLengthError?,
) {
    init {
        require((value == null) != (error == null))
    }

    public val isSuccess: Boolean
        get() = error == null

    public val isFailure: Boolean
        get() = error != null

    public fun isOk(): Boolean = error == null

    public fun isErr(): Boolean = error != null

    public fun getOrNull(): String? = value

    public fun errorOrNull(): InvalidLengthError? = error

    public fun unwrap(): String =
        value ?: throw IllegalStateException("called unwrap on Err(${checkNotNull(error)})")

    public fun unwrapErr(): InvalidLengthError =
        error ?: throw IllegalStateException("called unwrapErr on Ok($value)")

    override fun equals(other: Any?): Boolean =
        this === other || (other is EncodeSliceResult && value == other.value && error == other.error)

    override fun hashCode(): Int = 31 * (value?.hashCode() ?: 0) + (error?.hashCode() ?: 0)

    override fun toString(): String = if (value != null) "Ok($value)" else "Err($error)"

    public companion object {
        public fun ok(value: String): EncodeSliceResult = EncodeSliceResult(value, null)

        public fun failure(error: InvalidLengthError): EncodeSliceResult = EncodeSliceResult(null, error)
    }
}

/** Outcome of finalizing an incremental [Encoder] into a Base64 [String]. */
public class EncodeResult internal constructor(
    public val value: String?,
    error: Error?,
) : Base64Result(error) {
    init {
        require((value == null) != (error == null))
    }

    public fun getOrNull(): String? = value

    public fun unwrap(): String =
        value ?: throw IllegalStateException("called unwrap on Err(${checkNotNull(error)})")

    public fun unwrapErr(): Error =
        error ?: throw IllegalStateException("called unwrapErr on Ok($value)")

    override fun equals(other: Any?): Boolean =
        this === other || (other is EncodeResult && value == other.value && error == other.error)

    override fun hashCode(): Int = 31 * (value?.hashCode() ?: 0) + (error?.hashCode() ?: 0)

    override fun toString(): String = if (value != null) "Ok($value)" else "Err($error)"

    public companion object {
        public fun ok(value: String): EncodeResult = EncodeResult(value, null)

        public fun failure(error: Error): EncodeResult = EncodeResult(null, error)
    }
}

/** Outcome of incremental byte-count operations (`read`, `readToEnd`, `write`). */
public class ReadResult internal constructor(
    public val value: Int?,
    error: Error?,
) : Base64Result(error) {
    init {
        require((value == null) != (error == null))
    }

    public fun getOrNull(): Int? = value

    public fun unwrap(): Int =
        value ?: throw IllegalStateException("called unwrap on Err(${checkNotNull(error)})")

    public fun unwrapErr(): Error =
        error ?: throw IllegalStateException("called unwrapErr on Ok($value)")

    override fun equals(other: Any?): Boolean =
        this === other || (other is ReadResult && value == other.value && error == other.error)

    override fun hashCode(): Int = 31 * (value ?: 0) + (error?.hashCode() ?: 0)

    override fun toString(): String = if (value != null) "Ok($value)" else "Err($error)"

    public companion object {
        public fun ok(value: Int): ReadResult = ReadResult(value, null)

        public fun failure(error: Error): ReadResult = ReadResult(null, error)
    }
}

/** Outcome of unit-returning Base64 operations (`Encoder.encode`, `Decoder.readExact`, `Encoder.flush`). */
public class OperationResult internal constructor(
    error: Error?,
) : Base64Result(error) {
    public fun unwrap() {
        val currentError = error
        if (currentError != null) {
            throw IllegalStateException("called unwrap on Err($currentError)")
        }
    }

    public fun unwrapErr(): Error =
        error ?: throw IllegalStateException("called unwrapErr on Ok(())")

    override fun equals(other: Any?): Boolean =
        this === other || (other is OperationResult && error == other.error)

    override fun hashCode(): Int = error?.hashCode() ?: 0

    override fun toString(): String = if (error == null) "Ok(())" else "Err($error)"

    public companion object {
        public fun ok(): OperationResult = OperationResult(null)

        public fun failure(error: Error): OperationResult = OperationResult(error)
    }
}

/** Outcome of [Encoder.finishWithRemaining]. */
public class FinishResult internal constructor(
    public val value: EncodedOutput?,
    error: Error?,
) : Base64Result(error) {
    init {
        require((value == null) != (error == null))
    }

    public fun getOrNull(): EncodedOutput? = value

    public fun unwrap(): EncodedOutput =
        value ?: throw IllegalStateException("called unwrap on Err(${checkNotNull(error)})")

    public fun unwrapErr(): Error =
        error ?: throw IllegalStateException("called unwrapErr on Ok($value)")

    public companion object {
        public fun ok(value: EncodedOutput): FinishResult = FinishResult(value, null)

        public fun failure(error: Error): FinishResult = FinishResult(null, error)
    }
}

// generic by design: The selected alphabet remains part of the encoder's type.
public class EncoderResult<E : Encoding> internal constructor(
    public val value: Encoder<E>?,
    error: Error?,
) : Base64Result(error) {
    init {
        require((value == null) != (error == null))
    }

    public fun getOrNull(): Encoder<E>? = value

    public fun unwrap(): Encoder<E> =
        value ?: throw IllegalStateException("called unwrap on Err(${checkNotNull(error)})")

    public fun unwrapErr(): Error =
        error ?: throw IllegalStateException("called unwrapErr on Ok($value)")

    public companion object {
        public fun <E : Encoding> ok(value: Encoder<E>): EncoderResult<E> = EncoderResult(value, null)

        public fun <E : Encoding> failure(error: Error): EncoderResult<E> = EncoderResult(null, error)
    }
}

// generic by design: The selected alphabet remains part of the decoder's type.
public class DecoderResult<E : Encoding> internal constructor(
    public val value: Decoder<E>?,
    error: Error?,
) : Base64Result(error) {
    init {
        require((value == null) != (error == null))
    }

    public fun getOrNull(): Decoder<E>? = value

    public fun unwrap(): Decoder<E> =
        value ?: throw IllegalStateException("called unwrap on Err(${checkNotNull(error)})")

    public fun unwrapErr(): Error =
        error ?: throw IllegalStateException("called unwrapErr on Ok($value)")

    public companion object {
        public fun <E : Encoding> ok(value: Decoder<E>): DecoderResult<E> = DecoderResult(value, null)

        public fun <E : Encoding> failure(error: Error): DecoderResult<E> = DecoderResult(null, error)
    }
}
