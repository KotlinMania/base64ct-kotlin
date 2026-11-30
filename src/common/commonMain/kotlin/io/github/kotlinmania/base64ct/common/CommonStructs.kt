package io.github.kotlinmania.base64ct.common

/**
 * Base64 test vector
 */
public open class TestVector(
    public var raw: List<UByte>,
    public var b64: String,
) {
    public companion object
}
