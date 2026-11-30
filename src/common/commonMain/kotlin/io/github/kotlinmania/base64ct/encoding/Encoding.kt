// port-lint: source encoding.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.base64ct.encoding

import io.github.kotlinmania.base64ct.alphabet.Alphabet
import io.github.kotlinmania.base64ct.errors.Error
import io.github.kotlinmania.base64ct.errors.InvalidEncodingError
import io.github.kotlinmania.base64ct.errors.InvalidLengthError
import io.github.kotlinmania.rustlang.core.mem.AddressableArrayLocal
import io.github.kotlinmania.rustlang.core.mem.PrimitiveArrayLayouts
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.RustMutableReference
import io.github.kotlinmania.rustlang.core.mem.get
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.checkedMul
import io.github.kotlinmania.rustlang.core.num.checkedSub
import io.github.kotlinmania.rustlang.core.num.divCeil
import io.github.kotlinmania.rustlang.core.num.saturatingSub
import io.github.kotlinmania.rustlang.core.num.wrappingSub
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.constptr.add
import io.github.kotlinmania.rustlang.core.ptr.constptr.asRef
import io.github.kotlinmania.rustlang.core.ptr.constptr.len
import io.github.kotlinmania.rustlang.core.ptr.constptr.wrappingSub
import io.github.kotlinmania.rustlang.core.ptr.copyNonoverlapping
import io.github.kotlinmania.rustlang.core.ptr.mutptr.add
import io.github.kotlinmania.rustlang.core.ptr.mutptr.asRef
import io.github.kotlinmania.rustlang.core.ptr.mutptr.len
import io.github.kotlinmania.rustlang.core.ptr.mutptr.wrappingSub
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.asMutPtr
import io.github.kotlinmania.rustlang.core.slice.asPtr
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len
import kotlin.experimental.and
import kotlin.experimental.inv
import kotlin.experimental.or
import kotlin.experimental.xor

// Base64 encodings

/**
 * Padding character
 */
public val PAD: UByte = 61u.toUByte()

/**
 * Base64 encoding trait.
 *
 * This trait must be imported to make use of any Base64 alphabet defined
 * in this crate.
 *
 * The following encoding types impl this trait:
 *
 * - [Base64]: standard Base64 encoding with `=` padding.
 * - [Base64Bcrypt]: bcrypt Base64 encoding.
 * - [Base64Crypt]: `crypt(3)` Base64 encoding.
 * - [Base64Unpadded]: standard Base64 encoding *without* padding.
 * - [Base64Url]: URL-safe Base64 encoding with `=` padding.
 * - [Base64UrlUnpadded]: URL-safe Base64 encoding *without* padding.
 */
public interface Encoding<out Unpadded> : Alphabet<Unpadded> {
    /**
     * Decode a Base64 string into the provided destination buffer.
     */
    public fun decode(src: AsRef<List<UByte>>, dst: MutableList<UByte>): Result<List<UByte>, Error>

    /**
     * Decode a Base64 string in-place.
     *
     * NOTE: this method does not (yet) validate that padding is well-formed,
     * if the given Base64 encoding is padded.
     */
    public fun decodeInPlace(buf: MutableList<UByte>): Result<List<UByte>, InvalidEncodingError>

    /**
     * Decode a Base64 string into a byte vector.
     */
    public fun decodeVec(input: String): Result<List<UByte>, Error>

    /**
     * Encode the input byte slice as Base64.
     *
     * Writes the result into the provided destination slice, returning an
     * ASCII-encoded Base64 string value.
     */
    public fun encode(src: List<UByte>, dst: MutableList<UByte>): Result<String, InvalidLengthError>

    /**
     * Encode input byte slice into a [String] containing Base64.
     *
     * # Panics
     * If `input` length is greater than `Int.MAX / 4`.
     */
    public fun encodeString(input: List<UByte>): String

    /**
     * Get the length of Base64 produced by encoding the given bytes.
     *
     * WARNING: this function will return `0` for lengths greater than `Int.MAX / 4`!
     */
    public fun encodedLen(bytes: List<UByte>): Int
}

