// port-lint: source decoder.rs
package io.github.kotlinmania.base64ct.decoder

import io.github.kotlinmania.base64ct.ByteSlice
import io.github.kotlinmania.base64ct.ByteVec
import io.github.kotlinmania.base64ct.DecodeResult
import io.github.kotlinmania.base64ct.DecoderResult
import io.github.kotlinmania.base64ct.MIN_LINE_WIDTH
import io.github.kotlinmania.base64ct.OperationResult
import io.github.kotlinmania.base64ct.ReadResult
import io.github.kotlinmania.base64ct.asSlice
import io.github.kotlinmania.base64ct.encoding.Encoding
import io.github.kotlinmania.base64ct.encoding.decodeSlice
import io.github.kotlinmania.base64ct.encoding.decodedLen
import io.github.kotlinmania.base64ct.errors.Error
import io.github.kotlinmania.base64ct.lineending.CHAR_CR
import io.github.kotlinmania.base64ct.lineending.CHAR_LF
import io.github.kotlinmania.base64ct.usizeCheckedAdd
import io.github.kotlinmania.base64ct.usizeCheckedMul
import io.github.kotlinmania.base64ct.usizeCheckedSub

// Buffered Base64 decoder.

/**
 * Stateful Base64 decoder with support for buffered, incremental decoding.
 *
 * The `E` type parameter can be any type which implements [Encoding] such as
 * `Base64` or `Base64Unpadded`.
 */
