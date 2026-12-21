package com.imsx3d.classy.widget

import com.imsx3d.classy.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class TodayDateNavWiringTest {


    @Test
    fun `navDelta maps prev next and unknown actions`() {
        assertEquals(-1L, TodayWidgetReceiver.navDelta(TodayWidgetReceiver.ACTION_PREV_DAY))
        assertEquals(+1L, TodayWidgetReceiver.navDelta(TodayWidgetReceiver.ACTION_NEXT_DAY))
        assertNull(TodayWidgetReceiver.navDelta(TodayWidgetReceiver.ACTION_RESET_DAY))
        assertNull(TodayWidgetReceiver.navDelta(null))
        assertNull(TodayWidgetReceiver.navDelta("android.appwidget.action.APPWIDGET_UPDATE"))
    }



    @Test
    fun `todayHeaderParts today state shows literal title plus optional right date`() {
        val data = WidgetData(date = LocalDate.of(2026, 9, 9), courses = emptyList(),
            timeJson = "", hasTable = false, isToday = true)
        val withDate = WidgetBitmapRenderers.todayHeaderParts(
            data = data, dayName = "周三",
            showDate = true,
            resolve = { resId -> resNames.getValue(resId) }
        )
        assertEquals("today_today · 周三", withDate.title)
        assertEquals("9/9", withDate.rightText)
        assertFalse("today 右侧不是 action", withDate.rightIsAction)

        val withoutDate = withDate.let {
            WidgetBitmapRenderers.todayHeaderParts(
                data = data, dayName = "周三", showDate = false,
                resolve = { resId -> resNames.getValue(resId) }
            )
        }
        assertEquals("today_today · 周三", withoutDate.title)
        assertNull("showDate=false 时 today 右侧隐藏", withoutDate.rightText)
    }

    @Test
    fun `todayHeaderParts navigated state shows date plus dow and back-to-today affordance`() {
        val data = WidgetData(date = LocalDate.of(2026, 9, 10), courses = emptyList(),
            timeJson = "", hasTable = false, isToday = false)
        val header = WidgetBitmapRenderers.todayHeaderParts(
            data = data, dayName = "周四", showDate = true,
            resolve = { resId -> resNames.getValue(resId) }
        )
        assertEquals("9/10 · 周四", header.title)
        assertEquals("today_nav_back_to_today", header.rightText)
        assertTrue("导航态右侧必为可点击的 action 文本", header.rightIsAction)

        val headerNoDate = WidgetBitmapRenderers.todayHeaderParts(
            data = data, dayName = "周四", showDate = false,
            resolve = { resId -> resNames.getValue(resId) }
        )
        assertEquals("today_nav_back_to_today", headerNoDate.rightText)
    }

    @Test
    fun `navigated state never renders date twice when back affordance is hidden`() {
        val data = WidgetData(date = LocalDate.of(2026, 9, 14), courses = emptyList(),
            timeJson = "", hasTable = false, isToday = false)
        val header = WidgetBitmapRenderers.todayHeaderParts(
            data = data, dayName = "周一", showDate = true,
            resolve = { resId -> resNames.getValue(resId) },
            showBackToToday = false
        )
        assertEquals("9/14 · 周一", header.title)
        assertNull("导航态日期已在标题中, 不得再画第二份 9/14", header.rightText)
    }

    private val resNames = mapOf(
        R.string.today_today to "today_today",
        R.string.today_nav_back_to_today to "today_nav_back_to_today"
    )


    private fun widgetSource(name: String): File {
        var dir: File? = File(".").absoluteFile
        while (dir != null) {
            val f = File(dir, "app/src/main/java/com/imsx3d/classy/widget/$name")
            if (f.exists()) return f
            dir = dir.parentFile
        }
        error("$name not found")
    }

    @Test
    fun `WidgetBindingStore-onDeleted cleanup has matching nav store cleanup`() {
        val src = widgetSource("TodayWidget.kt").readText()
        val onDeletedBlock = src.substringAfter("override fun onDeleted")
        assertTrue("onDeleted 必须调 WidgetBindingStore.remove (兼容旧契约)",
            onDeletedBlock.contains("WidgetBindingStore.remove"))
        assertTrue("onDeleted 必须同时清今日导航状态",
            onDeletedBlock.contains("TodayDateNavStore.remove"))
    }

    @Test
    fun `push commit points guard against stale generations`() {
        val helper = widgetSource("RemoteViewsWidgetHelper.kt").readText()
        assertTrue("pushScrollable commit 前须校验世代号 (WidgetResizeCore.isStale)",
            helper.substringAfter("fun pushScrollable").contains("WidgetResizeCore.isStale"))
        assertTrue("renderAndPush commit 前也须校验 (WeekGrid 最小档 overflow 同样受益)",
            helper.substringAfter("fun renderAndPush").contains("WidgetResizeCore.isStale"))
        val today = widgetSource("TodayWidget.kt").readText()
        val pusher = widgetSource("CourseRowWidget.kt").readText()
        listOf("onUpdate", "onAppWidgetOptionsChanged", "handleNav").forEach { trigger ->
            val body = today.substringAfter("fun $trigger").take(1400)
            assertTrue("Today 的 $trigger 必须走 push()", body.contains("push(context"))
        }
        assertTrue("Today 的 push 必须委托 CourseRowPusher(SCOPE_TODAY)",
            today.contains("CourseRowPusher.push(") &&
                today.contains("CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY"))
        assertTrue("世代闸必须在 CourseRowPusher 里：渲染前 bump",
            pusher.contains("WidgetResizeCore.bump(id)"))
        assertTrue("世代闸必须在 CourseRowPusher 里：commit 前 isStale",
            pusher.contains("WidgetResizeCore.isStale"))
        val svc = widgetSource("ScrollStripService.kt").readText()
        assertTrue("条带工厂 onDataSetChanged 也须按世代丢弃过期重算",
            svc.contains("WidgetResizeCore"))
    }

    @Test
    fun `onDeleted clears resize generation for widget id reuse`() {
        val today = widgetSource("TodayWidget.kt").readText()
        assertTrue("onDeleted 必须清世代号 (widget id 被系统复用后旧世代不得干扰新实例)",
            today.contains("WidgetResizeCore.remove"))
    }
}
