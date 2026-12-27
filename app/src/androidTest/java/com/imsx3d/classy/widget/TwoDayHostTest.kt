package com.imsx3d.classy.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.BuildConfig
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.util.AppPrefs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.TimeZone
import kotlin.math.roundToInt

class TwoDayHostTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @Test fun tomorrowKeepsItsBottomAnchorThroughTogglesAndRebindsOnDateChange() = runBlocking {
        check(BuildConfig.DEBUG && context.packageName.endsWith(".debug"))
        val manager = AppWidgetManager.getInstance(context)
        val host = AppWidgetHost(context, 97672)
        val repository = SleepyApp.get().repository
        val originalZone = TimeZone.getDefault()
        val originalCollapse = AppPrefs.isCollapseCompleted(context)
        val utcHour = ZonedDateTime.now(ZoneOffset.UTC).hour
        val midnightOffset = if (utcHour < 12) -utcHour else 24 - utcHour
        fun useOffset(hours: Int) = TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(hours)))
        // Move only this test process across the date boundary, leaving the device clock intact.
        useOffset(midnightOffset - 2)
        val firstDate = LocalDate.now()
        val widthDp = 300
        val heightDp = 174
        var tableId: Long? = null
        var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        try {
            AppPrefs.setCollapseCompleted(context, true)
            val table = repository.insertTable(TimeTableEntity(name = "Synthetic two-day host",
                startDate = firstDate.toString())).also { tableId = it }
            for ((day, count) in listOf(6, 4, 3).withIndex()) {
                repeat(count) { index ->
                    val date = firstDate.plusDays(day.toLong())
                    val completed = day == 0 && index == 0
                    repository.insertCourse(CourseEntity(groupId = "dual-$table-$day-$index", tableId = table,
                        courseName = courseName(day, index),
                        room = if (index == 1) "Science Building B${day}${index}" else "B$day$index",
                        day = date.dayOfWeek.value, startNode = index + 1, step = 1,
                        startWeek = 1, endWeek = 2, color = "#FF3F765B", ownTime = true,
                        startTime = if (completed) "08:00" else "23:${index}0",
                        endTime = if (completed) "08:05" else "23:${index}5"))
                }
            }
            val id = host.allocateAppWidgetId().also { widgetId = it }
            val options = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
            }
            WidgetBindingStore.put(context, id, table)
            instrumentation.uiAutomation.adoptShellPermissionIdentity("android.permission.BIND_APPWIDGET")
            try {
                assertTrue(manager.bindAppWidgetIdIfAllowed(id,
                    ComponentName(context, TwoDayWidgetReceiver::class.java), options))
            } finally {
                instrumentation.uiAutomation.dropShellPermissionIdentity()
            }
            lateinit var view: AppWidgetHostView
            instrumentation.runOnMainSync {
                host.startListening()
                view = host.createView(rule.activity, id, manager.getAppWidgetInfo(id))
                view.setPadding(0, 0, 0, 0)
                val density = view.resources.displayMetrics.density
                val frame = FrameLayout(rule.activity)
                frame.addView(view, FrameLayout.LayoutParams((widthDp * density).roundToInt(),
                    (heightDp * density).roundToInt()))
                rule.activity.setContentView(frame)
            }

            fun left() = view.findViewById<ListView>(R.id.twoday_left_list)
            fun right() = view.findViewById<ListView>(R.id.twoday_right_list)
            fun assertHeadingBaseline() {
                fun baseline(id: Int): Int {
                    val title = view.findViewById<TextView>(id)
                    assertTrue(title.isShown)
                    val point = IntArray(2)
                    title.getLocationOnScreen(point)
                    return point[1] + title.baseline
                }
                assertEquals(baseline(R.id.twoday_right_title), baseline(R.id.twoday_left_completed))
            }
            fun toggle() = instrumentation.runOnMainSync {
                assertTrue(view.findViewById<TextView>(R.id.twoday_left_completed).performClick())
            }
            suspend fun refresh() = CourseRowPusher.push(context, manager, id,
                CourseRowWidgetService.CourseRowFactory.SCOPE_TWODAY)
            refresh()
            await("Initial lists must show five remaining courses and four for tomorrow") {
                left()?.count == 5 && right()?.count == 4 && right().childCount > 0
            }
            // RemoteViewsAdapter reports its count before all visible loading views are replaced.
            // Wait for real rows and a settled layout before issuing a single scroll action.
            fun awaitBoundRows(
                day: Int, column: () -> ListView, offset: Int = 0,
                stop: ListView.() -> Boolean = { true },
            ) {
                var stableSince = 0L
                var previous: ListView? = null
                var geometry = ""
                await("Day $day must settle on bound rows (offset=$offset)", { geometry }) {
                    val list = column()
                    val bound = list.childCount > 0 && !list.isLayoutRequested &&
                        (0 until list.childCount).all { i ->
                            list.getChildAt(i).findViewById<TextView>(R.id.widget_row_name)?.text?.toString() ==
                                courseName(day, offset + list.firstVisiblePosition + i)
                        }
                    val now = SystemClock.elapsedRealtime()
                    val current = "first=${list.firstVisiblePosition} height=${list.height} rows=" +
                        (0 until list.childCount).joinToString { i ->
                            list.getChildAt(i).let { "${it.top}..${it.bottom}" }
                        }
                    val ready = bound && list.stop()
                    if (list !== previous || !ready || current != geometry) stableSince = now
                    geometry = current
                    previous = list
                    ready && now - stableSince >= 200
                }
            }
            awaitBoundRows(0, ::left, 1)
            awaitBoundRows(1, ::right)
            instrumentation.runOnMainSync {
                assertHeadingBaseline()
                fun top(list: ListView) = IntArray(2).also { list.getLocationOnScreen(it) }[1]
                assertEquals(top(left()), top(right()))
                assertTrue(!left().isVerticalScrollBarEnabled && !right().isVerticalScrollBarEnabled)
            }
            // Scroll through the adapter as a launcher does. setSelection() can be discarded
            // in touch mode when the host restores its selection during remote row binding.
            fun ListView.scrollToEnd() = smoothScrollBy(height * count, 600)
            fun scrollTomorrowToLast() {
                awaitBoundRows(1, ::right)
                instrumentation.runOnMainSync { right().scrollToEnd() }
                awaitBoundRows(1, ::right) { atBottom(day = 1, index = 3) }
            }
            scrollTomorrowToLast()
            lateinit var anchor: Triple<Int, Int, Int>
            instrumentation.runOnMainSync { anchor = right().anchor() }

            // RemoteViews can replace loading rows mid-fling. Drive a fixed distance in
            // sub-viewport steps so a slow frame cannot consume the remaining animation.
            // Never adjust the distance based on the observed endpoint.
            fun scrollToday(direction: Int, duration: Int) {
                val steps = rule.runOnIdle { left().count * 3 }
                repeat(steps) {
                    instrumentation.runOnMainSync {
                        left().apply { scrollListBy(direction * ((height + 2) / 3)) }
                    }
                    SystemClock.sleep((duration / steps).toLong())
                }
            }
            // Start each toggle at the bottom. The hidden completed course shifts the
            // adapter positions, but the last course and the other column stay the same.
            fun checkTodayStop(revealed: Boolean, duration: Int) {
                val offset = if (revealed) 0 else 1
                awaitBoundRows(0, ::left, offset)
                instrumentation.runOnMainSync {
                    assertHeadingBaseline()
                    assertEquals(anchor, right().anchor())
                }
                scrollToday(-1, 450)
                awaitBoundRows(0, ::left, offset) {
                    firstCourseIs(0, offset) && getChildAt(0).top == paddingTop && !canScrollVertically(-1) &&
                        getChildAt(0).findViewById<View>(R.id.widget_row_edge).paddingTop == 0 &&
                        getChildAt(childCount - 1).bottom <= height - paddingBottom
                }
                instrumentation.runOnMainSync {
                    assertHeadingBaseline()
                    assertEquals(anchor, right().anchor())
                }
                scrollToday(1, duration)
                awaitBoundRows(0, ::left, offset) { atBottom(day = 0, index = 5, offset = offset) }
                instrumentation.runOnMainSync {
                    assertEquals(anchor, right().anchor())
                    assertHeadingBaseline()
                    assertTrue(right().atBottom(day = 1, index = 3))
                }
            }
            checkTodayStop(revealed = false, duration = 180)
            // Reverse from a known bottom before toggling can replace the adapter.
            instrumentation.runOnMainSync { assertTrue(left().canScrollVertically(-1)) }
            checkTodayStop(revealed = false, duration = 1200)
            for (revealed in listOf(true, false)) {
                toggle()
                await("Today must ${if (revealed) "reveal" else "collapse"} its completed course") {
                    left()?.count == if (revealed) 6 else 5
                }
                checkTodayStop(revealed, duration = if (revealed) 1200 else 180)
            }
            refresh()
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertEquals(anchor, right().anchor()) }

            // Simulate a widget that missed two days of refreshes without changing the device clock.
            lateinit var oldRight: ListView
            instrumentation.runOnMainSync { oldRight = right() }
            val published = checkNotNull(TwoDayPublication.read(context, id))
            published.copy(date = firstDate.minusDays(2)).save(context, id)
            refresh()
            await("A two-day gap must clear the old offset even with identical courses") {
                right() !== oldRight && left()?.count == 5 && right()?.count == 4 &&
                    left().firstCourseIs(day = 0, index = 1) && right().firstCourseIs(day = 1)
            }
            scrollTomorrowToLast()

            // Leave yesterday revealed so the next update must discard both its rows and the old action.
            toggle()
            await("Today must be expanded before changing the date") { left()?.count == 6 }
            useOffset(midnightOffset + 2)
            assertEquals(firstDate.plusDays(1), LocalDate.now())
            refresh()
            await("Date change must replace both adapters and reset tomorrow to its new first course") {
                left()?.count == 4 && right()?.count == 3 &&
                    left().firstCourseIs(day = 1) && right().firstCourseIs(day = 2) &&
                    view.findViewById<View>(R.id.twoday_left_completed).visibility == View.GONE
            }
            awaitBoundRows(1, ::left)
            awaitBoundRows(2, ::right)
            instrumentation.runOnMainSync {
                left().scrollToEnd()
                right().scrollToEnd()
            }
            await("Both new last courses must fit with their times and rooms") {
                left().atBottom(day = 1, index = 3) && right().atBottom(day = 2, index = 2)
            }
        } finally {
            TimeZone.setDefault(originalZone)
            AppPrefs.setCollapseCompleted(context, originalCollapse)
            instrumentation.runOnMainSync { host.stopListening() }
            if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                host.deleteAppWidgetId(widgetId)
                TwoDayPublication.remove(context, widgetId)
                CompletedWidgetCourses.remove(context, widgetId)
                WidgetBindingStore.remove(context, widgetId)
            }
            tableId?.let { repository.deleteTable(it) }
            WidgetBoundaryScheduler.armNext(context)
        }
    }

    private fun courseName(day: Int, index: Int) = when {
        day == 0 && index == 5 -> "AdvancedComputerArchitectureLab"
        day == 0 && index == 4 -> "Algorithms"
        index % 2 == 0 || index == 3 -> "D$day-$index Applied Mathematics Lab"
        else -> "D$day-$index"
    }

    private fun ListView.anchor() = Triple(firstVisiblePosition, getChildAt(0).top, height)

    private fun ListView.firstCourseIs(day: Int, index: Int = 0) = firstVisiblePosition == 0 &&
        getChildAt(0)?.findViewById<TextView>(R.id.widget_row_name)?.text?.toString() == courseName(day, index)

    private fun ListView.atBottom(day: Int, index: Int, offset: Int = 0): Boolean {
        if (childCount == 0 || lastVisiblePosition + offset != index || canScrollVertically(1)) return false
        // A fully visible final course alone can still leave fragments of the previous title.
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.top < paddingTop && child.bottom > paddingTop) return false
        }
        val row = getChildAt(childCount - 1)
        fun readableText(id: Int): String {
            val field = row.findViewById<TextView>(id) ?: return ""
            val layout = field.layout ?: return ""
            if (!field.isShown || field.width <= 0 || layout.lineCount == 0 ||
                layout.getLineEnd(layout.lineCount - 1) != field.length() ||
                (0 until layout.lineCount).any { layout.getEllipsisCount(it) != 0 }) return ""
            return field.text.toString()
        }
        val time = readableText(R.id.widget_row_time)
        val room = readableText(R.id.widget_row_meta)
        return row.top >= paddingTop && row.bottom <= height - paddingBottom &&
            row.findViewById<TextView>(R.id.widget_row_name)?.text?.toString() == courseName(day, index) &&
            "23:${index}0" in time && "23:${index}5" in time && ("B$day$index" in room || "B$day$index" in time)
    }

    private fun await(message: String, details: () -> String = { "" }, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 10_000
        while (SystemClock.elapsedRealtime() < deadline) {
            var ready = false
            instrumentation.runOnMainSync { ready = condition() }
            if (ready) return
            Thread.sleep(40)
        }
        fail("$message ${details()}")
    }
}
