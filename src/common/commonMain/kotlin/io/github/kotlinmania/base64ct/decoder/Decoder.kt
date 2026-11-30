// port-lint: source decoder.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.base64ct.decoder

import io.github.kotlinmania.base64ct.MIN_LINE_WIDTH
import io.github.kotlinmania.base64ct.encoding.Encoding
import io.github.kotlinmania.base64ct.errors.Error
import io.github.kotlinmania.base64ct.errors.Error.InvalidLength
import io.github.kotlinmania.base64ct.errors.InvalidEncoding
import io.github.kotlinmania.base64ct.lineending.CHAR_CR
import io.github.kotlinmania.base64ct.lineending.CHAR_LF
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.checkedMul
import io.github.kotlinmania.rustlang.core.num.checkedSub
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.slice.splitAt
import io.github.kotlinmania.rustlang.core.str.len
import io.github.kotlinmania.rustlang.core.str.splitAt

// Buffered Base64 decoder.

/**
 * Stateful Base64 decoder with support for buffered, incremental decoding.
 *
 * The `E` type parameter can be any type which impls [Encoding] such as
 * [Base64] or [Base64Unpadded].
 */
public open class Decoder<E : Encoding<Unpadded>, Unpadded>(
    /**
     * Current line being processed.
     */
    public var line: Line,
    /**
     * Base64 input data reader.
     */
    public var lineReader: LineReader,
    /**
     * Length of the remaining data after Base64 decoding.
     */
    public var remainingLen: Int,
    /**
     * Block buffer used for non-block-aligned data.
     */
    public var blockBuffer: BlockBuffer,
    /**
     * Phantom parameter for the Base64 encoding in use.
     */
    public var encoding: Unit,
) : Read<Decoder<E, Unpadded>> {
    public open fun clone(): Decoder<E, Unpadded> = Decoder(line, lineReader, remainingLen, blockBuffer, encoding)

    /**
     * Fill the provided buffer with data decoded from Base64.
     *
     * Enough Base64 input data must remain to fill the entire buffer.
     *
     * # Returns
     * - `Ok(bytes)` if the expected amount of data was read
     * - `Err(Error.InvalidLength)` if the exact amount of data couldn't be read
     */
    public open fun decode(out: MutableList<UByte>): Result<List<UByte>, Error> {
        if (this.isFinished() && !out.isEmpty()) {
            return Result.Err<List<UByte>, Error>(InvalidLength)
        }
        var outPos = 0
        while (outPos < out.size) {
            // If there's data in the block buffer, use it
            if (!this.blockBuffer.isEmpty()) {
                val outRem = when (val tryResult = (out.size.checkedSub(outPos)?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
                val bytes = when (val tryResult = this.blockBuffer.take(outRem)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
                run { val dstTmp0 = ((out).subList(outPos, (out).size)); val srcTmp0 = bytes; for (idxTmp0 in srcTmp0.indices) dstTmp0[idxTmp0] = srcTmp0[idxTmp0] }
                outPos = when (val tryResult = (outPos.checkedAdd(bytes.size)?.let { Result.Ok(it) } ?: Result.Err(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
            }
            // Advance the line reader if necessary
            if (this.line.isEmpty() && !this.lineReader.isEmpty()) {
                when (val tryResult = this.advanceLine()) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
            }
            // Attempt to decode a stride of block-aligned data
            val inBlocks = this.line.len() / 4
            val outRem1 = when (val tryResult = (out.size.checkedSub(outPos)?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
            val outBlocks = outRem1 / 3
            val blocks = minOf(inBlocks, outBlocks)
            val inAligned = this.line.take(when (val tryResult = (blocks.checkedMul(4)?.let { Result.Ok<List<UByte>, Error>(it) } ?: Result.Err<List<UByte>, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) })
            if (!inAligned.isEmpty()) {
                val outBuf = ((out).subList(outPos, (out).size)).subList(0, when (val tryResult = (blocks.checkedMul(3)?.let { Result.Ok<List<UByte>, Error>(it) } ?: Result.Err<List<UByte>, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) })
                val decodedLen = when (val tryResult = this.performDecode(inAligned, outBuf)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }.len()
                outPos = when (val tryResult = (outPos.checkedAdd(decodedLen)?.let { Result.Ok(it) } ?: Result.Err(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
            }
            if (outPos < out.size) {
                if (this.isFinished()) {
                    // If we're out of input then we've been requested to decode
                    // more data than is actually available.
                    return Result.Err<List<UByte>, Error>(InvalidLength)
                } else {
                    // If we still have data available but haven't completely
                    // filled the output slice, we're in a situation where
                    // either the input or output isn't block-aligned, so fill
                    // the internal block buffer.
                    when (val tryResult = this.fillBlockBuffer()) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
                }
            }
        }
        this.remainingLen = when (val tryResult = (this.remainingLen.checkedSub(out.size)?.let { Result.Ok(it) } ?: Result.Err(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
        return Result.Ok<List<UByte>, Error>(out)
    }

    /**
     * Decode all remaining Base64 data, placing the result into `buf`.
     *
     * If successful, this function will return the total number of bytes
     * decoded into `buf`.
     */
    public open fun decodeToEnd(buf: MutableList<UByte>): Result<List<UByte>, Error> {
        val startLen = buf.size
        val remainingLen = this.remainingLen()
        val totalLen = when (val tryResult = (startLen.checkedAdd(remainingLen.toInt())?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
        if (totalLen > buf.capacity()) {
            buf.reserve(when (val tryResult = (totalLen.checkedSub(buf.capacity().toInt())?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) })
        }
        // Append `decodedLen` zeroes to the vector
        buf.extend(Iter.repeatN(0, remainingLen))
        when (val tryResult = this.decode(buf.subList(startLen, buf.size))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
        return Result.Ok<List<UByte>, Error>(((buf).subList(startLen, (buf).size)))
    }

    /**
     * Get the length of the remaining data after Base64 decoding.
     *
     * Decreases every time data is decoded.
     */
    public open fun remainingLen(): Int = this.remainingLen

    /**
     * Has all of the input data been decoded?
     */
    public open fun isFinished(): Boolean = this.line.isEmpty() && this.lineReader.isEmpty() && this.blockBuffer.isEmpty()

    /**
     * Fill the block buffer with data.
     */
    public open fun fillBlockBuffer(): Result<Unit, Error> {
        val buf = UByteArray((BlockBuffer.SIZE).toInt()) { 0u.toUByte() }
        val decoded =
            when (val tryResult = if (this.line.len() < 4 && !this.lineReader.isEmpty()) {
                // Handle input block which is split across lines
                val tmp = UByteArray(4) { 0u.toUByte() }
                // Copy remaining data in the line into tmp
                val lineEnd = this.line.take(4)
                run { val dstTmp1 = tmp; val srcTmp1 = lineEnd; for (idxTmp1 in srcTmp1.indices) dstTmp1[idxTmp1] = srcTmp1[idxTmp1] }
                // Advance the line and attempt to fill tmp
                when (val tryResult = this.advanceLine()) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
                val len = when (val tryResult = (4.checkedSub(lineEnd.size)?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
                val lineBegin = this.line.take(len)
                run { val dstTmp2 = ((tmp).sliceArray(lineEnd.size until tmp.size)); val srcTmp2 = lineBegin; for (idxTmp2 in srcTmp2.indices) dstTmp2[idxTmp2] = srcTmp2[idxTmp2] }
                val tmpLen = when (val tryResult = (lineBegin.size.checkedAdd(lineEnd.size)?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
                this.performDecode(((tmp).sliceArray(0 until tmpLen)), buf)
            } else {
                val block = this.line.take(4)
                this.performDecode(block, buf)
            }) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
        return this.blockBuffer.fill(decoded)
    }

    /**
     * Advance the internal buffer to the next line.
     */
    public open fun advanceLine(): Result<Unit, Error> {
        check(this.line.isEmpty()) { "expected line buffer to be empty" }
        return when (val matchVal = when (val tryResult = this.lineReader.next().transpose()) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }) {
            null -> {
                Result.Err<Unit, Error>(InvalidLength)
            }
            else -> {
                val line = matchVal
                this.line = line
                Result.Ok<Unit, Error>(Unit)
            }
        }
    }

    /**
     * Perform Base64 decoding operation.
     */
    public open fun performDecode(src: List<UByte>, dst: MutableList<UByte>, decodeEFn: (AsRef<List<UByte>>, MutableList<UByte>) -> Result<List<UByte>, Error>): Result<List<UByte>, Error> =
        if (this.isFinished()) {
            decodeEFn(src, dst)
        } else {
            E.Unpadded.decode(src, dst)
        }

    public override fun read(buf: MutableList<UByte>): Result<Int, io.github.kotlinmania.rustlang.core.error.Error> {
        if (this.isFinished()) {
            return Result.Ok<Int, io.github.kotlinmania.rustlang.core.error.Error>(0)
        }
        val slice =
            when (val matchVal = buf.getMut(0 until this.remainingLen())) {
                null -> buf
                else -> {
                    val bytes = matchVal
                    bytes
                }
            }
        when (val tryResult = this.decode(slice)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, io.github.kotlinmania.rustlang.core.error.Error>(tryResult.errValue()) }
        return Result.Ok<Int, io.github.kotlinmania.rustlang.core.error.Error>(slice.len())
    }

    public override fun readToEnd(buf: MutableList<UByte>): Result<Int, io.github.kotlinmania.rustlang.core.error.Error> {
        if (this.isFinished()) {
            return Result.Ok<Int, io.github.kotlinmania.rustlang.core.error.Error>(0)
        }
        return Result.Ok<Int, io.github.kotlinmania.rustlang.core.error.Error>(when (val tryResult = this.decodeToEnd(buf)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, io.github.kotlinmania.rustlang.core.error.Error>(tryResult.errValue()) }.len())
    }

    public override fun readExact(buf: MutableList<UByte>): Result<Unit, io.github.kotlinmania.rustlang.core.error.Error> {
        when (val tryResult = this.decode(buf)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.error.Error>(tryResult.errValue()) }
        return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.error.Error>(Unit)
    }

    public companion object {
        /**
         * Create a new decoder for a byte slice containing contiguous
         * (non-newline-delimited) Base64-encoded data.
         *
         * # Returns
         * - `Ok(decoder)` on success.
         * - `Err(Error.InvalidLength)` if the input buffer is empty.
         */
        public fun <Unpadded, E : Encoding<Unpadded>> new(input: List<UByte>): Result<Decoder<E, Unpadded>, Error> {
            val lineReader = when (val tryResult = LineReader.newUnwrapped(input)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Decoder<E, Unpadded>, Error>(tryResult.errValue()) }
            val remainingLen = when (val tryResult = lineReader.decodedLen<E>()) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Decoder<E, Unpadded>, Error>(tryResult.errValue()) }
            return Result.Ok<Decoder<E, Unpadded>, Error>(Decoder(line = Line.default(), lineReader = lineReader, remainingLen = remainingLen, blockBuffer = BlockBuffer.default(), encoding = Unit))
        }

        /**
         * Create a new decoder for a byte slice containing Base64 which
         * line wraps at the given line length.
         *
         * Trailing newlines are not supported and must be removed in advance.
         *
         * Newlines are handled according to what are roughly [RFC7468] conventions:
         *
         * ```text
         * [parsers] MUST handle different newline conventions
         * ```
         *
         * RFC7468 allows any of the following as newlines, and allows a mixture
         * of different types of newlines:
         *
         * ```text
         * eol        = CRLF / CR / LF
         * ```
         *
         * # Returns
         * - `Ok(decoder)` on success.
         * - `Err(Error.InvalidLength)` if the input buffer is empty or the line
         *   width is zero.
         *
         * [RFC7468]: https://datatracker.ietf.org/doc/html/rfc7468
         */
        public fun <Unpadded, E : Encoding<Unpadded>> newWrapped(input: List<UByte>, lineWidth: Int): Result<Decoder<E, Unpadded>, Error> {
            val lineReader = when (val tryResult = LineReader.newWrapped(input, lineWidth)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Decoder<E, Unpadded>, Error>(tryResult.errValue()) }
            val remainingLen = when (val tryResult = lineReader.decodedLen<E>()) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Decoder<E, Unpadded>, Error>(tryResult.errValue()) }
            return Result.Ok<Decoder<E, Unpadded>, Error>(Decoder(line = Line.default(), lineReader = lineReader, remainingLen = remainingLen, blockBuffer = BlockBuffer.default(), encoding = Unit))
        }
    }
}

/**
 * Base64 decode buffer for a 1-block input.
 *
 * This handles a partially decoded block of data, i.e. data which has been
 * decoded but not read.
 */
public open class BlockBuffer(
    /**
     * 3 decoded bytes from a 4-byte Base64-encoded input.
     */
    public var decoded: UByteArray,
    /**
     * Length of the buffer.
     */
    public var length: Int,
    /**
     * Position within the buffer.
     */
    public var position: Int,
) {
    public open fun clone(): BlockBuffer = BlockBuffer(decoded, length, position)

    /**
     * Fill the buffer by decoding up to 3 bytes of decoded Base64 input.
     */
    public open fun fill(decodedInput: List<UByte>): Result<Unit, Error> {
        check(this.isEmpty())
        if (decodedInput.size > BlockBuffer.SIZE) {
            return Result.Err<Unit, Error>(InvalidLength)
        }
        this.position = 0
        this.length = decodedInput.size
        run { val dstTmp3 = this.decoded; val srcTmp3 = decodedInput; for (idxTmp3 in srcTmp3.indices) dstTmp3[idxTmp3] = srcTmp3[idxTmp3] }
        return Result.Ok<Unit, Error>(Unit)
    }

    /**
     * Take a specified number of bytes from the buffer.
     *
     * Returns as many bytes as possible, or an empty slice if the buffer has
     * already been read to completion.
     */
    public open fun take(nbytes: Int): Result<List<UByte>, Error> {
        var nbytes1 = nbytes
        check(this.position <= this.length)
        val startPos = this.position
        val remainingLen = when (val tryResult = (this.length.checkedSub(startPos)?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
        if (nbytes1 > remainingLen) {
            nbytes1 = remainingLen
        }
        this.position = when (val tryResult = (this.position.checkedAdd(nbytes1)?.let { Result.Ok(it) } ?: Result.Err(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
        return Result.Ok<List<UByte>, Error>(((((this.decoded).sliceArray(startPos until this.decoded.size))).sliceArray(0 until nbytes1)))
    }

    /**
     * Have all of the bytes in this buffer been consumed?
     */
    public open fun isEmpty(): Boolean = this.position == this.length

    public companion object {
        /**
         * Size of the buffer in bytes.
         */
        public val SIZE: Int = 3
    }
}

/**
 * A single line of linewrapped data, providing a read buffer.
 */
public open class Line(
    /**
     * Remaining data in the line
     */
    public var remaining: List<UByte>,
) {
    public open fun clone(): Line = Line(remaining)

    /**
     * Take up to `nbytes` from this line buffer.
     */
    public open fun take(nbytes: Int): List<UByte> {
        val (bytes, rest) =
            if (nbytes < this.remaining.size) {
                this.remaining.splitAt(nbytes)
            } else {
                Pair(this.remaining, listOf().asRef())
            }
        this.remaining = rest
        return bytes
    }

    /**
     * Slice off a tail of a given length.
     */
    public open fun sliceTail(nbytes: Int): Result<List<UByte>, Error> {
        val offset = when (val tryResult = (this.len().checkedSub(nbytes)?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<List<UByte>, Error>(tryResult.errValue()) }
        return (this.remaining.get(offset until Int.MAX_VALUE)?.let { Result.Ok<List<UByte>, Error>(it) } ?: Result.Err<List<UByte>, Error>(InvalidLength))
    }

    /**
     * Get the number of bytes remaining in this line.
     */
    public open fun len(): Int = this.remaining.size

    /**
     * Is the buffer for this line empty?
     */
    public open fun isEmpty(): Boolean = this.len() == 0

    /**
     * Trim the newline off the end of this line.
     */
    public open fun trimEnd(): Line =
        Line.new(run {
            val matchVal = this.remaining
            when {
                matchVal.size >= 2 && matchVal[matchVal.size - 2] == CHAR_CR && matchVal[matchVal.size - 1] == CHAR_LF -> {
                    val line = matchVal.subList(0, matchVal.size - 2)
                    line
                }
                matchVal.size >= 1 && matchVal[matchVal.size - 1] == CHAR_CR -> {
                    val line1 = matchVal.subList(0, matchVal.size - 1)
                    line1
                }
                matchVal.size >= 1 && matchVal[matchVal.size - 1] == CHAR_LF -> {
                    val line2 = matchVal.subList(0, matchVal.size - 1)
                    line2
                }
                else -> {
                    val line3 = matchVal
                    line3
                }
            }
        })

    public companion object {
        public fun default(): Line = Line.new(listOf())

        /**
         * Create a new line which wraps the given input data.
         */
        public fun new(bytes: List<UByte>): Line = Line(remaining = bytes)
    }
}

/**
 * Iterator over multi-line Base64 input.
 */
public open class LineReader(
    /**
     * Remaining linewrapped data to be processed.
     */
    public var remaining: List<UByte>,
    /**
     * Line width.
     */
    public var lineWidth: Int?,
) : Iterable<Result<Line, Error>> {
    override fun iterator(): Iterator<Result<Line, Error>> = object : AbstractIterator<Result<Line, Error>>() {
        override fun computeNext() {
            when (val v = this@LineReader.next()) {
                null -> done()
                else -> setNext(v)
            }
        }
    }

    public open fun clone(): LineReader = LineReader(remaining, lineWidth)

    /**
     * Is this line reader empty?
     */
    public open fun isEmpty(): Boolean = this.remaining.isEmpty()

    /**
     * Get the total length of the data decoded from this line reader.
     */
    public open fun <Unpadded, E : Encoding<Unpadded>> decodedLen(decodeEFn: (AsRef<List<UByte>>, MutableList<UByte>) -> Result<List<UByte>, Error>): Result<Int, Error> {
        val buffer = UByteArray(4) { 0u.toUByte() }
        val lines = this.clone()
        var line =
            when (val matchVal = when (val tryResult = lines.next().transpose()) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }) {
                null -> { return Result.Ok<Int, Error>(0) }
                else -> {
                    val l = matchVal
                    l
                }
            }
        var base64Len = 0
        while (true) {
            base64Len = when (val tryResult = (base64Len.checkedAdd(line.len())?.let { Result.Ok(it) } ?: Result.Err(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }
            when (val matchVal1 = when (val tryResult = lines.next().transpose()) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }) {
                // To compute an exact decoded length we need to decode the
                // last Base64 block and get the decoded length.
                //
                // This is what the somewhat complex code below is doing.
                null -> {
                    // Compute number of bytes in the last block (may be unpadded)
                    val base64LastBlockLen =
                        when (val matchVal2 = base64Len % 4) {
                            0 -> 4
                            else -> {
                                val n = matchVal2
                                n
                            }
                        }
                    // Compute decoded length without the last block
                    val decodedLen = io.github.kotlinmania.base64ct.encoding.decodedLen(when (val tryResult = (base64Len.checkedSub(base64LastBlockLen.toInt())?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) })
                    // Compute the decoded length of the last block
                    val out = UByteArray(3) { 0u.toUByte() }
                    val lastBlockLen =
                        if (line.len() < base64LastBlockLen) {
                            val bufferedPartLen = when (val tryResult = (base64LastBlockLen.checkedSub(line.len())?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }
                            val offset = when (val tryResult = (4.checkedSub(bufferedPartLen.toInt())?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }
                            for (i in 0 until bufferedPartLen) {
                                buffer[i] = buffer[when (val tryResult = (offset.checkedAdd(i.toInt())?.let { Result.Ok(it) } ?: Result.Err(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }]
                            }
                            run { val dstTmp4 = ((buffer).sliceArray(bufferedPartLen until buffer.size)); val srcTmp4 = line.remaining; for (idxTmp4 in srcTmp4.indices) dstTmp4[idxTmp4] = srcTmp4[idxTmp4] }
                            val bufferLen = when (val tryResult = (bufferedPartLen.checkedAdd(line.len())?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }
                            when (val tryResult = decodeEFn(((buffer).sliceArray(0 until bufferLen)), out)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }.len()
                        } else {
                            val lastBlock = when (val tryResult = line.sliceTail(base64LastBlockLen)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }
                            when (val tryResult = decodeEFn(lastBlock, out)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }.len()
                        }
                    return (decodedLen.checkedAdd(lastBlockLen)?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))
                }
                else -> {
                    val l1 = matchVal1
                    // Store the end of the line in the buffer so we can
                    // reassemble the last block to determine the real length
                    run { val dstTmp5 = buffer; val srcTmp5 = (when (val tryResult = line.sliceTail(4)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }); for (idxTmp5 in srcTmp5.indices) dstTmp5[idxTmp5] = srcTmp5[idxTmp5] }
                    line = l1
                }
            }
        }
    }

    public open fun next(): Result<Line, Error>? {
        return when (val matchVal = this.lineWidth) {
            null -> {
                if (!this.remaining.isEmpty()) {
                    val line = Line.new(this.remaining).trimEnd()
                    this.remaining = "".encodeToByteArray().map { it.toUByte() }
                    if (line.isEmpty()) {
                        null
                    } else {
                        Result.Ok(line)
                    }
                } else {
                    null
                }
            }
            else -> {
                val lineWidth = matchVal
                val rest3 =
                    run {
                        val matchVal1 = this.remaining.get(lineWidth until Int.MAX_VALUE)
                        when {
                            matchVal1 == null -> {
                                if (this.remaining.isEmpty()) {
                                    return null
                                } else {
                                    val line1 = Line.new(this.remaining).trimEnd()
                                    this.remaining = listOf()
                                    return Result.Ok(line1)
                                }
                            }
                            matchVal1 != null && matchVal1.isEmpty() -> {
                                if (this.remaining.isEmpty()) {
                                    return null
                                } else {
                                    val line2 = Line.new(this.remaining).trimEnd()
                                    this.remaining = listOf()
                                    return Result.Ok(line2)
                                }
                            }
                            matchVal1 != null && matchVal1.size >= 2 && matchVal1[0] == CHAR_CR && matchVal1[1] == CHAR_LF -> {
                                val rest = matchVal1.subList(2, matchVal1.size)
                                rest
                            }
                            matchVal1 != null && matchVal1.size >= 1 && matchVal1[0] == CHAR_CR -> {
                                val rest1 = matchVal1.subList(1, matchVal1.size)
                                rest1
                            }
                            matchVal1 != null && matchVal1.size >= 1 && matchVal1[0] == CHAR_LF -> {
                                val rest2 = matchVal1.subList(1, matchVal1.size)
                                rest2
                            }
                            else -> {
                                // Expected a leading newline
                                return Result.Err(InvalidEncoding)
                            }
                        }
                    }
                val line3 = Line.new(((this.remaining).subList(0, lineWidth)))
                this.remaining = rest3
                Result.Ok(line3)
            }
        }
    }

    public companion object {
        /**
         * Create a new reader which operates over continugous unwrapped data.
         */
        public fun newUnwrapped(bytes: List<UByte>): Result<LineReader, Error> =
            if (bytes.isEmpty()) {
                Result.Err<LineReader, Error>(InvalidLength)
            } else {
                Result.Ok<LineReader, Error>(LineReader(remaining = bytes, lineWidth = null))
            }

        /**
         * Create a new reader which operates over linewrapped data.
         */
        public fun newWrapped(bytes: List<UByte>, lineWidth: Int): Result<LineReader, Error> {
            if (lineWidth < MIN_LINE_WIDTH) {
                return Result.Err<LineReader, Error>(InvalidLength)
            }
            val reader = when (val tryResult = LineReader.newUnwrapped(bytes)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<LineReader, Error>(tryResult.errValue()) }
            reader.lineWidth = lineWidth
            return Result.Ok<LineReader, Error>(reader)
        }
    }
}
