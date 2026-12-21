package com.imsx3d.classy.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetUpdaterWiringTest {
    @Test
    fun `refresh receiver list contains all registered widget variants`() {
        val receivers = WidgetUpdater.remoteViewsReceiverClasses
        val expected = ALL_WIDGET_VARIANTS.map { it.receiverClass }

        assertEquals("广播清单与已登记变体数量必须一致", expected.size, receivers.size)
        expected.forEach { receiver ->
            assertTrue("missing ${receiver.simpleName}", receiver in receivers)
        }
        assertEquals(setOf(TodaySmallWidgetReceiver::class.java, TodayWidgetReceiver::class.java,
            TwoDayWidgetReceiver::class.java), receivers.toSet())
    }
}
