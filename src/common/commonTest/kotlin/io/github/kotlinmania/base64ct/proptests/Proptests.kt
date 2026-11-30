// port-lint: tests tests/proptests.rs
package io.github.kotlinmania.base64ct.proptests

// Equivalence tests between `base64` crate and `base64ct`.

/**
 * Incremental Base64 decoder.
 */
public typealias Decoder = Decoder<Base64ct>

/**
 * Incremental Base64 encoder.
 */
public typealias Encoder = Encoder<Base64ct>
