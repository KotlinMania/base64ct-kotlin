// port-lint: source encoding.rs
package io.github.kotlinmania.base64ct.encoding

import io.github.kotlinmania.base64ct.ByteSlice
import io.github.kotlinmania.base64ct.DecodeInPlaceResult
import io.github.kotlinmania.base64ct.DecodeResult
import io.github.kotlinmania.base64ct.DecodeVectorResult
import io.github.kotlinmania.base64ct.EncodeSliceResult
import io.github.kotlinmania.base64ct.alphabet.Alphabet
import io.github.kotlinmania.base64ct.asSlice
import io.github.kotlinmania.base64ct.errors.Error
import io.github.kotlinmania.base64ct.errors.InvalidEncodingError
import io.github.kotlinmania.base64ct.errors.InvalidLengthError
import io.github.kotlinmania.base64ct.usizeCheckedAdd
import io.github.kotlinmania.base64ct.usizeCheckedMul
import io.github.kotlinmania.base64ct.usizeCheckedSub
import io.github.kotlinmania.base64ct.usizeDivCeil
import io.github.kotlinmania.base64ct.usizeSaturatingSub
import io.github.kotlinmania.rustlang.core.num.wrappingSub

// Base64 encodings

/**
 * Padding character `=`.
 */
private const val PAD: Int = '='.code

/**
 * Base64 encoding trait.
 *
 * This interface provides encoding and decoding operations for every Base64 alphabet
 * defined in this crate:
 *
 * - `Base64`: standard Base64 encoding with `=` padding.
 * - `Base64Bcrypt`: bcrypt Base64 encoding.
 * - `Base64Crypt`: `crypt(3)` Base64 encoding.
 * - `Base64Pbkdf2`: PBKDF2 Base64 encoding.
 * - `Base64ShaCrypt`: `crypt(3)` SHA-family Base64 encoding.
 * - `Base64Unpadded`: standard Base64 encoding *without* padding.
 * - `Base64Url`: URL-safe Base64 encoding with `=` padding.
 * - `Base64UrlUnpadded`: URL-safe Base64 encoding *without* padding.
 */
public interface Encoding : Alphabet {
    /**
     * Decode a Base64 byte slice into the provided destination buffer.
     */
    public fun decode(src: ByteArray, dst: ByteArray): DecodeResult =
        decodeSlice(src.asSlice(), dst.asSlice())

    /**
     * Decode a Base64 string into the provided destination buffer.
     */
    public fun decode(src: String, dst: ByteArray): DecodeResult =
        decode(src.encodeToByteArray(), dst)

    /**
     * Decode a Base64 string in-place.
     *
     * NOTE: this method does not validate that trailing padding bits are canonical
     * if the given Base64 encoding is padded.
     */
    public fun decodeInPlace(buf: ByteArray): DecodeInPlaceResult {
        var input = buf.asSlice()
        var err: Int
        if (PADDED) {
            val padding = decodePadding(input) ?: return DecodeInPlaceResult.failure(InvalidEncodingError)
            input = input.slice(0, padding.unpaddedLen)
            err = padding.error
        } else {
            err = 0
        }

        val dlen = decodedLen(input.size)
        val fullChunks = input.size / 4

        for (chunk in 0 until fullChunks) {
            val tmpOut = ByteArray(3).asSlice()
            err = err or decode3bytes(input.slice(4 * chunk, 4 * chunk + 4), tmpOut)
            tmpOut.copyTo(input.slice(3 * chunk, 3 * chunk + 3))
        }

        val srcRemPos = 4 * fullChunks
        val srcRemLen = input.size - srcRemPos
        val dstRemPos = 3 * fullChunks
        val dstRemLen = dlen - dstRemPos

        err = err or if (srcRemLen == 0 || srcRemLen >= 2) 0 else 1
        val tmpIn = ByteArray(4) { 'A'.code.toByte() }.asSlice()
        input.slice(srcRemPos).copyTo(tmpIn)
        val tmpOut = ByteArray(3).asSlice()
        err = err or decode3bytes(tmpIn, tmpOut)

        return if (err == 0) {
            tmpOut.slice(0, dstRemLen).copyTo(input.slice(dstRemPos))
            DecodeInPlaceResult.ok(input.slice(0, dlen))
        } else {
            DecodeInPlaceResult.failure(InvalidEncodingError)
        }
    }

