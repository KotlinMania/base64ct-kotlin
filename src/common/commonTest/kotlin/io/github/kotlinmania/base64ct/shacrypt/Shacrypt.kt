// port-lint: tests tests/shacrypt.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.base64ct.shacrypt

import io.github.kotlinmania.base64ct.common.TestVector
import io.github.kotlinmania.rustlang.core.error.Error
import io.github.kotlinmania.rustlang.core.result.Result

// `crypt(3)` Base64 tests

public val TEST_VECTORS: List<TestVector> = listOf(TestVector(raw = "".encodeToByteArray(), b64 = ""), TestVector(raw = "U".encodeToByteArray(), b64 = "J/"), TestVector(raw = "Uª".encodeToByteArray(), b64 = "Jd8"), TestVector(raw = "UªU".encodeToByteArray(), b64 = "JdOJ"), TestVector(raw = "UªUª".encodeToByteArray(), b64 = "JdOJe0"), TestVector(raw = "UªUªU".encodeToByteArray(), b64 = "JdOJeK3"), TestVector(raw = "UªUªUª".encodeToByteArray(), b64 = "JdOJeKZe"), TestVector(raw = "UªU¯".encodeToByteArray(), b64 = "JdOJj0"), TestVector(raw = "UªUª_".encodeToByteArray(), b64 = "JdOJey3"), TestVector(raw = "\u0000".encodeToByteArray(), b64 = ".."), TestVector(raw = "***".encodeToByteArray(), b64 = "ecW8"), TestVector(raw = "\u0001\u0002\u0003\u0004".encodeToByteArray(), b64 = "/6k.2."), TestVector(raw = "­­­­­".encodeToByteArray(), b64 = "hqOfhq8"), TestVector(raw = "ÿïþÿïþ".encodeToByteArray(), b64 = "zzizzziz"), TestVector(raw = "ÿÿÿÿÿ".encodeToByteArray(), b64 = "zzzzzzD"), TestVector(raw = "@Á?½\u0005Lr*£Âò\u0011sÀiêI}5)kÌ\$eöùÐA\u0008{×©".encodeToByteArray(), b64 = ".3wDxK.Hmdmc09T2n/QOebITpYmOAHGNqbDo/VkSLb8"), TestVector(raw = "@ \u000cDa\u001cH¢,Lã<P\$MTe]X¦m\\ç}`(dihª®lë¾p,Ïþ\u000f\u0000".encodeToByteArray(), b64 = "./0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnyz.."))

public class ShacryptTests {
    @kotlin.test.Test
    public fun rejectTrailingWhitespace() {
        val input = "OKC9tOTKagohutGPa6/n4ij7LQjpxAPj7tlOOOf5z4i\n"
        val buf = UByteArray(1024) { 0u.toUByte() }
        check((Base64ShaCrypt.decode(input, buf)).rustEquals(Result.Err(Error.InvalidEncoding)))
    }

    @kotlin.test.Test
    public fun unpaddedRejectTrailingEquals() {
        val input = "OKC9tOTKagohutGPa6/n4ij7LQjpxAPj7tlOOOf5z4i="
        val buf = UByteArray(1024) { 0u.toUByte() }
        check((Base64ShaCrypt.decode(input, buf)).rustEquals(Result.Err(Error.InvalidEncoding)))
    }
}
