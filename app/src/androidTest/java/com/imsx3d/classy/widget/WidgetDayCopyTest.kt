package com.imsx3d.classy.widget

import android.content.Context
import android.content.res.Configuration
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.R
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.DateUtils.SemesterStatus
import com.imsx3d.classy.util.HolidayEntry
import com.imsx3d.classy.util.HolidayManager
import com.imsx3d.classy.util.HolidayRange
import com.imsx3d.classy.util.HolidayRangeOps
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class WidgetDayCopyTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun englishPreferenceOverridesChineseWidgetContext() = withLanguage("en-US", Locale.SIMPLIFIED_CHINESE) { copy ->
        assertEquals("en", copy.resources.configuration.locales[0].language)
        val date = LocalDate.of(2026, 11, 29)
        assertEquals("Sun 11/29", widgetTodayHeaderText(copy, date, null))
        assertEquals("No classes today", widgetEmptyDayText(copy, 0, isToday = true))
        assertEquals("Periods 2–3", widgetRowTimeText(copy, 2, 3, null, compact = true))
        assertEquals("Sun 11/29 · Public holiday", widgetTodayHeaderText(copy, date, "国庆节"))
        assertEquals("No classes", widgetEmptyDayText(copy, 0, isToday = false))
        assertEquals("Today", copy.getString(R.string.widget_day_today))
        assertEquals("Tomorrow", copy.getString(R.string.widget_day_tomorrow))
        assertEquals("Today’s classes have finished", widgetEmptyDayText(copy, 1, isToday = true))
    }

    @Test
    fun chinesePreferenceOverridesEnglishWidgetContext() = withLanguage("zh-CN", Locale.US) { copy ->
        assertEquals("zh", copy.resources.configuration.locales[0].language)
        val date = LocalDate.of(2026, 11, 29)
        assertEquals("周日 11/29", widgetTodayHeaderText(copy, date, null))
        assertEquals("今天可以偷个懒", widgetEmptyDayText(copy, 0, isToday = true))
        assertEquals("第2–3节", widgetRowTimeText(copy, 2, 3, null, compact = true))
        assertEquals("周日 11/29 · 国庆节", widgetTodayHeaderText(copy, date, "国庆节"))
        assertEquals("当天无课", widgetEmptyDayText(copy, 0))
        assertEquals("今天", copy.getString(R.string.widget_day_today))
        assertEquals("明天", copy.getString(R.string.widget_day_tomorrow))
        assertEquals("下课啦，辛苦了", widgetEmptyDayText(copy, 1))
    }

    @Test
    fun twoDayTitlesUseTheActualDatesAndSameCopyLocaleThroughYearEnd() {
        val first = LocalDate.of(2026, 12, 31)
        val second = first.plusDays(1)
        val later = first.plusDays(2)
        withLanguage("en-US", Locale.SIMPLIFIED_CHINESE) { copy ->
            assertEquals("Today · 12/31", widgetTwoDayTitle(copy, first, first, includeDate = true))
            assertEquals("Tomorrow · 1/1", widgetTwoDayTitle(copy, second, first, includeDate = true))
            assertEquals("Sat", widgetTwoDayTitle(copy, later, first, includeDate = false))
            assertEquals("No classes", widgetEmptyDayText(copy, 0))
        }
        withLanguage("zh-CN", Locale.US) { copy ->
            assertEquals("今天 · 12/31", widgetTwoDayTitle(copy, first, first, includeDate = true))
            assertEquals("明天 · 1/1", widgetTwoDayTitle(copy, second, first, includeDate = true))
            assertEquals("周六", widgetTwoDayTitle(copy, later, first, includeDate = false))
            assertEquals("当天无课", widgetEmptyDayText(copy, 0))
        }
    }

    @Test
    fun englishPeriodsAndCounts() = withLanguage("en-US", Locale.SIMPLIFIED_CHINESE) { copy ->
        assertEquals("Period 2", widgetRowTimeText(copy, 2, 2, null, compact = false))
        assertEquals("Periods 2–3", widgetRowTimeText(copy, 2, 3, null, compact = true))
        assertEquals("Periods 2–3 · 08:00–09:35", widgetRowTimeText(copy, 2, 3, "08:00–09:35", compact = false))
        assertEquals("08:00–09:35", widgetRowTimeText(copy, 2, 3, "08:00–09:35", compact = true))
        assertEquals("1 class", widgetCourseCountText(copy, 1))
        assertEquals("2 classes", widgetCourseCountText(copy, 2))
    }

    @Test
    fun chinesePeriodsAndCounts() = withLanguage("zh-CN", Locale.US) { copy ->
        assertEquals("第2节", widgetRowTimeText(copy, 2, 2, null, compact = false))
        assertEquals("第2–3节", widgetRowTimeText(copy, 2, 3, null, compact = true))
        assertEquals("第2–3节 · 08:00–09:35", widgetRowTimeText(copy, 2, 3, "08:00–09:35", compact = false))
        assertEquals("08:00–09:35", widgetRowTimeText(copy, 2, 3, "08:00–09:35", compact = true))
        assertEquals("2 门", widgetCourseCountText(copy, 2))
    }

    @Test
    fun weekGridCopyUsesTheAppLanguageForDatesAndHolidayMarkers() {
        val holiday = LocalDate.of(2026, 12, 31)
        val workday = holiday.plusDays(1)
        val ordinary = workday.plusDays(1)
        val calendar = weekGridHolidays(listOf(holiday, workday, ordinary), listOf(
            HolidayEntry(holiday, "合成假日", HolidayManager.TYPE_PUBLIC_HOLIDAY),
            HolidayEntry(workday, "合成补班", HolidayManager.TYPE_TRANSFER_WORKDAY),
        ), emptyList())
        withLanguage("en-US", Locale.SIMPLIFIED_CHINESE) { copy ->
            assertEquals(WeekGridDateCopy("Off", "31", "Thu · 12/31 · Public holiday"),
                widgetWeekGridDateCopy(copy, 4, holiday, calendar[holiday]))
            assertEquals(WeekGridDateCopy("Work", "1", "Fri · 1/1 · Make-up workday"),
                widgetWeekGridDateCopy(copy, 5, workday, calendar[workday]))
            assertEquals(WeekGridDateCopy("Sat", "2"), widgetWeekGridDateCopy(copy, 6, ordinary, calendar[ordinary]))
        }
        withLanguage("zh-CN", Locale.US) { copy ->
            assertEquals(WeekGridDateCopy("合成假日", "31休", "周四 · 12/31 · 法定节假日"),
                widgetWeekGridDateCopy(copy, 4, holiday, calendar[holiday]))
            assertEquals(WeekGridDateCopy("周五", "1补", "周五 · 1/1 · 补班日"),
                widgetWeekGridDateCopy(copy, 5, workday, calendar[workday]))
            assertEquals(WeekGridDateCopy("周六", "2"), widgetWeekGridDateCopy(copy, 6, ordinary, calendar[ordinary]))
        }
    }

    @Test
    fun weekGridKeepsUserHolidayNamesAndHonorsCalendarOverrides() = withLanguage("en-US", Locale.SIMPLIFIED_CHINESE) { copy ->
        val renamed = LocalDate.of(2026, 11, 25)
        val removed = renamed.plusDays(2)
        val published = listOf(renamed, removed).map { HolidayEntry(it, "公开名称", HolidayManager.TYPE_PUBLIC_HOLIDAY) }
        val overrides = listOf(
            HolidayRange("rename", "学校假期", renamed, renamed, HolidayManager.TYPE_PUBLIC_HOLIDAY, "holiday:$renamed"),
            HolidayRange("remove", "", removed, removed, HolidayRangeOps.REMOVED, "holiday:$removed"),
        )
        val calendar = weekGridHolidays(listOf(renamed, removed), published, overrides)
        assertEquals("学校假期", widgetWeekGridDateCopy(copy, 3, renamed, calendar[renamed]).dayLabel)
        assertEquals(WeekGridDateCopy("Fri", "27"), widgetWeekGridDateCopy(copy, 5, removed, calendar[removed]))
    }

    @Test
    fun weekGridStatusSeparatesNoClassesFromSemesterEnd() {
        withLanguage("en-US", Locale.SIMPLIFIED_CHINESE) { copy ->
            assertEquals("No classes this week", widgetWeekGridStatusText(copy, true, SemesterStatus.IN_RANGE, true))
            assertEquals("", widgetWeekGridStatusText(copy, true, SemesterStatus.IN_RANGE, false))
            assertEquals("Semester is over", widgetWeekGridStatusText(copy, true, SemesterStatus.AFTER_END, true))
        }
        withLanguage("zh-CN", Locale.US) { copy ->
            assertEquals("本周没有课", widgetWeekGridStatusText(copy, true, SemesterStatus.IN_RANGE, true))
            assertEquals(copy.getString(R.string.semester_not_started),
                widgetWeekGridStatusText(copy, true, SemesterStatus.BEFORE_START, true))
            assertEquals(copy.getString(R.string.widget_create_schedule),
                widgetWeekGridStatusText(copy, false, SemesterStatus.IN_RANGE, true))
        }
    }

    private fun withLanguage(language: String, originalLocale: Locale, verify: (Context) -> Unit) {
        val prefs = context.applicationContext.getSharedPreferences("sleepy_prefs", Context.MODE_PRIVATE)
        val originalLanguage = prefs.getString(AppPrefs.KEY_LANG, null)
        val originalDefault = Locale.getDefault()
        try {
            prefs.edit().putString(AppPrefs.KEY_LANG, language).commit()
            val originalConfig = Configuration(context.resources.configuration).apply { setLocale(originalLocale) }
            val original = context.createConfigurationContext(originalConfig)
            verify(widgetCopyContext(original))
            assertEquals(originalLocale.language, original.resources.configuration.locales[0].language)
            assertEquals(originalDefault, Locale.getDefault())
        } finally {
            prefs.edit().putString(AppPrefs.KEY_LANG, originalLanguage).commit()
        }
    }
}
