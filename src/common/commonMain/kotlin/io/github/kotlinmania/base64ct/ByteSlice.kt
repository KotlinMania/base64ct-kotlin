package io.github.kotlinmania.base64ct

/**
 * Bounded mutable view over a [ByteArray].
 *
 * Reads and writes through this slice reflect directly in the underlying backing array,
 * modeling borrowed Rust slices (`&[u8]` / `&mut [u8]`) across Kotlin and Swift Export.
 */
public class ByteSlice(
    private val buffer: ByteArray,
    private val offset: Int = 0,
    public val size: Int = buffer.size - offset,
) {
    init {
        require(offset >= 0 && size >= 0 && offset <= buffer.size - size) {
            "slice bounds (offset=$offset, size=$size) out of range for buffer size ${buffer.size}"
        }
    }

    public fun len(): Int = size

    public fun isEmpty(): Boolean = size == 0

    public fun isNotEmpty(): Boolean = size > 0

    public operator fun get(index: Int): Byte {
        require(index in 0 until size) { "index $index out of bounds for length $size" }
        return buffer[offset + index]
    }

    public operator fun set(index: Int, value: Byte) {
        require(index in 0 until size) { "index $index out of bounds for length $size" }
        buffer[offset + index] = value
    }

    public fun toByteArray(): ByteArray = buffer.copyOfRange(offset, offset + size)

    internal fun slice(start: Int, end: Int = size): ByteSlice {
        require(start >= 0 && end >= start && end <= size) {
            "subslice [$start, $end) out of bounds for length $size"
        }
        return ByteSlice(buffer, offset + start, end - start)
    }

    internal fun sliceOrNull(start: Int, end: Int = size): ByteSlice? =
        if (start < 0 || end < start || end > size) {
            null
        } else {
            ByteSlice(buffer, offset + start, end - start)
        }

    internal fun copyTo(destination: ByteSlice) {
        require(size <= destination.size) {
            "source length $size exceeds destination length ${destination.size}"
        }
        buffer.copyInto(destination.buffer, destination.offset, offset, offset + size)
    }

    internal fun text(): String = buffer.decodeToString(offset, offset + size, throwOnInvalidSequence = true)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ByteSlice) return false
        if (size != other.size) return false
        for (i in 0 until size) {
            if (buffer[offset + i] != other.buffer[other.offset + i]) return false
        }
        return true
    }

    override fun hashCode(): Int {
        var result = 1
        for (i in 0 until size) {
            result = 31 * result + buffer[offset + i]
        }
        return result
    }

    override fun toString(): String = toByteArray().contentToString()
}

internal fun ByteArray.asSlice(): ByteSlice = ByteSlice(this)

/**
 * Growable byte buffer modeling `alloc::vec::Vec<u8>` for incremental `decodeToEnd` and `readToEnd`
 * without exposing mutable Kotlin collection interfaces across ABI boundaries.
 */
public class ByteVec internal constructor(
    private var data: ByteArray,
    private var length: Int,
) {
    public constructor() : this(ByteArray(0), 0)

    public constructor(initialCapacity: Int) : this(
        ByteArray(
            if (initialCapacity >= 0) {
                initialCapacity
            } else {
                throw IllegalArgumentException("initialCapacity must be non-negative")
            },
        ),
        0,
    )

    public val size: Int
        get() = length

    public fun len(): Int = length

    public fun capacity(): Int = data.size

    public fun isEmpty(): Boolean = length == 0

    public fun isNotEmpty(): Boolean = length > 0

    public operator fun get(index: Int): Byte {
        if (index < 0 || index >= length) {
            throw IndexOutOfBoundsException("index $index out of bounds for length $length")
        }
        return data[index]
    }

    public operator fun set(index: Int, value: Byte) {
        if (index < 0 || index >= length) {
            throw IndexOutOfBoundsException("index $index out of bounds for length $length")
        }
        data[index] = value
    }

    public fun push(value: Byte) {
        ensureCapacity(length + 1)
        data[length] = value
        length += 1
    }

    public fun add(value: Byte) {
        push(value)
    }

    public fun reserve(additional: Int) {
        require(additional >= 0) { "additional capacity must be non-negative" }
        val minCapacity =
            usizeCheckedAdd(length, additional)
                ?: throw IllegalStateException("capacity overflow")
        ensureCapacity(minCapacity)
    }

    public fun extendZeroes(count: Int) {
        require(count >= 0) { "count must be non-negative" }
        if (count == 0) return
        val newLength =
            usizeCheckedAdd(length, count)
                ?: throw IllegalStateException("capacity overflow")
        ensureCapacity(newLength)
        data.fill(0, length, newLength)
        length = newLength
    }

    public fun truncate(newLen: Int) {
        if (newLen in 0 until length) {
            length = newLen
        }
    }

    public fun clear() {
        length = 0
    }

    internal fun tailSlice(start: Int): ByteSlice = ByteSlice(data, start, length - start)

    public fun toByteArray(): ByteArray = data.copyOf(length)

    public fun toList(): List<Byte> = data.copyOf(length).toList()

    private fun ensureCapacity(minCapacity: Int) {
        if (minCapacity <= data.size) return
        val doubled = if (data.isEmpty()) 16 else data.size.coerceAtMost(Int.MAX_VALUE / 2) * 2
        val newCapacity = maxOf(doubled, minCapacity)
        data = data.copyOf(newCapacity)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ByteVec) return false
        if (length != other.length) return false
        for (i in 0 until length) {
            if (data[i] != other.data[i]) return false
        }
        return true
    }

    override fun hashCode(): Int {
        var result = 1
        for (i in 0 until length) {
            result = 31 * result + data[i]
        }
        return result
    }

    override fun toString(): String = toByteArray().contentToString()

    public companion object {
        public fun new(): ByteVec = ByteVec()

        public fun withCapacity(capacity: Int): ByteVec = ByteVec(capacity)

        public fun fromBytes(bytes: ByteArray): ByteVec = ByteVec(bytes.copyOf(), bytes.size)
    }
}