// generic by design: E selects the alphabet retained by this decoder and its clones.
public class Decoder<E : Encoding> private constructor(
    private var line: Line,
    private val lineReader: LineReader,
    private var remainingLength: Int,
    private val blockBuffer: BlockBuffer,
    private val encoding: E,
) {
    public companion object {
        /**
         * Create a new decoder for a byte slice containing contiguous
         * (non-newline-delimited) Base64-encoded data.
         */
        public fun <E : Encoding> new(input: ByteArray, encoding: E): DecoderResult<E> {
            val readerResult = LineReader.newUnwrapped(input.asSlice())
            val reader = readerResult.line ?: return DecoderResult.failure(checkNotNull(readerResult.error))
            val totalDecoded = reader.decodedLen(encoding)
            val remaining = totalDecoded.length ?: return DecoderResult.failure(checkNotNull(totalDecoded.error))
            return DecoderResult.ok(
                Decoder(
                    line = Line.default(),
                    lineReader = reader,
                    remainingLength = remaining,
                    blockBuffer = BlockBuffer.default(),
                    encoding = encoding,
                ),
            )
        }

        /**
         * Create a new decoder for a byte slice containing Base64 which
         * line wraps at the given line length (`CRLF`, `CR`, or `LF` per RFC 7468).
         */
        public fun <E : Encoding> newWrapped(
            input: ByteArray,
            lineWidth: Int,
            encoding: E,
        ): DecoderResult<E> {
            val readerResult = LineReader.newWrapped(input.asSlice(), lineWidth)
            val reader = readerResult.line ?: return DecoderResult.failure(checkNotNull(readerResult.error))
            val totalDecoded = reader.decodedLen(encoding)
            val remaining = totalDecoded.length ?: return DecoderResult.failure(checkNotNull(totalDecoded.error))
            return DecoderResult.ok(
                Decoder(
                    line = Line.default(),
                    lineReader = reader,
                    remainingLength = remaining,
                    blockBuffer = BlockBuffer.default(),
                    encoding = encoding,
                ),
            )
        }
    }

    public fun clone(): Decoder<E> =
        Decoder(
            line = line.clone(),
            lineReader = lineReader.clone(),
            remainingLength = remainingLength,
            blockBuffer = blockBuffer.clone(),
            encoding = encoding,
        )

    /**
     * Fill the provided buffer with data decoded from Base64.
     *
     * Enough Base64 input data must remain to fill the entire buffer.
     */
    public fun decode(out: ByteArray): DecodeResult = decodeInto(out.asSlice())

    private fun decodeInto(out: ByteSlice): DecodeResult {
        if (isFinished() && out.isNotEmpty()) {
            return DecodeResult.failure(Error.InvalidLength)
        }

        var outPos = 0

        while (outPos < out.size) {
            if (!blockBuffer.isEmpty()) {
                val outRem =
                    usizeCheckedSub(out.size, outPos)
                        ?: return DecodeResult.failure(Error.InvalidLength)
                val bytes =
                    blockBuffer.take(outRem)
                        ?: return DecodeResult.failure(Error.InvalidLength)
                bytes.copyTo(out.slice(outPos))
                outPos = usizeCheckedAdd(outPos, bytes.size)
                    ?: return DecodeResult.failure(Error.InvalidLength)
            }

            if (line.isEmpty() && !lineReader.isEmpty()) {
                val err = advanceLine()
                if (err != null) {
                    return DecodeResult.failure(err)
                }
            }

            val inBlocks = line.len() / 4
            val outRem =
                usizeCheckedSub(out.size, outPos)
                    ?: return DecodeResult.failure(Error.InvalidLength)
            val outBlocks = outRem / 3
            val blocks = minOf(inBlocks, outBlocks)
            val alignedInputBytes =
                usizeCheckedMul(blocks, 4)
                    ?: return DecodeResult.failure(Error.InvalidLength)
            val inAligned = line.take(alignedInputBytes)

            if (inAligned.isNotEmpty()) {
                val alignedOutputBytes =
                    usizeCheckedMul(blocks, 3)
                        ?: return DecodeResult.failure(Error.InvalidLength)
                val outEnd =
                    usizeCheckedAdd(outPos, alignedOutputBytes)
                        ?: return DecodeResult.failure(Error.InvalidLength)
                val outBuf = out.slice(outPos, outEnd)
                val decoded = performDecode(inAligned, outBuf)
                val decodedSlice =
                    decoded.value
                        ?: return DecodeResult.failure(checkNotNull(decoded.error))
                outPos = usizeCheckedAdd(outPos, decodedSlice.size)
                    ?: return DecodeResult.failure(Error.InvalidLength)
            }

            if (outPos < out.size) {
                if (isFinished()) {
                    return DecodeResult.failure(Error.InvalidLength)
                } else {
                    val fillErr = fillBlockBuffer()
                    if (fillErr != null) {
                        return DecodeResult.failure(fillErr)
                    }
                }
            }
        }

        remainingLength = usizeCheckedSub(remainingLength, out.size)
            ?: return DecodeResult.failure(Error.InvalidLength)
        return DecodeResult.ok(out)
    }

    /**
     * Decode all remaining Base64 data, appending the result into [buf].
     */
    public fun decodeToEnd(buf: ByteVec): DecodeResult {
        val startLen = buf.size
        val remaining = remainingLen()
        val totalLen =
            usizeCheckedAdd(startLen, remaining)
                ?: return DecodeResult.failure(Error.InvalidLength)

        if (totalLen > buf.capacity()) {
            val additional =
                usizeCheckedSub(totalLen, buf.capacity())
                    ?: return DecodeResult.failure(Error.InvalidLength)
            buf.reserve(additional)
        }

        buf.extendZeroes(remaining)
        val tail = buf.tailSlice(startLen)
        val decoded = decodeInto(tail)
        val slice = decoded.value ?: return DecodeResult.failure(checkNotNull(decoded.error))
        return DecodeResult.ok(slice)
    }

    /**
     * Get the length of the remaining data after Base64 decoding.
     */
    public fun remainingLen(): Int = remainingLength

    /**
     * Has all of the input data been decoded?
     */
    public fun isFinished(): Boolean =
        line.isEmpty() && lineReader.isEmpty() && blockBuffer.isEmpty()

    /**
     * Fill the block buffer with data.
     */
    private fun fillBlockBuffer(): Error? {
        val buf = ByteArray(BlockBuffer.SIZE).asSlice()

        val decoded =
            if (line.len() < 4 && !lineReader.isEmpty()) {
                val tmp = ByteArray(4).asSlice()
                val lineEnd = line.take(4)
                lineEnd.copyTo(tmp)

                val advanceErr = advanceLine()
                if (advanceErr != null) {
                    return advanceErr
                }
                val needed = usizeCheckedSub(4, lineEnd.size) ?: return Error.InvalidLength
                val lineBegin = line.take(needed)
                lineBegin.copyTo(tmp.slice(lineEnd.size))

                val tmpLen =
                    usizeCheckedAdd(lineBegin.size, lineEnd.size)
                        ?: return Error.InvalidLength
                performDecode(tmp.slice(0, tmpLen), buf)
            } else {
                val block = line.take(4)
                performDecode(block, buf)
            }

        val slice = decoded.value ?: return checkNotNull(decoded.error)
        return blockBuffer.fill(slice)
    }

    /**
     * Advance the internal buffer to the next line.
     */
    private fun advanceLine(): Error? {
        check(line.isEmpty()) { "expected line buffer to be empty" }
        val step = lineReader.next() ?: return Error.InvalidLength
        val nextLine = step.line ?: return checkNotNull(step.error)
        line = nextLine
        return null
    }

    /**
     * Perform Base64 decoding operation.
     */
    private fun performDecode(src: ByteSlice, dst: ByteSlice): DecodeResult =
        if (isFinished()) {
            encoding.decodeSlice(src, dst)
        } else {
            encoding.unpadded.decodeSlice(src, dst)
        }

    /**
     * Pull decoded bytes into [buf], returning `0` once finished (`std::io::Read::read`).
     */
    public fun read(buf: ByteArray): ReadResult {
        if (isFinished()) {
            return ReadResult.ok(0)
        }
        val sliceLen = minOf(buf.size, remainingLen())
        val slice = buf.asSlice().slice(0, sliceLen)
        val decoded = decodeInto(slice)
        val err = decoded.error
        return if (err != null) {
            ReadResult.failure(err)
        } else {
            ReadResult.ok(slice.size)
        }
    }

    /**
     * Read all remaining decoded bytes into [buf].
     */
    public fun readToEnd(buf: ByteVec): ReadResult {
        if (isFinished()) {
            return ReadResult.ok(0)
        }
        val decoded = decodeToEnd(buf)
        val slice = decoded.value ?: return ReadResult.failure(checkNotNull(decoded.error))
        return ReadResult.ok(slice.size)
    }

    /**
     * Read the exact number of bytes required to fill [buf].
     */
    public fun readExact(buf: ByteArray): OperationResult {
        val decoded = decodeInto(buf.asSlice())
        val err = decoded.error
        return if (err != null) {
            OperationResult.failure(err)
        } else {
            OperationResult.ok()
        }
    }
}

