package com.imsx3d.classy.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.rememberNavBackStack
import com.imsx3d.classy.data.entity.CourseEntity

class SleepyNavigator(
    val backStack: NavBackStack<NavKey>,
    val session: NavSession,
) {
    fun push(route: SleepyRoute) {
        if (backStack.lastOrNull() == route) return
        backStack.add(route)
    }

    fun pop(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    fun popToMain() {
        while (backStack.size > 1 && backStack.last() != SleepyRoute.Main) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun openAddCourse(courseId: Long = NavSession.NO_ID, editing: Boolean = false,
        prefill: com.imsx3d.classy.util.CourseGridPrefill? = null, occurrenceWeek: Int? = null) =
        push(SleepyRoute.AddCourse(courseId, editing, prefill, occurrenceWeek))
    fun openAllTables() = push(SleepyRoute.AllTables)
    fun openSemester() = push(SleepyRoute.Semester)
    fun openCourseList() = push(SleepyRoute.CourseList)
    fun openStudio(page: String = "Schemes") = push(SleepyRoute.ScheduleBackground(page))
    fun openAppearance() = push(SleepyRoute.Appearance)
    fun openSettings() = push(SleepyRoute.SettingsHome)
    fun openGeneral() = push(SleepyRoute.General)
    fun openScheduleDisplay() = push(SleepyRoute.ScheduleDisplay)
    fun openControlGallery() = push(SleepyRoute.ControlGallery)
    fun openHoliday() = push(SleepyRoute.Holiday)
    fun openExport() = push(SleepyRoute.Export)
    fun openReminder() = push(SleepyRoute.Reminder)
    fun openGuide() = push(SleepyRoute.Guide)
    fun openAbout() = push(SleepyRoute.About)
    fun openLicense() = push(SleepyRoute.License)
    fun openWidgetManagement() = push(SleepyRoute.WidgetManagement)
    fun openPeriodTables() = push(SleepyRoute.PeriodTables)
    fun openWidgetEdit(widgetId: Int) = push(SleepyRoute.WidgetEdit(widgetId))
    fun openPeriodEdit(periodId: Long, isNew: Boolean = false) =
        push(SleepyRoute.PeriodEdit(periodId, isNew))
    fun openEditTable(
        tableId: Long = NavSession.NO_ID,
        pendingNew: Long = NavSession.NO_ID,
        prevDefault: Long = NavSession.NO_ID,
    ) = push(SleepyRoute.EditTable(tableId, pendingNew, prevDefault))
    fun createPeriodTableAndEdit(newId: Long) = openPeriodEdit(newId, isNew = true)
}

@Composable
fun rememberSleepyNavigator(initial: SleepyRoute = SleepyRoute.Main): SleepyNavigator {
    val session: NavSession = viewModel()
    val backStack = rememberNavBackStack(*if (initial == SleepyRoute.Main) arrayOf<NavKey>(initial) else arrayOf<NavKey>(SleepyRoute.Main, initial))
    return remember(backStack, session) { SleepyNavigator(backStack, session) }
}

class NavSession : ViewModel() {
    var editingCourse: CourseEntity? by mutableStateOf(null)
        private set
    fun beginEditCourse(course: CourseEntity) { editingCourse = course }
    fun clearEditCourse() { editingCourse = null }
    companion object { const val NO_ID = SleepyRoute.NO_ID }
}