    /**
     * Decode a Base64 string into a newly allocated [ByteArray].
     */
    public fun decodeVec(input: String): DecodeVectorResult {
        val inputBytes = input.encodeToByteArray()
        val output = ByteArray(decodedLen(inputBytes.size))
        val decoded = decode(inputBytes, output)
        val slice = decoded.value ?: return DecodeVectorResult.failure(checkNotNull(decoded.error))
        return if (slice.size <= output.size) {
            DecodeVectorResult.ok(output.copyOf(slice.size))
        } else {
            DecodeVectorResult.failure(Error.InvalidLength)
        }
    }

    /**
     * Encode the input byte slice as Base64.
     *
     * Writes the result into the provided destination buffer, returning an
     * ASCII-encoded Base64 [String].
     */
    public fun encode(src: ByteArray, dst: ByteArray): EncodeSliceResult {
        val encoded =
            encodeSlice(src.asSlice(), dst.asSlice())
                ?: return EncodeSliceResult.failure(InvalidLengthError)
        return EncodeSliceResult.ok(encoded.text())
    }

    /**
     * Encode input byte slice into a [String] containing Base64.
     *
     * Throws [IllegalStateException] if `input` length exceeds `Int.MAX_VALUE / 4`.
     */
    public fun encodeString(input: ByteArray): String {
        val elen = encodedLenInner(input.size, PADDED) ?: error("input is too big")
        val dst = ByteArray(elen)
        val res = encode(input, dst).unwrap()
        check(elen == res.length) { "encoded length mismatch" }
        return res
    }

    /**
     * Get the length of Base64 produced by encoding the given bytes.
     *
     * WARNING: this function will return `0` for lengths greater than `Int.MAX_VALUE / 4`!
     */
    public fun encodedLen(bytes: ByteArray): Int = encodedLenInner(bytes.size, PADDED) ?: 0
}

internal class DecodedPadding(
    val unpaddedLen: Int,
    val error: Int,
)

internal fun Encoding.decodeSlice(src: ByteSlice, dst: ByteSlice): DecodeResult {
    val srcUnpadded: ByteSlice
    var err: Int
    if (PADDED) {
        val padding = decodePadding(src) ?: return DecodeResult.failure(Error.InvalidEncoding)
        srcUnpadded = src.slice(0, padding.unpaddedLen)
        err = padding.error
    } else {
        srcUnpadded = src
        err = 0
    }

    val dlen = decodedLen(srcUnpadded.size)
    if (dlen > dst.size) {
        return DecodeResult.failure(Error.InvalidLength)
    }

    val dstBounded = dst.slice(0, dlen)
    val fullChunks = srcUnpadded.size / 4

    for (chunk in 0 until fullChunks) {
        err = err or
            decode3bytes(
                srcUnpadded.slice(chunk * 4, chunk * 4 + 4),
                dstBounded.slice(chunk * 3, chunk * 3 + 3),
            )
    }

    val srcRem = srcUnpadded.slice(fullChunks * 4)
    val dstRem = dstBounded.slice(fullChunks * 3)

    err = err or if (srcRem.isEmpty() || srcRem.size >= 2) 0 else 1
    val tmpOut = ByteArray(3).asSlice()
    val tmpIn = ByteArray(4) { 'A'.code.toByte() }.asSlice()
    srcRem.copyTo(tmpIn)
    err = err or decode3bytes(tmpIn, tmpOut)
    tmpOut.slice(0, dstRem.size).copyTo(dstRem)

    return if (err == 0) {
        val validationError = validateLastBlock(src, dstBounded)
        if (validationError != null) {
            DecodeResult.failure(validationError)
        } else {
            DecodeResult.ok(dstBounded)
        }
    } else {
        DecodeResult.failure(Error.InvalidEncoding)
    }
}

