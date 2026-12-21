package com.imsx3d.classy.widget

import android.appwidget.AppWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetBindingCleanupWiringTest {

    private val cleanupBases: Set<Class<out AppWidgetProvider>> = setOf(
        TodayWidgetReceiver::class.java,
        TwoDayWidgetReceiver::class.java
    )

    private fun onDeletedOwner(clazz: Class<out AppWidgetProvider>): Class<*>? {
        var c: Class<*>? = clazz
        while (c != null && c != AppWidgetProvider::class.java) {
            c.declaredMethods.firstOrNull {
                it.name == "onDeleted" && it.parameterTypes.size == 2
            }?.let { return c }
            c = c.superclass
        }
        return null
    }

    @Test
    fun `every variant receiver overrides onDeleted outside the framework`() {
        for (variant in ALL_WIDGET_VARIANTS) {
            val owner = onDeletedOwner(variant.receiverClass)
            assertNotNull(
                "${variant.receiverClass.simpleName} inherits the framework no-op " +
                    "onDeleted — removing the widget would leave a stale binding (R7)",
                owner
            )
            assertTrue(
                "${variant.receiverClass.simpleName} overrides onDeleted in " +
                    "${owner?.simpleName}, which is not one of the known cleanup bases",
                onDeletedOwner(variant.receiverClass) in cleanupBases
            )
        }
    }

    @Test
    fun `each cleanup base declares its own onDeleted override`() {
        for (base in cleanupBases) {
            assertEquals(
                "${base.simpleName} must declare onDeleted directly",
                base,
                onDeletedOwner(base)
            )
        }
    }
}
