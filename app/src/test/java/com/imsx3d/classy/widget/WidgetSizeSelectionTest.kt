package com.imsx3d.classy.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSizeSelectionTest {


    @Test
    fun `single size entry is used as-is`() {
        assertEquals(80f to 60f, WidgetSizeCore.pickSizeDp(listOf(80f to 60f)))
    }


    @Test
    fun `no hint defaults to portrait entry for genuine orientation pairs`() {
        val picked = WidgetSizeCore.pickSizeDp(listOf(120f to 300f, 320f to 140f))
        assertEquals(120f to 300f, picked)
    }

    @Test
    fun `ties on width prefer smaller height with scroll fallback`() {
        assertEquals(200f to 100f, WidgetSizeCore.pickSizeDp(listOf(200f to 100f, 200f to 200f)))
    }

    @Test
    fun `non-positive entries are ignored`() {
        assertEquals(80f to 60f, WidgetSizeCore.pickSizeDp(listOf(0f to 0f, 80f to 60f, -5f to 10f)))
    }

    @Test
    fun `empty or all-invalid sizes yield null`() {
        assertEquals(null, WidgetSizeCore.pickSizeDp(emptyList()))
        assertEquals(null, WidgetSizeCore.pickSizeDp(listOf(0f to 0f)))
    }


    @Test
    fun `hint portrait picks portrait entry from genuine orientation pair`() {
        assertEquals(
            120f to 300f,
            WidgetSizeCore.pickSizeDp(listOf(120f to 300f, 320f to 140f), hint = 80f to 250f)
        )
    }

    @Test
    fun `hint landscape picks landscape entry`() {
        assertEquals(
            320f to 140f,
            WidgetSizeCore.pickSizeDp(listOf(120f to 300f, 320f to 140f), hint = 300f to 100f)
        )
    }

    @Test
    fun `mirror pair ignores hint and keeps smaller-height tie-break`() {
        assertEquals(
            200f to 100f,
            WidgetSizeCore.pickSizeDp(listOf(200f to 100f, 200f to 200f), hint = 200f to 100f)
        )
        assertEquals(
            201f to 100f,
            WidgetSizeCore.pickSizeDp(listOf(201f to 100f, 199f to 200f), hint = 199f to 200f)
        )
    }


    @Test
    fun `exact host hints follow resize and shrink with reordered repeated sizes`() {
        val square = 154f to 154f
        for (delta in -2..2) {
            val tall = (154f + delta) to 238f
            val sizes = listOf(square, tall)
            for (entries in listOf(sizes, sizes.reversed(), sizes + square, sizes.reversed() + tall)) {
                for (hint in listOf(square, tall, square)) {
                    assertEquals(hint, WidgetSizeCore.pickSizeDp(entries, hint))
                }
            }
        }
    }

    @Test
    fun `near widths keep shorter size without an exact valid hint`() {
        val square = 154f to 154f
        val tall = 156f to 238f
        val hints = listOf(null, 154f to 238f, 156f to 237f, 0f to 238f, 156f to -1f,
            Float.NaN to 238f, 156f to Float.POSITIVE_INFINITY)
        for (entries in listOf(listOf(tall, square), listOf(square, tall, tall))) {
            for (hint in hints) {
                assertEquals(square, WidgetSizeCore.pickSizeDp(entries, hint))
            }
        }
    }

    @Test
    fun `exact landscape resize differs from mixed orientation fallback`() {
        val short = 240f to 100f
        val tall = 242f to 154f
        assertEquals(tall, WidgetSizeCore.pickSizeDp(listOf(short, tall), tall))
        val portrait = 239f to 300f
        assertEquals(short, WidgetSizeCore.pickSizeDp(listOf(portrait, short, portrait), portrait))
    }

    @Test
    fun `more than two entries picks best for hint not blind top-2`() {
        val sizes = listOf(120f to 300f, 100f to 220f, 320f to 140f, 240f to 110f)
        assertEquals(100f to 220f, WidgetSizeCore.pickSizeDp(sizes, hint = 80f to 250f))
        assertEquals(320f to 140f, WidgetSizeCore.pickSizeDp(sizes, hint = 300f to 100f))
    }

    @Test
    fun `more than two entries without hint defaults to portrait-ish entry`() {
        val sizes = listOf(120f to 300f, 100f to 220f, 320f to 140f)
        val picked = WidgetSizeCore.pickSizeDp(sizes)
        assertTrue(
            "无 hint 时须取竖态 (h>=w) 份, 实取 $picked",
            picked!!.second >= picked.first
        )
    }


    @Test
    fun `fallback uses min width with min height not max height`() {
        val fb = WidgetSizeCore.fallbackSizeDp(minW = 80, minH = 60, maxW = 320, maxH = 580)
        assertEquals(80 to 60, fb)
    }

    @Test
    fun `fallback clamps non-positive inputs to safe defaults`() {
        assertEquals(250 to 100, WidgetSizeCore.fallbackSizeDp(minW = 0, minH = 0, maxW = 0, maxH = 0))
    }

    @Test
    fun `fallback uses max bounds only when min bounds are absent`() {
        assertEquals(320 to 580, WidgetSizeCore.fallbackSizeDp(minW = 0, minH = 0, maxW = 320, maxH = 580))
    }
}
