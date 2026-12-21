package com.imsx3d.classy.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinWidgetRoutingTest {

    private fun shortNames(): Set<String> =
        ALL_WIDGET_VARIANTS.map { it.receiverClass.simpleName.lowercase() }.toSet()

    @Test
    fun `every widget variant is routable by simple name and short key`() {
        assertEquals(3, shortNames().size)
        for (variant in ALL_WIDGET_VARIANTS) {
            val cls = variant.receiverClass
            assertEquals(cls, PinWidgetRouting.resolveClass(cls.simpleName.lowercase()))
            val shortKey = cls.simpleName
                .removeSuffix("Receiver").removeSuffix("Provider")
                .removeSuffix("Small").replace("Widget", "").lowercase()
            assertEquals("short key=$shortKey", cls, PinWidgetRouting.resolveClass(shortKey))
        }
    }

    @Test
    fun `routed classes match ALL_WIDGET_VARIANTS 1 to 1`() {
        val routed = shortNames()
            .map { PinWidgetRouting.resolveClass(it) }
            .toSet()
        val expected = ALL_WIDGET_VARIANTS.map { it.receiverClass }.toSet()
        assertEquals(expected, routed)
    }

    @Test
    fun `unknown empty or null type falls back to today`() {
        assertEquals(TodayWidgetReceiver::class.java,
            PinWidgetRouting.resolveClass("garbage-unknown-type"))
        assertEquals(TodayWidgetReceiver::class.java, PinWidgetRouting.resolveClass(""))
        assertEquals(TodayWidgetReceiver::class.java, PinWidgetRouting.resolveClass(null))
        // trim + 大小写不敏感
        assertEquals(TodayWidgetReceiver::class.java, PinWidgetRouting.resolveClass("  TODAY "))
    }

    @Test
    fun `legacy handwritten keys keep resolving`() {
        assertEquals(TodayWidgetReceiver::class.java, PinWidgetRouting.resolveClass("today"))
        assertEquals(TwoDayWidgetReceiver::class.java, PinWidgetRouting.resolveClass("twoday"))
    }

    @Test
    fun `routing table holds both key families`() {
        assertTrue("routing table unexpectedly small: ${PinWidgetRouting.routableTypes().size}",
            PinWidgetRouting.routableTypes().size >= 3)
        ALL_WIDGET_VARIANTS.forEach { variant ->
            assertTrue(
                "${variant.receiverClass.simpleName} 的 simpleName key 不在路由表里",
                variant.receiverClass.simpleName.lowercase() in PinWidgetRouting.routableTypes()
            )
        }
    }
}