/**
 * Base64 decode buffer for a 1-block input.
 */
private class BlockBuffer(
    private val decoded: ByteArray = ByteArray(SIZE),
    private var length: Int = 0,
    private var position: Int = 0,
) {
    companion object {
        const val SIZE: Int = 3

        fun default(): BlockBuffer = BlockBuffer()
    }

    fun fill(decodedInput: ByteSlice): Error? {
        check(isEmpty()) { "expected block buffer to be empty" }
        if (decodedInput.size > SIZE) {
            return Error.InvalidLength
        }
        position = 0
        length = decodedInput.size
        decodedInput.copyTo(decoded.asSlice())
        return null
    }

    fun take(nbytes: Int): ByteSlice? {
        check(position <= length)
        val startPos = position
        val remainingLen = usizeCheckedSub(length, startPos) ?: return null
        val count = minOf(nbytes, remainingLen)
        position = usizeCheckedAdd(position, count) ?: return null
        return decoded.asSlice().slice(startPos, position)
    }

    fun isEmpty(): Boolean = position == length

    fun clone(): BlockBuffer = BlockBuffer(decoded.copyOf(), length, position)
}

/**
 * A single line of linewrapped data, providing a read buffer.
 */
public class Line internal constructor(
    internal var remaining: ByteSlice = ByteArray(0).asSlice(),
) {
    internal fun take(nbytes: Int): ByteSlice {
        val count = minOf(nbytes, remaining.size)
        val bytes = remaining.slice(0, count)
        remaining = remaining.slice(count)
        return bytes
    }

    internal fun sliceTail(nbytes: Int): ByteSlice? {
        val offset = usizeCheckedSub(len(), nbytes) ?: return null
        return remaining.sliceOrNull(offset)
    }

    internal fun len(): Int = remaining.size

    internal fun isEmpty(): Boolean = len() == 0

    internal fun trimEnd(): Line {
        val length = len()
        val removed =
            when {
                length >= 2 && remaining[length - 2] == CHAR_CR && remaining[length - 1] == CHAR_LF -> 2
                length >= 1 && (remaining[length - 1] == CHAR_CR || remaining[length - 1] == CHAR_LF) -> 1
                else -> 0
            }
        return Line(remaining.slice(0, length - removed))
    }

    internal fun clone(): Line = Line(remaining)

    internal companion object {
        fun default(): Line = new(ByteArray(0).asSlice())

        fun new(bytes: ByteSlice): Line = Line(bytes)
    }
}

