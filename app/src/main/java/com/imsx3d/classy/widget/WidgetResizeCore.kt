package com.imsx3d.classy.widget

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

object WidgetResizeCore {

    private val gens = ConcurrentHashMap<Int, AtomicLong>()

    fun bump(id: Int): Long = counter(id).incrementAndGet()

    fun current(id: Int): Long = counter(id).get()

    fun isStale(id: Int, expectedGen: Long): Boolean = current(id) != expectedGen

    fun remove(id: Int) {
        gens.remove(id)
    }

    private fun counter(id: Int) = gens.computeIfAbsent(id) { AtomicLong(0) }
}
