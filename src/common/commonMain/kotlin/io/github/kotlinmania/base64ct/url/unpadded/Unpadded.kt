// port-lint: tests tests/url.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.base64ct.url.unpadded

import io.github.kotlinmania.base64ct.common.TestVector
import io.github.kotlinmania.rustlang.core.error.Error
import io.github.kotlinmania.rustlang.core.result.Result

// URL-safe Base64 *without* padding

public val TEST_VECTORS: List<TestVector> = listOf(TestVector(raw = "".encodeToByteArray(), b64 = ""), TestVector(raw = "\u0000".encodeToByteArray(), b64 = "AA"), TestVector(raw = "***".encodeToByteArray(), b64 = "Kioq"), TestVector(raw = "\u0001\u0002\u0003\u0004".encodeToByteArray(), b64 = "AQIDBA"), TestVector(raw = "­­­­­".encodeToByteArray(), b64 = "ra2tra0"), TestVector(raw = "ÿïþÿïþ".encodeToByteArray(), b64 = "_-_-_-_-"), TestVector(raw = "ÿÿÿÿÿ".encodeToByteArray(), b64 = "______8"), TestVector(raw = "@Á?½\u0005Lr*£Âò\u0011sÀiêI}5)kÌ\$eöùÐA\u0008{×©".encodeToByteArray(), b64 = "QME_vQVMciqjwvIRc8Bp6kl9NSlrzCRl9vnQQQh716k"), TestVector(raw = "\u0000\u0010\u0010Q 0ÓA\u0014QUaq×\u0018£Y§¢«²Û¯Ã\u001c³ûð\u0000".encodeToByteArray(), b64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_AA"))

public class UrlTests {
    @kotlin.test.Test
    public fun rejectTrailingWhitespace() {
        val input = "QME/vQVMciqjwvIRc8Bp6kl9NSlrzCRl9vnQQQh716k\n"
        val buf = UByteArray(1024) { 0u.toUByte() }
        check((Base64UrlUnpadded.decode(input, buf)).rustEquals(Result.Err(Error.InvalidEncoding)))
    }

    @kotlin.test.Test
    public fun unpaddedRejectTrailingEquals() {
        val input = "QME_vQVMciqjwvIRc8Bp6kl9NSlrzCRl9vnQQQh716k="
        val buf = UByteArray(1024) { 0u.toUByte() }
        check((Base64UrlUnpadded.decode(input, buf)).rustEquals(Result.Err(Error.InvalidEncoding)))
    }
}