public fun <Unpadded, T : Alphabet<Unpadded>> encodingDecodeT(src: AsRef<List<UByte>>, dst: MutableList<UByte>): Result<List<UByte>, Error> {
    var (srcUnpadded, err) =
        if (this.PADDED) {
            val (unpaddedLen, e) = when (val tryResult = decodePadding(src.asRef())) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
            Pair(src.asRef()[0 until unpaddedLen], e)
        } else {
            Pair(src.asRef(), 0)
        }
    val dlen = decodedLen(srcUnpadded.len())
    if (dlen > dst.size) {
        return Result.Err<List<UByte>, Error>(Error.InvalidLength)
    }
    val dst1 = dst.subList(0, dlen)
    val srcChunks = srcUnpadded.chunksExact(4)
    val dstChunks = dst1.chunksExactMut(3)
    for ((s, d) in ((srcChunks).zip(dstChunks))) {
        err = err or decode3bytes(s, d)
    }
    val srcRem = srcChunks.remainder()
    val dstRem = dstChunks.intoRemainder()
    err = err or ((if (!(srcRem.isEmpty() || srcRem.len() >= 2)) 1 else 0).toShort())
    val tmpOut = UByteArray(3) { 0u.toUByte() }
    val tmpIn = UByteArray(4) { 65u.toUByte() }
    run { val dstTmp0 = tmpIn; val srcTmp0 = srcRem; for (idxTmp0 in srcTmp0.indices) dstTmp0[idxTmp0] = srcTmp0[idxTmp0] }
    err = err or decode3bytes(tmpIn, tmpOut)
    dstRem.copyFromSlice(((tmpOut).sliceArray(0 until dstRem.len())))
    return if (err == 0.toShort()) {
        when (val tryResult = validateLastBlock<T>(src.asRef(), dst1)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
        Result.Ok<List<UByte>, Error>(dst1)
    } else {
        Result.Err<List<UByte>, Error>(Error.InvalidEncoding)
    }
}

// Note(tarcieri): explicitly checked/wrapped arithmetic
public fun <Unpadded, T : Alphabet<Unpadded>> encodingDecodeInPlaceT(buf: MutableList<UByte>): Result<List<UByte>, InvalidEncodingError> {
    var buf1 = buf
    // Note: eliminate unchecked code when LLVM12 is stable
    // See: https://github.com/rust-lang/rust/issues/80963
    var err =
        if (this.PADDED) {
            val (unpaddedLen, e) = when (val tryResult = decodePadding(buf1)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, InvalidEncodingError>(tryResult.errValue()) }
            buf1 = buf1.subList(0, unpaddedLen)
            e
        } else {
            0
        }
    val dlen = decodedLen(buf1.size)
    val fullChunks = buf1.size / 4
    for (chunk in 0 until fullChunks) {
        // SAFETY: `p3` and `p4` point inside `buf`, while they may overlap,
        // read and write are clearly separated from each other and done via
        // raw pointers.
        run {
            check(3 * chunk + 3 <= buf1.size)
            check(4 * chunk + 4 <= buf1.size)
            val p3 = (buf1.asMutPtr().add((3 * chunk).toInt(), PrimitiveLayouts.U8)).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }
            val p4 = (buf1.asPtr().add((4 * chunk).toInt(), PrimitiveLayouts.U8)).let { ptrSrc -> ConstPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }
            val tmpOut = UByteArray(3) { 0u.toUByte() }
            err = err or decode3bytes((PrimitiveArrayLayouts.uByteArray((4).toInt())).readNative((p4).rawAddress), tmpOut)
            (PrimitiveArrayLayouts.uByteArray((3).toInt())).writeNative((p3).rawAddress, tmpOut)
        }
    }
    val srcRemPos = 4 * fullChunks
    val srcRemLen = buf1.size - srcRemPos
    val dstRemPos = 3 * fullChunks
    val dstRemLen = dlen - dstRemPos
    err = err or ((if (!(srcRemLen == 0 || srcRemLen >= 2)) 1 else 0).toShort())
    val tmpIn = UByteArray(4) { 65u.toUByte() }
    run { val dstTmp1 = tmpIn; val srcTmp1 = ((buf1).subList(srcRemPos, (buf1).size)); for (idxTmp1 in srcTmp1.indices) dstTmp1[idxTmp1] = srcTmp1[idxTmp1] }
    val localStorageL146C8 = AddressableArrayLocal.fromUByteArray(UByteArray(3) { 0u.toUByte() })
    var tmpOut1 by localStorageL146C8
    err = err or decode3bytes(tmpIn, RustMutableReference(localStorageL146C8.asMutPtr(), localStorageL146C8.layout))
    return if (err == 0.toShort()) {
        // SAFETY: `dstRemLen` is always smaller than 4, so we don't
        // read outside of `tmpOut`, write and the final slicing never go
        // outside of `buf`.
        run {
            check(dstRemPos + dstRemLen <= buf1.size)
            check(dstRemLen <= tmpOut1.size)
            check(dlen <= buf1.size)
            copyNonoverlapping(localStorageL146C8.elementConstPtr(0), buf1.asMutPtr().add(dstRemPos, PrimitiveLayouts.U8), dstRemLen, typeLayoutT = PrimitiveLayouts.U8)
            Result.Ok<List<UByte>, InvalidEncodingError>(buf1.getUnchecked(0 until dlen))
        }
    } else {
        Result.Err<List<UByte>, InvalidEncodingError>(InvalidEncodingError)
    }
}