internal class LineStep(
    val line: Line?,
    val error: Error?,
) {
    companion object {
        fun ok(line: Line): LineStep = LineStep(line, null)

        fun failure(error: Error): LineStep = LineStep(null, error)
    }
}

internal class ReaderCreation(
    val line: LineReader?,
    val error: Error?,
) {
    companion object {
        fun ok(reader: LineReader): ReaderCreation = ReaderCreation(reader, null)

        fun failure(error: Error): ReaderCreation = ReaderCreation(null, error)
    }
}

internal class DecodedLenOutcome(
    val length: Int?,
    val error: Error?,
) {
    companion object {
        fun ok(length: Int): DecodedLenOutcome = DecodedLenOutcome(length, null)

        fun failure(error: Error): DecodedLenOutcome = DecodedLenOutcome(null, error)
    }
}

internal typealias Item = LineStep

/**
 * Iterator over multi-line Base64 input.
 */
internal class LineReader private constructor(
    private var remaining: ByteSlice,
    private var lineWidth: Int?,
) {
    companion object {
        fun newUnwrapped(bytes: ByteSlice): ReaderCreation =
            if (bytes.isEmpty()) {
                ReaderCreation.failure(Error.InvalidLength)
            } else {
                ReaderCreation.ok(LineReader(bytes, null))
            }

        fun newWrapped(bytes: ByteSlice, lineWidth: Int): ReaderCreation {
            if (lineWidth < MIN_LINE_WIDTH) {
                return ReaderCreation.failure(Error.InvalidLength)
            }
            val unwrapped = newUnwrapped(bytes)
            val reader = unwrapped.line ?: return unwrapped
            reader.lineWidth = lineWidth
            return ReaderCreation.ok(reader)
        }
    }

    fun clone(): LineReader = LineReader(remaining, lineWidth)

    fun isEmpty(): Boolean = remaining.isEmpty()

    fun decodedLen(encoding: Encoding): DecodedLenOutcome {
        val buffer = ByteArray(4).asSlice()
        val lines = clone()
        val firstStep = lines.next() ?: return DecodedLenOutcome.ok(0)
        var line = firstStep.line ?: return DecodedLenOutcome.failure(checkNotNull(firstStep.error))
        var base64Len = 0

        while (true) {
            base64Len = usizeCheckedAdd(base64Len, line.len())
                ?: return DecodedLenOutcome.failure(Error.InvalidLength)

            val nextStep = lines.next()
            if (nextStep != null) {
                val nextLine =
                    nextStep.line
                        ?: return DecodedLenOutcome.failure(checkNotNull(nextStep.error))
                val tail =
                    line.sliceTail(4)
                        ?: return DecodedLenOutcome.failure(Error.InvalidLength)
                tail.copyTo(buffer)
                line = nextLine
            } else {
                val base64LastBlockLen =
                    when (val rem = base64Len % 4) {
                        0 -> 4
                        else -> rem
                    }

                val prefixBase64Len =
                    usizeCheckedSub(base64Len, base64LastBlockLen)
                        ?: return DecodedLenOutcome.failure(Error.InvalidLength)
                val prefixDecodedLen = decodedLen(prefixBase64Len)

                val out = ByteArray(3).asSlice()
                val lastBlockLen =
                    if (line.len() < base64LastBlockLen) {
                        val bufferedPartLen =
                            usizeCheckedSub(base64LastBlockLen, line.len())
                                ?: return DecodedLenOutcome.failure(Error.InvalidLength)
                        val offset =
                            usizeCheckedSub(4, bufferedPartLen)
                                ?: return DecodedLenOutcome.failure(Error.InvalidLength)

                        for (i in 0 until bufferedPartLen) {
                            val srcIdx =
                                usizeCheckedAdd(offset, i)
                                    ?: return DecodedLenOutcome.failure(Error.InvalidLength)
                            buffer[i] = buffer[srcIdx]
                        }

                        line.remaining.copyTo(buffer.slice(bufferedPartLen))
                        val bufferLen =
                            usizeCheckedAdd(bufferedPartLen, line.len())
                                ?: return DecodedLenOutcome.failure(Error.InvalidLength)
                        val decodedLast = encoding.decodeSlice(buffer.slice(0, bufferLen), out)
                        val slice =
                            decodedLast.value
                                ?: return DecodedLenOutcome.failure(checkNotNull(decodedLast.error))
                        slice.size
                    } else {
                        val lastBlock =
                            line.sliceTail(base64LastBlockLen)
                                ?: return DecodedLenOutcome.failure(Error.InvalidLength)
                        val decodedLast = encoding.decodeSlice(lastBlock, out)
                        val slice =
                            decodedLast.value
                                ?: return DecodedLenOutcome.failure(checkNotNull(decodedLast.error))
                        slice.size
                    }

                val total =
                    usizeCheckedAdd(prefixDecodedLen, lastBlockLen)
                        ?: return DecodedLenOutcome.failure(Error.InvalidLength)
                return DecodedLenOutcome.ok(total)
            }
        }
    }

    fun next(): Item? {
        val width = lineWidth
        if (width != null) {
            val rest = remaining.sliceOrNull(width)
            if (rest == null || rest.isEmpty()) {
                return if (remaining.isEmpty()) {
                    null
                } else {
                    val trimmed = Line.new(remaining).trimEnd()
                    remaining = remaining.slice(remaining.size)
                    LineStep.ok(trimmed)
                }
            }

            val afterNewline =
                when {
                    rest.size >= 2 && rest[0] == CHAR_CR && rest[1] == CHAR_LF -> rest.slice(2)
                    rest[0] == CHAR_CR -> rest.slice(1)
                    rest[0] == CHAR_LF -> rest.slice(1)
                    else -> return LineStep.failure(Error.InvalidEncoding)
                }

            val current = Line.new(remaining.slice(0, width))
            remaining = afterNewline
            return LineStep.ok(current)
        } else if (remaining.isNotEmpty()) {
            val trimmed = Line.new(remaining).trimEnd()
            remaining = remaining.slice(remaining.size)
            return if (trimmed.isEmpty()) {
                null
            } else {
                LineStep.ok(trimmed)
            }
        } else {
            return null
        }
    }
}
