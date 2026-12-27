package com.imsx3d.classy.widget

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import java.lang.reflect.Proxy
import java.time.LocalDateTime
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.AppPrefs
import org.junit.Assert.*
import org.junit.Test

class CompletedWidgetPolicyTest {
    private val now = LocalDateTime.parse("2026-11-03T10:00")
    private val date = now.toLocalDate()
    private val ended = CourseEntity(id=1, tableId=1, groupId="first", courseName="高等数学", day=2,
        startNode=1, step=2, startWeek=1, endWeek=20, color="#FF6750A4",
        ownTime=true, startTime="08:00", endTime="10:00")
    private val later = ended.copy(id=2, groupId="second", courseName="大学英语", startTime="11:00", endTime="12:00")
    private val rows = listOf(ended, later)

    @Test fun initialViewportUsesEveryWholePrefixRowAndLeavesIncompleteContentScrollable() {
        assertEquals(CourseRowViewportInsets(0, 8), courseRowViewportInsets(listOf(40, 40, 40), 88, true, 1f))
        assertEquals(CourseRowViewportInsets(0, 0), courseRowViewportInsets(listOf(40, 40, 40), 120, true, 1f))
        assertEquals(CourseRowViewportInsets(10, 0), courseRowViewportInsets(listOf(40, 40), 100, true, 1f))
        assertEquals(CourseRowViewportInsets(0, 0), courseRowViewportInsets(listOf(60, 40), 50, true, 1f))
        assertEquals(CourseRowViewportInsets(0, 0), courseRowViewportInsets(emptyList(), 50, true, 1f))
        assertEquals(CourseRowViewportInsets(0, 8), courseRowViewportInsets(listOf(40, 40, 40), 88, false, 1f))
    }

    @Test fun initialViewportKeepsEnoughHeightForATallerLaterCourse() {
        assertEquals(CourseRowViewportInsets(0, 0), courseRowViewportInsets(listOf(30, 30, 75), 100, true, 1f))
    }

    @Test fun todayAndMultiDayModelsCollapseAtTheSameEndAndKeepColourSources() {
        val day = DayData(date, 2, rows, "")
        val today = WidgetData(date, rows, "", true)
        val two = TwoDayData(listOf(day, day.copy(date=date.plusDays(1))), true)
        val week = WeekData(listOf(day), true, compactWindow=listOf(day))
        assertEquals(rows, today.withCompletionPolicy(context, 1, now.minusSeconds(1)).courses)
        assertEquals(listOf(later), today.withCompletionPolicy(context, 1, now).courses)
        assertEquals(1, today.withCompletionPolicy(context, 1, now).completedCount)
        assertEquals(rows, today.withCompletionPolicy(context, 1, now).colorCourses)
        assertEquals(rows, two.withCompletionPolicy(context, 1, now.minusNanos(1)).days[0].courses)
        val twoResult = two.withCompletionPolicy(context, 1, now)
        assertEquals(listOf(later), twoResult.days[0].courses)
        assertEquals(rows, twoResult.days[1].courses)
        val weekResult = week.withCompletionPolicy(context, 1, now)
        assertEquals(listOf(later), weekResult.days.single().courses)
        assertEquals(weekResult.days, weekResult.compactWindow)
        assertEquals(rows, weekResult.colorCourses)
    }

    @Test fun consecutiveEndsAdvanceBothTodaySizesAndTheLeftColumnUntilAllClassesEnd() {
        val next = later.copy(startTime = "10:00", endTime = "11:00")
        val last = later.copy(id = 3, startTime = "11:30", endTime = "12:00")
        val lessons = listOf(ended, next, last)
        val today = WidgetData(date, lessons, "", true)
        val tomorrow = DayData(date.plusDays(1), 3, rows, "")
        val twoDay = TwoDayData(listOf(DayData(date, 2, lessons, ""), tomorrow), true)
        val snapshots = listOf(now.minusNanos(1), now, now.plusHours(1), now.plusHours(2))
        for ((completed, snapshot) in snapshots.withIndex()) {
            val remaining = lessons.drop(completed)
            for (id in listOf(1, 2)) {
                val result = today.withCompletionPolicy(context, id, snapshot)
                assertEquals(remaining, result.courses)
                assertEquals(completed, result.completedCount)
            }
            val result = twoDay.withCompletionPolicy(context, 3, snapshot)
            assertEquals(remaining, result.days[0].courses)
            assertEquals(completed, result.days[0].completedCount)
            assertEquals(tomorrow, result.days[1])
        }
        assertEquals(lessons, today.courses)
    }

