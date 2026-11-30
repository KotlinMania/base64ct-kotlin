package io.github.kotlinmania.base64ct

// # Usage
//
// ## Allocating (enable `alloc` crate feature)
//
// ```kotlin
// import alphabet.standard.Base64
//
// val bytes = "example bytestring!".encodeToByteArray()
// val encoded = Base64.encodeString(bytes)
// check(encoded == "ZXhhbXBsZSBieXRlc3RyaW5nIQ==")
// val decoded = Base64.decodeVec(encoded).unwrap()
// check(decoded == bytes)
// ```
//
// ## Heapless `noStd` usage
//
// ```kotlin
// @file:OptIn(ExperimentalUnsignedTypes.cls)
//
// import alphabet.standard.Base64
//
// public fun doctestEntry() {
//     val BUF_SIZE: Int = 128
//     val bytes = "example bytestring!".encodeToByteArray()
//     check(Base64.encodedLen(bytes) <= BUF_SIZE)
//     var encBuf = UByteArray((BUF_SIZE).toInt()) { 0u.toUByte() }
//     val encoded = Base64.encode(bytes, encBuf).unwrap()
//     check(encoded == "ZXhhbXBsZSBieXRlc3RyaW5nIQ==")
//     var decBuf = UByteArray((BUF_SIZE).toInt()) { 0u.toUByte() }
//     val decoded = Base64.decode(encoded, decBuf).unwrap()
//     check(decoded == bytes)
// }
// ```
//
// # Implementation
//
// Implemented using integer arithmetic alone without any lookup tables or
// data-dependent branches, thereby providing portable "best effort"
// constant-time operation.
//
// Not constant-time with respect to message length (only data).
//
// Adapted from the following constant-time C++ implementation of Base64:
//
// <https://github.com/Sc00bz/ConstTimeEncoding/blob/master/base64.cpp>
//
// Copyright (c) 2014 Steve "Sc00bz" Thomas (steve at tobtu dot com).
// Derived code is dual licensed MIT + Apache 2 (with permission from Sc00bz).

