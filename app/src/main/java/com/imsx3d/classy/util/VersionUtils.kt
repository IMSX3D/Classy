package com.imsx3d.classy.util

import java.math.BigInteger

object VersionUtils {
    private fun parts(version: String): List<BigInteger> =
        Regex("\\d+").findAll(version.substringBefore('-').substringBefore('+')).map { it.value.toBigInteger() }.toList()
            .ifEmpty { listOf(BigInteger.ZERO) }

    fun compare(left: String, right: String): Int {
        val a = parts(left)
        val b = parts(right)
        for (i in 0 until maxOf(a.size, b.size)) {
            val diff = (a.getOrElse(i) { BigInteger.ZERO }).compareTo(b.getOrElse(i) { BigInteger.ZERO })
            if (diff != 0) return diff
        }
        val x = previewNumber(left)
        val y = previewNumber(right)
        return when {
            x == null -> if (y == null) 0 else 1
            y == null -> -1
            else -> x.compareTo(y)
        }
    }

    private fun previewNumber(version: String): BigInteger? {
        val suffix = version.substringBefore('+').substringAfter("-preview.", "")
        return suffix.substringBefore('-').toBigIntegerOrNull()
    }
}
