package io.github.kotlinmania.base64ct.common

private const val IMPL_TESTS_TEMPLATE: String = "import base64ct.{ Encoding, Error }; fun encodeTestVectors() { val var buf = [0u8; 1024]; forLoop vector input TestVectors { val out = <\$encoding>.encode(vector.raw, buf).unwrap(); assertEq(<\$encoding>.encodedLen(vector.raw), vector.b64.len()); assertEq(vector.b64, out[..]); { val out = <\$encoding>.encodeString(vector.raw); assertEq(vector.b64, out[..]); } } } fun decodeTestVectors() { val var buf = [0u8; 1024]; forLoop vector input TestVectors { val out = <\$encoding>.decode(vector.b64, buf).unwrap(); assertEq(vector.raw, out[..]); val n = vector.b64.len(); buf[.. n].copyFromSlice(vector.b64.asBytes()); val out = <\$encoding>.decodeInPlace(buf[.. n]).unwrap(); assertEq(vector.raw, out); { val out = <\$encoding>.decodeVec(vector.b64).unwrap(); assertEq(vector.raw, out[..]); } } } fun encodeAndDecodeVariousLengths() { val data = [b'X'; 64]; val var inbuf = [0u8; 1024]; val var outbuf = [0u8; 1024]; forLoop i input 0 .. data.len() { val encoded = <\$encoding>.encode(data[.. i], inbuf).unwrap(); val decoded = <\$encoding>.decode(encoded, outbuf).unwrap(); assertEq(decoded, data[.. i]); val elen = <\$encoding>.encode(data[.. i], inbuf).unwrap().len(); val buf = inbuf[.. elen]; val decoded = <\$encoding>.decodeInPlace(buf).unwrap(); assertEq(decoded, data[.. i]); { val encoded = <\$encoding>.encodeString(data[.. i]); val decoded = <\$encoding>.decodeVec(encoded).unwrap(); assertEq(decoded, data[.. i]); } } }"

/**
 * Generate test suite for a particular Base64 flavor
 */

public fun implTests(encoding: String = ""): String =
    IMPL_TESTS_TEMPLATE.replace("\$encoding", encoding)