internal fun Encoding.encodeSlice(src: ByteSlice, dst: ByteSlice): ByteSlice? {
    val elen = encodedLenInner(src.size, PADDED) ?: return null
    if (elen > dst.size) {
        return null
    }

    val dstBounded = dst.slice(0, elen)
    val fullChunks = src.size / 3

    for (chunk in 0 until fullChunks) {
        encode3bytes(
            src.slice(chunk * 3, chunk * 3 + 3),
            dstBounded.slice(chunk * 4, chunk * 4 + 4),
        )
    }

    val srcRem = src.slice(fullChunks * 3)
    val dstRem = dstBounded.slice(fullChunks * 4)

    if (PADDED) {
        if (dstRem.isNotEmpty()) {
            val tmp = ByteArray(3).asSlice()
            srcRem.copyTo(tmp)
            encode3bytes(tmp, dstRem)

            val flag: Byte = if (srcRem.size == 1) 1 else 0
            val mask = flag.wrappingSub(1.toByte()).toInt() and 0xFF
            dstRem[2] = ((dstRem[2].toInt() and mask) or (PAD and mask.inv())).toByte()
            dstRem[3] = PAD.toByte()
        }
    } else {
        val tmpIn = ByteArray(3).asSlice()
        val tmpOut = ByteArray(4).asSlice()
        srcRem.copyTo(tmpIn)
        encode3bytes(tmpIn, tmpOut)
        tmpOut.slice(0, dstRem.size).copyTo(dstRem)
    }

    return dstBounded
}

/**
 * Validate padding is of the expected length and compute unpadded length.
 *
 * Returns `null` on length-related errors ([InvalidEncodingError]), and data-dependent
 * malformed padding bits as [DecodedPadding.error] to be combined prior to branching.
 */
internal fun decodePadding(input: ByteSlice): DecodedPadding? {
    if (input.size % 4 != 0) {
        return null
    }

    val unpaddedLen =
        if (input.size >= 2) {
            val b0 = input[input.size - 2]
            val b1 = input[input.size - 1]
            val padCount = usizeCheckedAdd(isPadCt(b0), isPadCt(b1)) ?: return null
            usizeCheckedSub(input.size, padCount) ?: return null
        } else {
            input.size
        }

    val paddingLen = usizeCheckedSub(input.size, unpaddedLen) ?: return null

    val err =
        when {
            input.size >= 1 && paddingLen == 1 -> isPadCt(input[input.size - 1]) xor 1
            input.size >= 2 && paddingLen == 2 ->
                (isPadCt(input[input.size - 2]) and isPadCt(input[input.size - 1])) xor 1

            paddingLen == 0 -> 0
            else -> return null
        }

    return DecodedPadding(unpaddedLen, err)
}

/**
 * Validate that the last block of the decoded data round-trips back to the encoded data.
 */
internal fun Encoding.validateLastBlock(encoded: ByteSlice, decoded: ByteSlice): Error? {
    if (encoded.isEmpty() && decoded.isEmpty()) {
        return null
    }

    fun lastBlockStart(bytes: ByteSlice, blockSize: Int): Int =
        (usizeSaturatingSub(bytes.size, 1) / blockSize) * blockSize

    val encBlock = encoded.sliceOrNull(lastBlockStart(encoded, 4)) ?: return Error.InvalidEncoding
    val decBlock = decoded.sliceOrNull(lastBlockStart(decoded, 3)) ?: return Error.InvalidEncoding

    val block = encodeSlice(decBlock, ByteArray(4).asSlice()) ?: return Error.InvalidLength

    var diff = 0
    val compareLen = minOf(block.size, encBlock.size)
    for (i in 0 until compareLen) {
        diff = diff or ((block[i].toInt() and 0xFF) xor (encBlock[i].toInt() and 0xFF))
    }

    return if (diff == 0 && block.size == encBlock.size) {
        null
    } else {
        Error.InvalidEncoding
    }
}

/**
 * Get the length of the output from decoding the provided *unpadded* Base64-encoded input.
 */
internal fun decodedLen(inputLen: Int): Int {
    val k = inputLen / 4
    val l = inputLen - 4 * k
    return 3 * k + (3 * l) / 4
}

/**
 * Branchless match that a given byte is the [PAD] character.
 */
internal fun isPadCt(input: Byte): Int {
    val value = input.toInt() and 0xFF
    return ((((PAD - 1) - value) and (value - (PAD + 1))) shr 8) and 1
}

/**
 * Compute the encoded length for an `n`-byte input and whether the output is `padded`.
 */
internal fun encodedLenInner(n: Int, padded: Boolean): Int? {
    if (n < 0) return null
    val len = usizeCheckedMul(usizeDivCeil(n, 3), 4) ?: return null
    return if (padded) {
        len
    } else {
        val rem = n % 3
        val unpaddedTrim =
            if (rem == 0) {
                0
            } else {
                usizeCheckedSub(3, rem) ?: error("should be in range")
            }
        usizeCheckedSub(len, unpaddedTrim)
    }
}
