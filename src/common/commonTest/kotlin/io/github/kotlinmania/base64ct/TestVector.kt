package io.github.kotlinmania.base64ct

import io.github.kotlinmania.base64ct.encoding.Encoding
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

internal class TestVector(
    val raw: ByteArray,
    val b64: String,
)

internal fun hex(value: String): ByteArray {
    require(value.length % 2 == 0) { "hex string length must be even" }
    return ByteArray(value.length / 2) { index ->
        value.substring(index * 2, index * 2 + 2).toInt(16).toByte()
    }
}

internal fun vectors(vararg encoded: String): List<TestVector> {
    val raw =
        listOf(
            "",
            "00",
            "2a2a2a",
            "01020304",
            "adadadadad",
            "ffeffeffeffe",
            "ffffffffff",
            "40c13fbd054c722aa3c2f21173c069ea497d35296bcc2465f6f9d041087bd7a9",
            "00108310518720928b30d38f41149351559761969b71d79f8218a39259a7a29aabb2dbafc31cb3fbf000",
        )
    require(encoded.size == raw.size)
    return raw.indices.map { TestVector(hex(raw[it]), encoded[it]) }
}

internal fun encodeTestVectors(encoding: Encoding, testVectors: List<TestVector>) {
    val buf = ByteArray(1024)
    for (vector in testVectors) {
        val out = encoding.encode(vector.raw, buf).unwrap()
        assertEquals(vector.b64.length, encoding.encodedLen(vector.raw))
        assertEquals(vector.b64, out)
        assertEquals(vector.b64, encoding.encodeString(vector.raw))
    }
}

internal fun decodeTestVectors(encoding: Encoding, testVectors: List<TestVector>) {
    val buf = ByteArray(1024)
    for (vector in testVectors) {
        val out = encoding.decode(vector.b64, buf).unwrap()
        assertContentEquals(vector.raw, out.toByteArray())

        val inPlaceBuf = vector.b64.encodeToByteArray()
        val inPlaceOut = encoding.decodeInPlace(inPlaceBuf).unwrap()
        assertContentEquals(vector.raw, inPlaceOut.toByteArray())

        val vecOut = encoding.decodeVec(vector.b64).unwrap()
        assertContentEquals(vector.raw, vecOut)
    }
}

internal fun encodeAndDecodeVariousLengths(encoding: Encoding) {
    val data = ByteArray(64) { 'X'.code.toByte() }
    val inbuf = ByteArray(1024)
    val outbuf = ByteArray(1024)

    for (i in data.indices) {
        val slice = data.copyOf(i)
        val encoded = encoding.encode(slice, inbuf).unwrap()

        val decoded = encoding.decode(encoded, outbuf).unwrap()
        assertContentEquals(slice, decoded.toByteArray())

        val elen = encoding.encode(slice, inbuf).unwrap().length
        val inPlaceSlice = inbuf.copyOfRange(0, elen)
        val inPlaceDecoded = encoding.decodeInPlace(inPlaceSlice).unwrap()
        assertContentEquals(slice, inPlaceDecoded.toByteArray())

        val encodedStr = encoding.encodeString(slice)
        val decodedVec = encoding.decodeVec(encodedStr).unwrap()
        assertContentEquals(slice, decodedVec)
    }
}
