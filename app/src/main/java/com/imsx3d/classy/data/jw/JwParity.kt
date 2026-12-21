package com.imsx3d.classy.data.jw

object JwParity {

    fun adjustedRange(startWeek: Int, endWeek: Int, parity: Int): Pair<Int, Int> {
        if (parity != 1 && parity != 2) return startWeek to endWeek
        val start = when (parity) {
            1 -> if (startWeek % 2 == 0) startWeek + 1 else startWeek
            else -> if (startWeek % 2 != 0) startWeek + 1 else startWeek
        }
        return start to maxOf(endWeek, start)
    }
}
