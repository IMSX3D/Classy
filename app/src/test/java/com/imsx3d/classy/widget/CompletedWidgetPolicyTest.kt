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
