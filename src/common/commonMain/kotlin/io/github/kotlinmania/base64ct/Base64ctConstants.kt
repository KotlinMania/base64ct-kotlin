package io.github.kotlinmania.base64ct

import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.checkedMul
import io.github.kotlinmania.rustlang.core.num.checkedSub

/**
 * Pure Kotlin Multiplatform port of RustCrypto `base64ct` (RFC 4648).
 *
 * Implemented using integer arithmetic alone without lookup tables or
 * data-dependent branches, providing portable best-effort constant-time
 * operation with respect to input data.
 *
 * Minimum supported line width for wrapped Base64 encoding and decoding.
 */
public const val MIN_LINE_WIDTH: Int = 4

internal fun usizeCheckedAdd(lhs: Int, rhs: Int): Int? =
    if (lhs < 0 || rhs < 0) {
        null
    } else {
        lhs.checkedAdd(rhs)
    }

internal fun usizeCheckedSub(lhs: Int, rhs: Int): Int? =
    if (lhs < 0 || rhs < 0 || lhs < rhs) {
        null
    } else {
        lhs.checkedSub(rhs)
    }

internal fun usizeCheckedMul(lhs: Int, rhs: Int): Int? =
    if (lhs < 0 || rhs < 0) {
        null
    } else {
        lhs.checkedMul(rhs)
    }

internal fun usizeSaturatingSub(lhs: Int, rhs: Int): Int =
    if (lhs <= rhs) {
        0
    } else {
        lhs - rhs
    }

internal fun usizeDivCeil(lhs: Int, rhs: Int): Int {
    require(rhs > 0) { "divisor must be positive" }
    return if (lhs <= 0) {
        0
    } else {
        1 + (lhs - 1) / rhs
    }
}
