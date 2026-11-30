// port-lint: tests tests/crypt.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.base64ct.crypt

import io.github.kotlinmania.base64ct.common.TestVector
import io.github.kotlinmania.rustlang.core.error.Error
import io.github.kotlinmania.rustlang.core.result.Result

// `crypt(3)` Base64 tests

public val TEST_VECTORS: List<TestVector> = listOf(TestVector(raw = "".encodeToByteArray(), b64 = ""), TestVector(raw = "\u0000".encodeToByteArray(), b64 = ".."), TestVector(raw = "***".encodeToByteArray(), b64 = "8Wce"), TestVector(raw = "\u0001\u0002\u0003\u0004".encodeToByteArray(), b64 = ".E61/."), TestVector(raw = "­­­­­".encodeToByteArray(), b64 = "fOqhfOo"), TestVector(raw = "ÿïþÿïþ".encodeToByteArray(), b64 = "zyzyzyzy"), TestVector(raw = "ÿÿÿÿÿ".encodeToByteArray(), b64 = "zzzzzzw"), TestVector(raw = "@Á?½\u0005Lr*£Âò\u0011sÀiêI}5)kÌ\$eöùÐA\u0008{×©".encodeToByteArray(), b64 = "EA2zjEJAQWeXkj6FQw/duYZxBGZfn0FZxjbEEEVvpuY"), TestVector(raw = "\u0000\u0010\u0010Q 0ÓA\u0014QUaq×\u0018£Y§¢«²Û¯Ã\u001c³ûð\u0000".encodeToByteArray(), b64 = "./0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnyz.."))

public class CryptTests {
    @kotlin.test.Test
    public fun rejectTrailingWhitespace() {
        val input = "OKC9tOTKagohutGPa6/n4ij7LQjpxAPj7tlOOOf5z4i\n"
        val buf = UByteArray(1024) { 0u.toUByte() }
        check((Base64Crypt.decode(input, buf)).rustEquals(Result.Err(Error.InvalidEncoding)))
    }

    @kotlin.test.Test
    public fun unpaddedRejectTrailingEquals() {
        val input = "OKC9tOTKagohutGPa6/n4ij7LQjpxAPj7tlOOOf5z4i="
        val buf = UByteArray(1024) { 0u.toUByte() }
        check((Base64Crypt.decode(input, buf)).rustEquals(Result.Err(Error.InvalidEncoding)))
    }
}
