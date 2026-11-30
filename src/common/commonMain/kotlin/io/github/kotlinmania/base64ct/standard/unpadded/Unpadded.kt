// port-lint: tests tests/standard.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.base64ct.standard.unpadded

import io.github.kotlinmania.base64ct.common.TestVector
import io.github.kotlinmania.rustlang.core.error.Error
import io.github.kotlinmania.rustlang.core.result.Result

// Standard Base64 *without* padding

public val TEST_VECTORS: List<TestVector> = listOf(TestVector(raw = "".encodeToByteArray(), b64 = ""), TestVector(raw = "\u0000".encodeToByteArray(), b64 = "AA"), TestVector(raw = "***".encodeToByteArray(), b64 = "Kioq"), TestVector(raw = "\u0001\u0002\u0003\u0004".encodeToByteArray(), b64 = "AQIDBA"), TestVector(raw = "­­­­­".encodeToByteArray(), b64 = "ra2tra0"), TestVector(raw = "ÿïþÿïþ".encodeToByteArray(), b64 = "/+/+/+/+"), TestVector(raw = "ÿÿÿÿÿ".encodeToByteArray(), b64 = "//////8"), TestVector(raw = "@Á?½\u0005Lr*£Âò\u0011sÀiêI}5)kÌ\$eöùÐA\u0008{×©".encodeToByteArray(), b64 = "QME/vQVMciqjwvIRc8Bp6kl9NSlrzCRl9vnQQQh716k"), TestVector(raw = "\u0000\u0010\u0010Q 0ÓA\u0014QUaq×\u0018£Y§¢«²Û¯Ã\u001c³ûð\u0000".encodeToByteArray(), b64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz+/AA"))

public class StandardTests {
    @kotlin.test.Test
    public fun rejectTrailingWhitespace() {
        val input = "EA2zjEJAQWeXkj6FQw/duYZxBGZfn0FZxjbEEEVvpuY\n"
        val buf = UByteArray(1024) { 0u.toUByte() }
        check((Base64Unpadded.decode(input, buf)).rustEquals(Result.Err(Error.InvalidEncoding)))
    }

    @kotlin.test.Test
    public fun unpaddedRejectTrailingEquals() {
        val input = "EA2zjEJAQWeXkj6FQw/duYZxBGZfn0FZxjbEEEVvpuY="
        val buf = UByteArray(1024) { 0u.toUByte() }
        check((Base64Unpadded.decode(input, buf)).rustEquals(Result.Err(Error.InvalidEncoding)))
    }

    @kotlin.test.Test
    public fun rejectNonCanonicalEncoding() {
        val input = "Mi"
        val buf = UByteArray(8) { 0u.toUByte() }
        check((Base64Unpadded.decode(input, buf)).rustEquals(Result.Err(Error.InvalidEncoding)))
    }
}
