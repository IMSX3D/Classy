package com.imsx3d.classy.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.R
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.roundToInt

class WidgetCardGeometryTest {
    @Test fun narrowCompletedRowKeepsTheFullTimeRangeBesideALongRoom() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = instrumentation.targetContext
            val width = (126 * context.resources.displayMetrics.density).roundToInt()
            val row = RemoteViews(context.packageName, R.layout.widget_course_row_short).apply {
                setTextViewText(R.id.widget_row_name, "Biology")
                setTextViewText(R.id.widget_row_meta, "Science Building A101")
                setTextViewText(R.id.widget_row_time, "10:00-10:45")
            }.apply(context, FrameLayout(context))
            row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            row.layout(0, 0, width, row.measuredHeight)
            val time = row.findViewById<TextView>(R.id.widget_row_time)
            val bounds = android.graphics.Rect()
            time.getDrawingRect(bounds)
            (row as android.view.ViewGroup).offsetDescendantRectToMyCoords(time, bounds)
            assertTrue(bounds.left >= 0 && bounds.right <= width)
            assertTrue(time.width >= time.paint.measureText(time.text.toString()))
            assertEquals(0, time.layout.getEllipsisCount(0))
        }
    }

    @Test fun twoDayCompletedActionKeepsTomorrowViewportAndScrollPosition() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            for ((widthDp, heightDp) in listOf(160 to 230, 300 to 160)) {
                val context = instrumentation.targetContext
                val density = context.resources.displayMetrics.density
                val w = (widthDp * density).roundToInt()
                val h = (heightDp * density).roundToInt()
                val shell = RemoteViews(context.packageName, R.layout.widget_twoday_columns).apply {
                    setViewVisibility(R.id.twoday_header_row, View.GONE)
                    setTextViewText(R.id.twoday_left_title, "Today")
                    setTextViewText(R.id.twoday_right_title, "Tomorrow")
                    setViewVisibility(R.id.twoday_right_count, View.VISIBLE)
                    setTextViewText(R.id.twoday_right_count, "8")
                }
                val root = shell.apply(context, FrameLayout(context))
                fun layout() {
                    root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                    root.layout(0, 0, w, h)
                }
                val today = root.findViewById<ListView>(R.id.twoday_left_list)
                val tomorrow = root.findViewById<ListView>(R.id.twoday_right_list)
                val rightColumn = (tomorrow.parent as View).parent as View
                tomorrow.adapter = ArrayAdapter(context, android.R.layout.simple_list_item_1,
                    List(8) { "Course ${it + 1}" })
                layout()
                tomorrow.setSelectionFromTop(2, 0)
                layout()
                assertEquals(2, tomorrow.firstVisiblePosition)
                val tomorrowHeight = tomorrow.height
                val originalTop = tomorrow.getChildAt(0).top

                for (action in listOf("Show 2", "Hide 2")) {
                    RemoteViews(context.packageName, R.layout.widget_twoday_columns).apply {
                        setViewVisibility(R.id.twoday_left_heading, View.GONE)
                        setViewVisibility(R.id.twoday_left_completed, View.VISIBLE)
                        setTextViewText(R.id.twoday_left_completed, "Today\n$action")
                    }.reapply(context, root)
                    layout()

                    val toggle = root.findViewById<TextView>(R.id.twoday_left_completed)
                    val hit = root.findViewById<View>(R.id.twoday_left_hit)
                    val leftColumn = (today.parent as View).parent as View
                    assertEquals(hit, toggle.parent)
                    assertEquals(leftColumn, hit.parent)
                    assertEquals(0, hit.left)
                    assertEquals(leftColumn.width, hit.width)
                    assertTrue(hit.height >= (48 * density).roundToInt())
                    assertTrue(hit.bottom <= (today.parent as View).top)
                    assertTrue(toggle.left >= 0 && toggle.right <= hit.width && toggle.bottom <= hit.height)
                    assertTrue(leftColumn.right <= rightColumn.left || rightColumn.right <= leftColumn.left)
                    assertTrue(toggle.height >= (48 * density).roundToInt())
                    assertTrue(today.height >= (48 * density).roundToInt())
                    assertEquals(View.GONE, root.findViewById<View>(R.id.twoday_right_completed).visibility)
                    assertEquals("8", root.findViewById<TextView>(R.id.twoday_right_count).text.toString())
                    assertEquals(tomorrowHeight, tomorrow.height)
                    assertEquals(2, tomorrow.firstVisiblePosition)
                    assertEquals(originalTop, tomorrow.getChildAt(0).top)
                }
            }
        }
    }

    @Test fun cardsFillHostAndKeepPaintedCornersWithoutOutlineClipping() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = instrumentation.targetContext
            val density = context.resources.displayMetrics.density
            for (layout in listOf(R.layout.widget_course_list, R.layout.widget_twoday_columns)) {
                for ((width, height) in listOf(160 to 250, 300 to 140, 200 to 200)) {
                    for (color in listOf(Color.WHITE, Color.BLACK)) {
                        val views = RemoteViews(context.packageName, layout).apply {
                            setInt(R.id.widget_card_background, "setColorFilter", color)
                        }
                        val root = views.apply(context, FrameLayout(context))
                        assertFalse(root.clipToOutline)
                        val w = (width * density).roundToInt()
                        val h = (height * density).roundToInt()
                        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                        root.layout(0, 0, w, h)
                        val background = root.findViewById<View>(R.id.widget_card_background)
                        assertEquals(w, background.width)
                        assertEquals(h, background.height)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        root.draw(Canvas(bitmap))
                        for ((x, y) in listOf(0 to 0, w - 1 to 0, 0 to h - 1, w - 1 to h - 1)) {
                            assertEquals("layout=$layout corner=$x,$y", 0, Color.alpha(bitmap.getPixel(x, y)))
                        }
                        assertEquals(color, bitmap.getPixel(w / 2, 1))
                        bitmap.recycle()
                    }
                }
            }
        }
    }
}
