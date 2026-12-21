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
import com.imsx3d.classy.widget.GridBlockTypography
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.roundToInt

class WidgetCardGeometryTest {
    @Test fun gridCourseRoomFlowsBelowNameAtLargeFont() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            for (fontScale in listOf(1f, 1.3f, 1.5f, 2f)) {
                val base = instrumentation.targetContext
                val context = base.createConfigurationContext(android.content.res.Configuration(base.resources.configuration).apply {
                    this.fontScale = fontScale
                })
                val density = context.resources.displayMetrics.density
                val typography = GridBlockTypography(context)
                for (span in 1..3) for (widthDp in listOf(25, 42, 60)) for (barStyle in listOf(false, true)) {
                    for ((title, roomText) in listOf("Synthetic B Only" to "RoomB", "大学英语 Advanced English" to "教4502", "Synthetic B Only" to "")) {
                        val blockHeight = span * 2 * context.resources.getDimensionPixelSize(R.dimen.widget_grid_half_row_h)
                        val remote = RemoteViews(context.packageName, R.layout.widget_weekgrid_block).apply {
                            repeat(span) { addView(R.id.wg_blk_sizer, RemoteViews(context.packageName, R.layout.widget_weekgrid_spacer)) }
                            setTextViewText(R.id.wg_blk_name, title)
                            setTextViewText(R.id.wg_blk_room, roomText)
                        }
                        typography.apply(remote, blockHeight, roomText, barStyle)
                        val root = remote.apply(context, FrameLayout(context))
                        val width = (widthDp * density).roundToInt()
                        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                        root.layout(0, 0, width, root.measuredHeight)
                        val label = "$fontScale/$span/$widthDp/$barStyle/$title/$roomText"
                        assertEquals("course stretched the column: $label", blockHeight, root.height)
                        val name = root.findViewById<TextView>(R.id.wg_blk_name)
                        val room = root.findViewById<TextView>(R.id.wg_blk_room)
                        assertTrue("name lost its first line: $label", name.height >= name.lineHeight)
                        assertTrue("title text clipped: $label",
                            name.layout.height <= name.height - name.compoundPaddingTop - name.compoundPaddingBottom)
                        assertEquals("full accessible name: $label", title, name.createAccessibilityNodeInfo().text.toString())
                        if (roomText.isBlank()) {
                            assertEquals("blank room still occupies space: $label", View.GONE, room.visibility)
                        } else {
                            assertEquals("room vanished: $label", View.VISIBLE, room.visibility)
                            assertTrue("room overlaps name: $label", name.bottom <= room.top)
                            assertTrue("room text clipped: $label",
                                room.layout.height <= room.height - room.compoundPaddingTop - room.compoundPaddingBottom)
                        }
                        if (fontScale == 1f && span == 1 && widthDp == 25 && !barStyle && roomText == "RoomB") {
                            assertEquals("narrow single period should fit two whole lines", 2, name.lineCount)
                            assertTrue("overflow not marked on the last whole line", name.layout.getEllipsisCount(1) > 0)
                        }
                    }
                }
            }
        }
    }

    @Test fun gridHeaderKeepsTextInsideHighlightAtLargeFont() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            for (fontScale in listOf(1f, 1.5f)) {
                val base = instrumentation.targetContext
                val config = android.content.res.Configuration(base.resources.configuration).apply {
                    this.fontScale = fontScale
                }
                val context = base.createConfigurationContext(config)
                val density = context.resources.displayMetrics.density
                for (width in listOf(200, 360)) {
                    val remote = RemoteViews(context.packageName, R.layout.widget_weekgrid_card).apply {
                        setTextViewText(R.id.wg_hdr1_day, "周二")
                        setTextViewText(R.id.wg_hdr1_date, "13补")
                        setViewVisibility(R.id.wg_hdr1_pill, View.VISIBLE)
                    }
                    val root = remote.apply(context, FrameLayout(context))
                    val w = (width * density).roundToInt()
                    val h = (300 * density).roundToInt()
                    root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                    root.layout(0, 0, w, h)
                    val pill = root.findViewById<View>(R.id.wg_hdr1_pill)
                    val day = root.findViewById<android.widget.TextView>(R.id.wg_hdr1_day)
                    val date = root.findViewById<android.widget.TextView>(R.id.wg_hdr1_date)
                    val content = day.parent as View
                    assertTrue("top padding, font=$fontScale width=$width", content.paddingTop >= 3 * density)
                    assertTrue("date clipped, font=$fontScale width=$width",
                        date.top + date.height + content.paddingBottom <= pill.height)
                    assertTrue(day.layout.height <= day.height)
                    assertTrue(date.layout.height <= date.height)
                }
            }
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
                    val leftColumn = toggle.parent as View
                    assertTrue(toggle.bottom <= (today.parent as View).top)
                    assertEquals(leftColumn.width, toggle.width)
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
            for (layout in listOf(R.layout.widget_course_list, R.layout.widget_twoday_columns, R.layout.widget_weekgrid_card)) {
                for ((width, height) in listOf(160 to 250, 300 to 140, 200 to 200)) {
                    for (color in listOf(Color.WHITE, Color.BLACK)) {
                        val views = RemoteViews(context.packageName, layout).apply {
                            setInt(R.id.widget_card_background, "setColorFilter", color)
                        }
                        val root = views.apply(context, FrameLayout(context))
                        root.clipToOutline = false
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
