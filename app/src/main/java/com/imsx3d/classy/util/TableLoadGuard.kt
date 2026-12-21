package com.imsx3d.classy.util

object TableLoadGuard {
    fun accepts(selectedTableId: Long?, resultTableId: Long, resultGeneration: Long, latestGeneration: Long): Boolean =
        selectedTableId == resultTableId && resultGeneration == latestGeneration
}
