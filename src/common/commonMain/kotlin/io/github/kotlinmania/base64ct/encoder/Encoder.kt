// port-lint: source encoder.rs
package io.github.kotlinmania.base64ct.encoder

import io.github.kotlinmania.base64ct.ByteSlice
import io.github.kotlinmania.base64ct.EncodeResult
import io.github.kotlinmania.base64ct.EncoderResult
import io.github.kotlinmania.base64ct.FinishResult
import io.github.kotlinmania.base64ct.MIN_LINE_WIDTH
import io.github.kotlinmania.base64ct.OperationResult
import io.github.kotlinmania.base64ct.ReadResult
import io.github.kotlinmania.base64ct.asSlice
import io.github.kotlinmania.base64ct.encoding.Encoding
import io.github.kotlinmania.base64ct.encoding.encodeSlice
import io.github.kotlinmania.base64ct.errors.Error
import io.github.kotlinmania.base64ct.lineending.LineEnding
import io.github.kotlinmania.base64ct.usizeCheckedAdd
import io.github.kotlinmania.base64ct.usizeCheckedMul
import io.github.kotlinmania.base64ct.usizeCheckedSub

// Buffered Base64 encoder.

/**
 * Stateful Base64 encoder with support for buffered, incremental encoding.
 *
 * The `E` type parameter can be any type which implements [Encoding] such as
 * `Base64` or `Base64Unpadded`.
 */
// generic by design: E selects the alphabet used for every incremental encoding operation.
public class Encoder<E : Encoding> private constructor(
    private val output: ByteSlice,
    private var cursor: Int,
    private val blockBuffer: BlockBuffer,
    private val lineWrapper: LineWrapper?,
    private val encoding: E,
) {
    private var finished: Boolean = false

    public companion object {
        /**
         * Create a new encoder which writes output to the given byte slice.
         *
         * Output constructed using this method is not line-wrapped.
         */
        public fun <E : Encoding> new(output: ByteArray, encoding: E): EncoderResult<E> {
            if (output.isEmpty()) {
                return EncoderResult.failure(Error.InvalidLength)
            }
            return EncoderResult.ok(
                Encoder(
                    output = output.asSlice(),
                    cursor = 0,
                    blockBuffer = BlockBuffer.default(),
                    lineWrapper = null,
                    encoding = encoding,
                ),
            )
        }

        /**
         * Create a new encoder which writes line-wrapped output to the given byte slice.
         *
         * Minimum allowed line width is `4`.
         */
        public fun <E : Encoding> newWrapped(
            output: ByteArray,
            width: Int,
            ending: LineEnding,
            encoding: E,
        ): EncoderResult<E> {
            if (output.isEmpty()) {
                return EncoderResult.failure(Error.InvalidLength)
            }
            val wrapper =
                LineWrapper.new(width, ending)
                    ?: return EncoderResult.failure(Error.InvalidLength)
            return EncoderResult.ok(
                Encoder(
                    output = output.asSlice(),
                    cursor = 0,
                    blockBuffer = BlockBuffer.default(),
                    lineWrapper = wrapper,
                    encoding = encoding,
                ),
            )
        }
    }

    /**
     * Encode the provided buffer as Base64, writing it to the output buffer.
     */
    public fun encode(input: ByteArray): OperationResult {
        val err = encodeInput(input.asSlice())
        return if (err != null) {
            OperationResult.failure(err)
        } else {
            OperationResult.ok()
        }
    }

    private fun encodeInput(source: ByteSlice): Error? {
        if (finished) {
            return Error.InvalidLength
        }
        var input = source

        if (!blockBuffer.isEmpty()) {
            input = processBuffer(input) ?: return Error.InvalidLength
        }

        while (input.isNotEmpty()) {
            val inBlocks = input.size / 3
            val outBlocks = remaining().size / 4
            var blocks = minOf(inBlocks, outBlocks)

            val wrapper = lineWrapper
            if (wrapper != null) {
                blocks = wrapper.wrapBlocks(blocks) ?: return Error.InvalidLength
            }

            if (blocks > 0) {
                val len = usizeCheckedMul(blocks, 3) ?: return Error.InvalidLength
                val inAligned = input.slice(0, len)
                input = input.slice(len)
                performEncode(inAligned) ?: return Error.InvalidLength
            }

            if (input.isNotEmpty()) {
                input = processBuffer(input) ?: return Error.InvalidLength
            }
        }

        return null
    }

    /**
     * Get the position inside of the output buffer where the write cursor is currently located.
     */
    public fun position(): Int = cursor

    /**
     * Finish encoding data, returning the resulting Base64 as a [String].
     */
    public fun finish(): EncodeResult {
        val finishedOut = finishWithRemaining()
        val encoded = finishedOut.value ?: return EncodeResult.failure(checkNotNull(finishedOut.error))
        return EncodeResult.ok(encoded.base64)
    }

    /**
     * Finish encoding data, returning the resulting Base64 as a [String]
     * along with the remaining space in the output buffer.
     */
    public fun finishWithRemaining(): FinishResult {
        if (finished) {
            return FinishResult.failure(Error.InvalidLength)
        }
        finished = true

        if (!blockBuffer.isEmpty()) {
            val bufferLen = blockBuffer.position
            val block = blockBuffer.bytes.asSlice().slice(0, bufferLen)
            performEncode(block) ?: return FinishResult.failure(Error.InvalidLength)
        }

        val base64Bytes = output.slice(0, cursor)
        val remainingSlice = output.slice(cursor)
        val text =
            try {
                base64Bytes.text()
            } catch (_: CharacterCodingException) {
                return FinishResult.failure(Error.InvalidEncoding)
            }
        return FinishResult.ok(EncodedOutput(text, remainingSlice))
    }

    /**
     * Borrow the remaining data in the buffer.
     */
    private fun remaining(): ByteSlice = output.slice(cursor)

    /**
     * Fill the block buffer with data, consuming and encoding it when full.
     */
    private fun processBuffer(input: ByteSlice): ByteSlice? {
        val rest = blockBuffer.fill(input) ?: return null
        if (blockBuffer.isFull()) {
            val block = blockBuffer.take()
            performEncode(block.asSlice()) ?: return null
        }
        return rest
    }

    /**
     * Perform Base64 encoding operation.
     */
    private fun performEncode(input: ByteSlice): Int? {
        val encoded = encoding.encodeSlice(input, remaining()) ?: return null
        var len = encoded.size

        val wrapper = lineWrapper
        if (wrapper != null) {
            len = wrapper.insertNewlines(output.slice(cursor), len) ?: return null
        }

        cursor = usizeCheckedAdd(cursor, len) ?: return null
        return len
    }

    /**
     * Write bytes into the incremental encoder (`std::io::Write::write`).
     */
    public fun write(buf: ByteArray): ReadResult {
        val err = encodeInput(buf.asSlice())
        return if (err != null) {
            ReadResult.failure(err)
        } else {
            ReadResult.ok(buf.size)
        }
    }

    /**
     * Flush incremental encoder state (`std::io::Write::flush`).
     */
    public fun flush(): OperationResult =
        if (finished) {
            OperationResult.failure(Error.InvalidLength)
        } else {
            OperationResult.ok()
        }
}