    @Test fun twoDayColumnsRollOverAfterEveningCollapseAndExpansion() {
        val tomorrow = DayData(date.plusDays(1), 3, rows, "")
        val evening = TwoDayData(listOf(DayData(date, 2, rows, ""), tomorrow), true)
        val night = date.atTime(23, 59)
        fun visible() = evening.withCompletionPolicy(context, 1, night).days.map { it.courses }
        assertEquals(listOf(emptyList(), rows), visible())
        CompletedWidgetCourses.toggle(context, 1, date)
        assertEquals(listOf(rows, rows), visible())
        CompletedWidgetCourses.toggle(context, 1, date)
        assertEquals(listOf(emptyList(), rows), visible())

        val third = later.copy(id = 3, groupId = "third", startTime = "14:00", endTime = "15:00")
        val next = DayData(date.plusDays(2), 4, rows + third, "")
        val midnight = TwoDayData(listOf(tomorrow, next), true)
            .withCompletionPolicy(context, 1, night.plusMinutes(1))
        assertEquals(listOf(rows, rows + third), midnight.days.map { it.courses })
    }

    @Test fun viewAllIsReversibleDateAndInstanceScopedAndDoesNotDisableGlobalCollapse() {
        val data = WidgetData(date, rows, "", true)
        CompletedWidgetCourses.toggle(context, 1, date)
        assertEquals(rows, data.withCompletionPolicy(context, 1, now).courses)
        assertEquals(1, data.withCompletionPolicy(context, 1, now).completedCount)
        assertEquals(listOf(later), data.withCompletionPolicy(context, 2, now).courses)
        assertFalse(CompletedWidgetCourses.isRevealed(context, 1, date.plusDays(1)))
        assertTrue(AppPrefs.isCollapseCompleted(context))
        CompletedWidgetCourses.toggle(context, 1, date)
        assertEquals(listOf(later), data.withCompletionPolicy(context, 1, now).courses)
        CompletedWidgetCourses.toggle(context, 1, date)
        CompletedWidgetCourses.remove(context, 1)
        assertEquals(listOf(later), data.withCompletionPolicy(context, 1, now).courses)
    }

    @Test fun offAndHistoricalNavigationPreserveAllCourses() {
        val data = WidgetData(date, rows, "", true)
        for (day in listOf(date.minusDays(1), date.plusDays(1), date.minusWeeks(1), date.plusWeeks(1))) {
            val historical = data.copy(date=day).withCompletionPolicy(context, 1, now)
            assertEquals(rows, historical.courses)
            assertEquals(0, historical.completedCount)
        }
        AppPrefs.setCollapseCompleted(context, false)
        assertEquals(rows, data.withCompletionPolicy(context, 1, now).courses)
        assertEquals(0, data.withCompletionPolicy(context, 1, now).completedCount)
        val two = TwoDayData(listOf(DayData(date, 2, rows, "")), true)
        assertEquals(rows, two.withCompletionPolicy(context, 1, now).days.single().courses)
    }
    private val stores = mutableMapOf<String, SharedPreferences>()
    private val context = object : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = stores.getOrPut(name) { memory() }
    }
    private fun memory(): SharedPreferences {
        val values = mutableMapOf<String, Any>()
        val editor = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(SharedPreferences.Editor::class.java)) { proxy, method, args ->
            when {
                method.name.startsWith("put") -> { values[args!![0] as String] = args[1]; proxy }
                method.name == "remove" -> { values.remove(args!![0]); proxy }
                method.name == "clear" -> { values.clear(); proxy }
                method.name == "commit" -> true
                method.name == "apply" -> null
                else -> error(method.name)
            }
        } as SharedPreferences.Editor
        return Proxy.newProxyInstance(javaClass.classLoader, arrayOf(SharedPreferences::class.java)) { _, method, args ->
            when {
                method.name == "getAll" -> values.toMap()
                method.name.startsWith("get") -> values[args!![0]] ?: args[1]
                method.name == "contains" -> values.containsKey(args!![0])
                method.name == "edit" -> editor
                else -> error(method.name)
            }
        } as SharedPreferences
    }
}
