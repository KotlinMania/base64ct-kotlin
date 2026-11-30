// port-lint: source encoder.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.base64ct.encoder

import io.github.kotlinmania.base64ct.MIN_LINE_WIDTH
import io.github.kotlinmania.base64ct.encoding.Encoding
import io.github.kotlinmania.base64ct.errors.Error
import io.github.kotlinmania.base64ct.errors.Error.InvalidLength
import io.github.kotlinmania.base64ct.errors.InvalidLengthError
import io.github.kotlinmania.base64ct.lineending.LineEnding
import io.github.kotlinmania.rustlang.core.mem.RustMutableReference
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.checkedMul
import io.github.kotlinmania.rustlang.core.num.checkedSub
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.slice.splitAt
import io.github.kotlinmania.rustlang.core.slice.splitAtMut
import io.github.kotlinmania.rustlang.core.str.len
import io.github.kotlinmania.rustlang.core.str.splitAt

// Buffered Base64 encoder.

/**
 * Stateful Base64 encoder with support for buffered, incremental encoding.
 *
 * The `E` type parameter can be any type which impls [Encoding] such as
 * [Base64] or [Base64Unpadded].
 */
public open class Encoder<E : Encoding<Unpadded>, Unpadded>(
    /**
     * Output buffer.
     */
    public var output: MutableList<UByte>,
    /**
     * Cursor within the output buffer.
     */
    public var position: Int,
    /**
     * Block buffer used for non-block-aligned data.
     */
    public var blockBuffer: BlockBuffer,
    /**
     * Configuration and state for line-wrapping the output at a specified
     * column.
     */
    public var lineWrapper: LineWrapper?,
    /**
     * Phantom parameter for the Base64 encoding in use.
     */
    public var encoding: Unit,
) : Write<Encoder<E, Unpadded>> {
    /**
     * Encode the provided buffer as Base64, writing it to the output buffer.
     *
     * # Returns
     * - `Ok(())` if the expected amount of data was read
     * - `Err(Error.InvalidLength)` if there is insufficient space in the output buffer
     */
    public open fun encode(input: List<UByte>): Result<Unit, Error> {
        var input1 = input
        // If there's data in the block buffer, fill it
        if (!this.blockBuffer.isEmpty()) {
            when (val tryResult = this.processBuffer(input1)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
        }
        while (!input1.isEmpty()) {
            // Attempt to encode a stride of block-aligned data
            val inBlocks = input1.size / 3
            val outBlocks = this.remaining().len() / 4
            val blocks = minOf(inBlocks, outBlocks)
            // When line wrapping, cap the block-aligned stride at near/at line length
            when (val matchVal = this.lineWrapper) {
                null -> {}
                else -> {
                    val lineWrapper = matchVal
                    when (val tryResult = lineWrapper.wrapBlocks(blocks)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
                }
            }
            if (blocks > 0) {
                val len = when (val tryResult = (blocks.checkedMul(3)?.let { Result.Ok<Unit, Error>(it) } ?: Result.Err<Unit, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
                val (inAligned, inRem) = input1.splitAt(len)
                input1 = inRem
                when (val tryResult = this.performEncode(inAligned)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
            }
            // If there's remaining non-aligned data, fill the block buffer
            if (!input1.isEmpty()) {
                when (val tryResult = this.processBuffer(input1)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
            }
        }
        return Result.Ok<Unit, Error>(Unit)
    }

    /**
     * Get the position inside of the output buffer where the write cursor
     * is currently located.
     */
    public open fun position(): Int = this.position

    /**
     * Finish encoding data, returning the resulting Base64 as a `String`.
     */
    public open fun finish(): Result<String, Error> = this.finishWithRemaining().map({ (base64, _) -> base64 })

    /**
     * Finish encoding data, returning the resulting Base64 as a `String`
     * along with the remaining space in the output buffer.
     */
    public open fun finishWithRemaining(): Result<Pair<String, MutableList<UByte>>, Error> {
        if (!this.blockBuffer.isEmpty()) {
            val bufferLen = this.blockBuffer.position
            val block = this.blockBuffer.bytes
            when (val tryResult = this.performEncode(((block).sliceArray(0 until bufferLen)))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Pair<String, MutableList<UByte>>, Error>(tryResult.errValue()) }
        }
        val (base64, remaining) = this.output.splitAtMut(this.position)
        return Result.Ok<Pair<String, MutableList<UByte>>, Error>(Pair(when (val tryResult = String.fromUtf8(base64)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err(tryResult.errValue()) }, remaining))
    }

    /**
     * Borrow the remaining data in the buffer.
     */
    public open fun remaining(): MutableList<UByte> = this.output.subList(this.position, this.output.size)

    /**
     * Fill the block buffer with data, consuming and encoding it when the
     * buffer is full.
     */
    public open fun processBuffer(input: List<UByte>): Result<Unit, Error> {
        when (val tryResult = this.blockBuffer.fill(input)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
        if (this.blockBuffer.isFull()) {
            val block = this.blockBuffer.take()
            when (val tryResult = this.performEncode(block)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
        }
        return Result.Ok<Unit, Error>(Unit)
    }

    /**
     * Perform Base64 encoding operation.
     */
    public open fun performEncode(input: List<UByte>, encodeEFn: (List<UByte>, MutableList<UByte>) -> Result<String, InvalidLengthError>): Result<Int, Error> {
        val len = when (val tryResult = encodeEFn(input, this.remaining())) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }.len()
        // Insert newline characters into the output as needed
        when (val matchVal = this.lineWrapper) {
            null -> {}
            else -> {
                val lineWrapper = matchVal
                when (val tryResult = lineWrapper.insertNewlines(this.output.subList(this.position, this.output.size), len)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }
            }
        }
        this.position = when (val tryResult = (this.position.checkedAdd(len)?.let { Result.Ok(it) } ?: Result.Err(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, Error>(tryResult.errValue()) }
        return Result.Ok<Int, Error>(len)
    }

    public override fun write(buf: List<UByte>): Result<Int, io.github.kotlinmania.rustlang.core.error.Error> {
        when (val tryResult = this.encode(buf)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Int, io.github.kotlinmania.rustlang.core.error.Error>(tryResult.errValue()) }
        return Result.Ok<Int, io.github.kotlinmania.rustlang.core.error.Error>(buf.size)
    }

    public override fun flush(): Result<Unit, io.github.kotlinmania.rustlang.core.error.Error> {
        // Note(tarcieri): return an error if there's still data remaining in the buffer?
        return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.error.Error>(Unit)
    }

    public companion object {
        /**
         * Create a new encoder which writes output to the given byte slice.
         *
         * Output constructed using this method is not line-wrapped.
         */
        public fun <Unpadded, E : Encoding<Unpadded>> new(output: MutableList<UByte>): Result<Encoder<E, Unpadded>, Error> {
            if (output.isEmpty()) {
                return Result.Err<Encoder<E, Unpadded>, Error>(InvalidLength)
            }
            return Result.Ok<Encoder<E, Unpadded>, Error>(Encoder(output = output, position = 0, blockBuffer = BlockBuffer.default(), lineWrapper = null, encoding = Unit))
        }

        /**
         * Create a new encoder which writes line-wrapped output to the given byte
         * slice.
         *
         * Output will be wrapped at the specified interval, using the provided
         * line ending. Use [LineEnding.default] to use the conventional line
         * ending for the target OS.
         *
         * Minimum allowed line width is 4.
         */
        public fun <Unpadded, E : Encoding<Unpadded>> newWrapped(output: MutableList<UByte>, width: Int, ending: LineEnding): Result<Encoder<E, Unpadded>, Error> {
            val encoder = when (val tryResult = Encoder.new(output)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Encoder<E, Unpadded>, Error>(tryResult.errValue()) }
            encoder.lineWrapper = when (val tryResult = LineWrapper.new(width, ending)) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Encoder<E, Unpadded>, Error>(tryResult.errValue()) }
            return Result.Ok<Encoder<E, Unpadded>, Error>(encoder)
        }
    }
}

/**
 * Base64 encode buffer for a 1-block output.
 *
 * This handles a partial block of data, i.e. data which hasn't been
 */
public open class BlockBuffer(
    /**
     * 3 decoded bytes to be encoded to a 4-byte Base64-encoded input.
     */
    public var bytes: UByteArray,
    /**
     * Position within the buffer.
     */
    public var position: Int,
) {
    public open fun clone(): BlockBuffer = BlockBuffer(bytes, position)

    /**
     * Fill the remaining space in the buffer with the input data.
     */
    public open fun fill(input: List<UByte>): Result<Unit, Error> {
        var input1 = input
        val remaining = when (val tryResult = (BlockBuffer.SIZE.checkedSub(this.position)?.let { Result.Ok<Unit, Error>(it) } ?: Result.Err<Unit, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
        val len = minOf(input1.size, remaining)
        run { val dstTmp0 = ((this.bytes).sliceArray(this.position until this.bytes.size)); val srcTmp0 = ((input1).subList(0, len)); for (idxTmp0 in srcTmp0.indices) dstTmp0[idxTmp0] = srcTmp0[idxTmp0] }
        this.position = when (val tryResult = (this.position.checkedAdd(len.toInt())?.let { Result.Ok(it) } ?: Result.Err(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
        input1 = ((input1).subList(len, (input1).size))
        return Result.Ok<Unit, Error>(Unit)
    }

    /**
     * Take the output buffer, resetting the position to 0.
     */
    public open fun take(): UByteArray {
        var selfMut = this
        check(selfMut.isFull())
        val result = selfMut.bytes
        selfMut = BlockBuffer.default()
        return result
    }

    /**
     * Is the buffer empty?
     */
    public open fun isEmpty(): Boolean = this.position == 0

    /**
     * Is the buffer full?
     */
    public open fun isFull(): Boolean = this.position == BlockBuffer.SIZE

    public companion object {
        /**
         * Size of the buffer in bytes: 3-bytes of unencoded input which
         * Base64 encode to 4-bytes of output.
         */
        public val SIZE: Int = 3
    }
}

/**
 * Helper for wrapping Base64 at a given line width.
 */
public open class LineWrapper(
    /**
     * Number of bytes remaining in the current line.
     */
    public var remaining: Int,
    /**
     * Column at which Base64 should be wrapped.
     */
    public var width: Int,
    /**
     * Newline characters to use at the end of each line.
     */
    public var ending: LineEnding,
) {
    /**
     * Wrap the number of blocks to encode near/at EOL.
     */
    public open fun wrapBlocks(blocks: RustMutableReference<Int>): Result<Unit, Error> {
        val blocks1 = blocks
        if (when (val tryResult = ((blocks1).read().checkedMul(4)?.let { Result.Ok<Unit, Error>(it) } ?: Result.Err<Unit, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) } >= this.remaining) {
            (blocks1).write(this.remaining / 4)
        }
        return Result.Ok<Unit, Error>(Unit)
    }

    /**
     * Insert newlines into the output buffer as needed.
     */
    public open fun insertNewlines(buffer: MutableList<UByte>, len: RustMutableReference<Int>): Result<Unit, Error> {
        var buffer1 = buffer
        val len1 = len
        var bufferLen = (len1).read()
        if (bufferLen <= this.remaining) {
            this.remaining = when (val tryResult = (this.remaining.checkedSub(bufferLen)?.let { Result.Ok(it) } ?: Result.Err(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
            return Result.Ok<Unit, Error>(Unit)
        }
        buffer1 = buffer1.subList(this.remaining, buffer1.size)
        bufferLen = when (val tryResult = (bufferLen.checkedSub(this.remaining)?.let { Result.Ok(it) } ?: Result.Err(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
        // The `wrapBlocks` function should ensure the buffer is no larger than a Base64 block
        check(bufferLen <= 4) { "buffer too long: $bufferLen" }
        // Ensure space in buffer to add newlines
        val bufferEnd = when (val tryResult = (bufferLen.checkedAdd(this.ending.len())?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
        if (bufferEnd >= buffer1.size) {
            return Result.Err<Unit, Error>(InvalidLength)
        }
        // Shift the buffer contents to make space for the line ending
        for (i in (0 until bufferLen).rev()) {
            buffer1[when (val tryResult = (i.checkedAdd(this.ending.len())?.let { Result.Ok<Unit, Error>(it) } ?: Result.Err<Unit, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }] = buffer1[i]
        }
        run { val dstTmp1 = buffer1; val srcTmp1 = this.ending.asBytes(); for (idxTmp1 in srcTmp1.indices) dstTmp1[idxTmp1] = srcTmp1[idxTmp1] }
        (len1).write(when (val tryResult = (((len1).read()).checkedAdd(this.ending.len())?.let { Result.Ok<Int, Error>(it) } ?: Result.Err<Int, Error>(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) })
        this.remaining = when (val tryResult = (this.width.checkedSub(bufferLen)?.let { Result.Ok(it) } ?: Result.Err(InvalidLength))) { is Result.Ok<*, *> -> tryResult.okValue(); is Result.Err<*, *> -> return Result.Err<Unit, Error>(tryResult.errValue()) }
        return Result.Ok<Unit, Error>(Unit)
    }

    public companion object {
        /**
         * Create a new linewrapper.
         */
        public fun new(width: Int, ending: LineEnding): Result<LineWrapper, Error> {
            if (width < MIN_LINE_WIDTH) {
                return Result.Err<LineWrapper, Error>(InvalidLength)
            }
            return Result.Ok<LineWrapper, Error>(LineWrapper(remaining = width, width = width, ending = ending))
        }
    }
}