/**
 * Encoded Base64 text together with a writable [ByteSlice] view of unused output capacity.
 */
public class EncodedOutput internal constructor(
    public val base64: String,
    public val remaining: ByteSlice,
)

/**
 * Base64 encode buffer for a 1-block output.
 */
private class BlockBuffer {
    companion object {
        const val SIZE: Int = 3

        fun default(): BlockBuffer = BlockBuffer()
    }

    var bytes: ByteArray = ByteArray(SIZE)
        private set

    var position: Int = 0
        private set

    fun fill(input: ByteSlice): ByteSlice? {
        val remaining = usizeCheckedSub(SIZE, position) ?: return null
        val len = minOf(input.size, remaining)
        input.slice(0, len).copyTo(bytes.asSlice().slice(position))
        position = usizeCheckedAdd(position, len) ?: return null
        return input.slice(len)
    }

    fun take(): ByteArray {
        check(isFull()) { "expected block buffer to be full" }
        val result = bytes
        bytes = ByteArray(SIZE)
        position = 0
        return result
    }

    fun isEmpty(): Boolean = position == 0

    fun isFull(): Boolean = position == SIZE
}

/**
 * Helper for wrapping Base64 at a given line width.
 */
private class LineWrapper private constructor(
    private var remaining: Int,
    private val width: Int,
    private val ending: LineEnding,
) {
    companion object {
        fun new(width: Int, ending: LineEnding): LineWrapper? {
            if (width < MIN_LINE_WIDTH) {
                return null
            }
            return LineWrapper(remaining = width, width = width, ending = ending)
        }
    }

    fun wrapBlocks(blocks: Int): Int? {
        val blockBytes = usizeCheckedMul(blocks, 4) ?: return null
        return if (blockBytes >= remaining) {
            remaining / 4
        } else {
            blocks
        }
    }

    fun insertNewlines(output: ByteSlice, len: Int): Int? {
        if (len <= remaining) {
            remaining = usizeCheckedSub(remaining, len) ?: return null
            return len
        }

        val buffer = output.slice(remaining)
        val bufferLen = usizeCheckedSub(len, remaining) ?: return null

        check(bufferLen <= 4) { "buffer too long: $bufferLen" }

        val endingLen = ending.len()
        val bufferEnd = usizeCheckedAdd(bufferLen, endingLen) ?: return null
        if (bufferEnd >= buffer.size) {
            return null
        }

        for (i in (bufferLen - 1) downTo 0) {
            val shifted = usizeCheckedAdd(i, endingLen) ?: return null
            buffer[shifted] = buffer[i]
        }

        ending.asBytes().asSlice().copyTo(buffer)
        val newLen = usizeCheckedAdd(len, endingLen) ?: return null
        remaining = usizeCheckedSub(width, bufferLen) ?: return null
        return newLen
    }
}
