package com.imsx3d.classy.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetVariantInfoTest {

    @Test
    fun `only the three supported widgets are offered in picker order`() {
        assertEquals(listOf(TodaySmallWidgetReceiver::class.java, TodayWidgetReceiver::class.java,
            TwoDayWidgetReceiver::class.java), ALL_WIDGET_VARIANTS.map { it.receiverClass })
    }

    @Test
    fun `all entries carry a positive name resource id`() {
        ALL_WIDGET_VARIANTS.forEach { v ->
            assertTrue("displayNameRes must be non-zero for ${v.receiverClass.simpleName}", v.displayNameRes != 0)
        }
    }

    @Test
    fun `WidgetUpdater receiver list matches ALL_WIDGET_VARIANTS`() {
        val infoClasses = ALL_WIDGET_VARIANTS.map { it.receiverClass }.toSet()
        val updaterClasses = WidgetUpdater.remoteViewsReceiverClasses.toSet()
        assertEquals(infoClasses, updaterClasses)
    }
}