public fun <Unpadded, T : Alphabet<Unpadded>> encodingDecodeVecT(input: String): Result<List<UByte>, Error> {
    val output = MutableList(decodedLen(input.length)) { 0u.toUByte() }
    val len = when (val tryResult = decode(input, output)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }.len()
    return if (len <= output.size) {
        output.truncate(len)
        Result.Ok<List<UByte>, Error>(output)
    } else {
        Result.Err<List<UByte>, Error>(Error.InvalidLength)
    }
}

public fun <Unpadded, T : Alphabet<Unpadded>> encodingEncodeT(src: List<UByte>, dst: MutableList<UByte>): Result<String, InvalidLengthError> {
    val elen =
        when (val matchVal = encodedLenInner(src.size, this.PADDED)) {
            null -> { return Result.Err<String, InvalidLengthError>(InvalidLengthError) }
            else -> {
                val v = matchVal
                v
            }
        }
    if (elen > dst.size) {
        return Result.Err<String, InvalidLengthError>(InvalidLengthError)
    }
    val dst1 = dst.subList(0, elen)
    val srcChunks = src.chunksExact(3)
    val dstChunks = dst1.chunksExactMut(4)
    for ((s, d) in ((srcChunks).zip(dstChunks))) {
        encode3bytes(s, d)
    }
    val srcRem = srcChunks.remainder()
    if (this.PADDED) {
        when (val matchVal1 = dstChunks.next()) {
            null -> {}
            else -> {
                val dstRem = matchVal1
                val tmp = UByteArray(3) { 0u.toUByte() }
                run { val dstTmp2 = tmp; val srcTmp2 = srcRem; for (idxTmp2 in srcTmp2.indices) dstTmp2[idxTmp2] = srcTmp2[idxTmp2] }
                encode3bytes(tmp, dstRem)
                val flag = srcRem.len() == 1
                val mask = (flag.toUByte()).wrappingSub(1u.toUByte())
                dstRem[2] = (dstRem[2] and mask) or (PAD and mask.inv())
                dstRem[3] = PAD
            }
        }
    } else {
        val dstRem1 = dstChunks.intoRemainder()
        val tmpIn = UByteArray(3) { 0u.toUByte() }
        val tmpOut = UByteArray(4) { 0u.toUByte() }
        run { val dstTmp3 = tmpIn; val srcTmp3 = srcRem; for (idxTmp3 in srcTmp3.indices) dstTmp3[idxTmp3] = srcTmp3[idxTmp3] }
        encode3bytes(tmpIn, tmpOut)
        dstRem1.copyFromSlice(((tmpOut).sliceArray(0 until dstRem1.len())))
    }
    check(String.fromUtf8(dst1).isOk())
    // SAFETY: values written by `encode3bytes` are valid one-byte UTF-8 chars
    return Result.Ok<String, InvalidLengthError>(String.fromUtf8Unchecked(dst1))
}

public fun <Unpadded, T : Alphabet<Unpadded>> encodingEncodeStringT(input: List<UByte>): String {
    val elen = (encodedLenInner(input.size, this.PADDED) ?: error("input is too big"))
    val dst = MutableList(elen) { 0u.toUByte() }
    val res = encode(input, dst).expect("encoding error")
    check(elen == res.len())
    check(String.fromUtf8(dst).isOk())
    // SAFETY: `dst` is fully written and contains only valid one-byte UTF-8 chars
    return String.fromUtf8Unchecked(dst)
}

public fun <Unpadded, T : Alphabet<Unpadded>> encodingEncodedLenT(bytes: List<UByte>): Int = (encodedLenInner(bytes.size, this.PADDED) ?: 0)

/**
 * Validate padding is of the expected length compute unpadded length.
 *
 * Note that this method does not explicitly check that the padded data
 * is valid in and of itself: that is performed by `validateLastBlock` as a
 * final step.
 *
 * Returns length-related errors eagerly as a [Result], and data-dependent
 * errors (i.e. malformed padding bytes) as `Short` to be combined with other
 * encoding-related errors prior to branching.
 */
