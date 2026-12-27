package com.imsx3d.classy.widget

import android.content.Intent
import android.graphics.Color
import android.os.Parcel
import androidx.compose.ui.graphics.toArgb
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.util.AppPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseRowRenderingTest {
    @Test
    fun adapterKeepsIdentityUntilScopeOrPaletteChanges() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val theme = AppPrefs.getThemeKey(context)
        val light = resolveSchemePublic(context, theme, false)
        val dark = resolveSchemePublic(context, theme, true)
        val left = CourseRowWidgetService.CourseRowFactory.SCOPE_LEFT
        val right = CourseRowWidgetService.CourseRowFactory.SCOPE_RIGHT
        val date = java.time.LocalDate.of(2026, 12, 31)
        val adapter = courseRowAdapterIntent(context, 42, left, light, date)

        assertTrue(adapter.filterEquals(courseRowAdapterIntent(context, 42, left, light, date)))
        assertFalse(adapter.filterEquals(courseRowAdapterIntent(context, 42, right, light, date)))
        assertFalse(adapter.filterEquals(courseRowAdapterIntent(context, 43, left, light, date)))
        assertFalse(adapter.filterEquals(courseRowAdapterIntent(context, 42, left, dark, date)))

        assertFalse(adapter.filterEquals(courseRowAdapterIntent(context, 42, left, light, date.plusDays(1))))

        val wire = Parcel.obtain()
        try {
            adapter.writeToParcel(wire, 0)
            wire.setDataPosition(0)
            val rebound = Intent.CREATOR.createFromParcel(wire)
            assertTrue(adapter.filterEquals(rebound))
            assertEquals(CourseRowPalette.from(light), CourseRowPalette.read(rebound))
        } finally {
            wire.recycle()
        }
    }

    @Test
    fun todayAdapterIdentityChangesForCompletionCountAndRevealButNotOrdinaryRefresh() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val scheme = resolveSchemePublic(context, AppPrefs.getThemeKey(context), false)
        val date = java.time.LocalDate.of(2026, 12, 31)
        fun resized(height: Int) = courseRowAdapterIntent(context, -37,
            CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY, scheme, date, 123, 0,
            viewportSize = 350 to height)
        assertTrue(resized(210).filterEquals(resized(210)))
        assertFalse(resized(460).filterEquals(resized(210)))
        val initial = courseRowAdapterIntent(context, -37,
            CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY, scheme, date, 123, 0)
        assertTrue(initial.filterEquals(courseRowAdapterIntent(context, -37,
            CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY, scheme, date, 123, 0)))
        assertFalse(initial.filterEquals(courseRowAdapterIntent(context, -37,
            CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY, scheme, date, 123, 1)))
        CompletedWidgetCourses.toggle(context, -37, date)
        try {
            assertFalse(initial.filterEquals(courseRowAdapterIntent(context, -37,
                CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY, scheme, date, 123, 0)))
        } finally {
            CompletedWidgetCourses.remove(context, -37)
        }
    }

    @Test fun smallCardLimitsSpaceBetweenLessonsAndKeepsBothEndsReachable() {
        val rows = listOf(187, 144, 144, 144, 144)
        val edges = smallCourseEdges(552, rows, 3f)
        assertEquals(listOf(18, 9), smallCourseGaps(edges, rows, 3f))
        assertEquals(rows.take(3).sum() + edges.first, edges.height)
        assertEquals(rows.takeLast(3).sum() + edges.last, edges.height)
        assertEquals(576, smallCourseEdges(576, List(5) { 144 }, 3f).height)
        val regular = List(5) { 144 }
        assertEquals(listOf(9, 9), smallCourseGaps(smallCourseEdges(306, regular, 3f), regular, 3f))
    }

    @Test fun courseWidgetCornerCaps() {
        assertEquals(16f, CourseWidget.NEAREST.maxRadiusDp, 0f)
        assertEquals(24f, CourseWidget.TODAY.maxRadiusDp, 0f)
        assertEquals(28f, CourseWidget.TWO_DAY.maxRadiusDp, 0f)
    }


    @Test fun cornerStepUsesLogicalSizeBeforePixelRounding() {
        for ((side, density, radius) in listOf(Triple(60, 2.9375f, 20), Triple(84, 2.8125f, 28))) {
            for (portrait in listOf(false, true)) {
                val w = if (portrait) side else 180
                val h = if (portrait) 180 else side
                fun shell(cap: Int) = courseRowShellBitmap(w, h, cap.toFloat(), Color.WHITE, density)
                val card = shell(28)
                val expected = shell(radius)
                val smaller = shell(radius - 4)
                try {
                    assertTrue(card.sameAs(expected))
                    assertFalse(card.sameAs(smaller))
                } finally {
                    card.recycle()
                    expected.recycle()
                    smaller.recycle()
                }
            }
        }
    }

    @Test fun continuousCornersAdaptToShortCardsAndPreserveAllFourEdges() {
        for ((w, h, limit) in listOf(Triple(344, 204, 28), Triple(154, 154, 28),
            Triple(300, 174, 28), Triple(180, 60, 20))) {
            val surface = 0x80335577.toInt()
            val card = courseRowShellBitmap(w, h, 28f, surface, 3f)
            val fitted = courseRowShellBitmap(w, h, limit.toFloat(), surface, 3f)
            try {
                assertEquals(w * 3, card.width)
                assertEquals(h * 3, card.height)
                assertTrue(card.sameAs(fitted))
                for (x in listOf(0, card.width - 1)) for (y in listOf(0, card.height - 1)) {
                    assertEquals(0, Color.alpha(card.getPixel(x, y)))
                    assertEquals(128, Color.alpha(card.getPixel(x, card.height / 2)))
                    assertEquals(128, Color.alpha(card.getPixel(card.width / 2, y)))
                }
            } finally {
                fitted.recycle()
                card.recycle()
            }
        }
    }

    @Test
    fun shellBakesTheThemeSurfaceAndKeepsItsCornersTransparent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val theme = AppPrefs.getThemeKey(context)
        for (dark in listOf(false, true)) {
            val surface = resolveSchemePublic(context, theme, dark).bg.toArgb()
            val shell = courseRowShellBitmap(156, 296, 28f, surface)
            try {
                assertEquals(surface, shell.getPixel(78, 148))
                assertEquals(0, Color.alpha(shell.getPixel(0, 0)))
                assertEquals(0, Color.alpha(shell.getPixel(155, 295)))
            } finally {
                shell.recycle()
            }
        }
    }
}