public fun decodePadding(input: List<UByte>): Result<Pair<Int, Short>, InvalidEncodingError> {
    if (input.size % 4 != 0) {
        return Result.Err<Pair<Int, Short>, InvalidEncodingError>(InvalidEncodingError)
    }
    val unpaddedLen =
        when {
            input.size >= 2 -> {
                val b0 = input[input.size - 2]
                val b1 = input[input.size - 1]
                when (val tryResult = (isPadCt(b0).checkedAdd(isPadCt(b1))?.let({ len -> len.tryInto().ok() })?.let({ len -> input.size.checkedSub(len.toInt()) })?.let { Result.Ok<Int, InvalidEncodingError>(it) } ?: Result.Err<Int, InvalidEncodingError>(InvalidEncodingError))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Pair<Int, Short>, InvalidEncodingError>(tryResult.errValue()) }
            }
            else -> input.size
        }
    val paddingLen = when (val tryResult = (input.size.checkedSub(unpaddedLen.toInt())?.let { Result.Ok<Int, InvalidEncodingError>(it) } ?: Result.Err<Int, InvalidEncodingError>(InvalidEncodingError))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Pair<Int, Short>, InvalidEncodingError>(tryResult.errValue()) }
    val err =
        when {
            input.size >= 1 && paddingLen == 1 -> {
                val b01 = input[input.size - 1]
                (isPadCt(b01).toInt() xor (1.toShort()).toInt()).toShort()
            }
            input.size >= 2 && paddingLen == 2 -> {
                val b02 = input[input.size - 2]
                val b11 = input[input.size - 1]
                (((isPadCt(b02).toInt() and isPadCt(b11).toInt()).toShort()).toInt() xor (1.toShort()).toInt()).toShort()
            }
            else -> {
                if (paddingLen == 0) {
                    0
                } else {
                    return Result.Err<Pair<Int, Short>, InvalidEncodingError>(InvalidEncodingError)
                }
            }
        }
    return Result.Ok<Pair<Int, Short>, InvalidEncodingError>(Pair(unpaddedLen, err))
}

/**
 * Validate that the last block of the decoded data round-trips back to the
 * encoded data.
 */
public fun <Unpadded, T : Alphabet<Unpadded>> validateLastBlock(encoded: List<UByte>, decoded: List<UByte>, encodeTFn: (*, UByteArray) -> Any?): Result<Unit, Error> {
    // Note(tarcieri): explicitly checked/wrapped arithmetic
    fun lastBlockStart(bytes: List<UByte>, blockSize: Int): Int = (bytes.size.saturatingSub(1) / blockSize) * blockSize
    if (encoded.isEmpty() && decoded.isEmpty()) {
        return Result.Ok<Unit, Error>(Unit)
    }
    val encBlock = when (val tryResult = (encoded.get(lastBlockStart(encoded, 4) until Int.MAX_VALUE)?.let { Result.Ok<Unit, Error>(it) } ?: Result.Err<Unit, Error>(Error.InvalidEncoding))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
    val decBlock = when (val tryResult = (decoded.get(lastBlockStart(decoded, 3) until Int.MAX_VALUE)?.let { Result.Ok<Unit, Error>(it) } ?: Result.Err<Unit, Error>(Error.InvalidEncoding))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
    // Round-trip encode the decoded block
    val buf = UByteArray(4) { 0u.toUByte() }
    val block = when (val tryResult = encodeTFn(decBlock, buf)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
    // Non-short-circuiting comparison of padding
    // Note(tarcieri): better constant-time mechanisms (e.g. `subtle`)?
    return if ((block.encodeToByteArray().map { it.toUByte() }.zip(encBlock.iter())).fold(0, { acc, (a, b) -> acc or (a xor b) }) == 0) {
        Result.Ok<Unit, Error>(Unit)
    } else {
        Result.Err<Unit, Error>(Error.InvalidEncoding)
    }
}

// Note(tarcieri): explicitly checked/wrapped arithmetic

/**
 * Get the length of the output from decoding the provided *unpadded*
 * Base64-encoded input.
 *
 * Note that this function does not fully validate the Base64 is well-formed
 * and may return incorrect results for malformed Base64.
 */
public fun decodedLen(inputLen: Int): Int {
    // overflow-proof computation of `(3 * n) / 4`
    val k = inputLen / 4
    val l = inputLen - 4 * k
    return 3 * k + (3 * l) / 4
}

// Note(tarcieri): explicitly checked/wrapped arithmetic

/**
 * Branchless match that a given byte is the `PAD` character
 */
public fun isPadCt(input: UByte): Short = (((((((PAD.toShort() - 1) - input.toShort()).toInt() and (input.toShort() - (PAD.toShort() + 1)).toInt()).toShort()).toInt() shr 8).toShort()).toInt() and (1.toShort()).toInt()).toShort()

/**
 * Compute the encoded length for an `n`-byte input and whether the output is `padded`.
 */
public fun encodedLenInner(n: Int, padded: Boolean): Int? =
    run {
        val matchVal = n.divCeil(3).checkedMul(4)
        when {
            matchVal != null && padded -> {
                val len = matchVal
                len
            }
            matchVal != null -> {
                val len1 = matchVal
                val rem = n % 3
                len1.checkedSub(if (rem == 0) {
                    0
                } else {
                    (3.checkedSub(rem) ?: error("should be in range"))
                })
            }
            else -> null
        }
    }
