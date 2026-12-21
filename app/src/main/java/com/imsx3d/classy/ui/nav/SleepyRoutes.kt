package com.imsx3d.classy.ui.nav

import kotlinx.serialization.Serializable
import androidx.navigation3.runtime.NavKey

@Serializable
sealed interface SleepyRoute : NavKey {
    @Serializable data object Main : SleepyRoute
    @Serializable data class AddCourse(val courseId: Long = NO_ID, val editing: Boolean = false,
        val prefill: com.imsx3d.classy.util.CourseGridPrefill? = null, val occurrenceWeek: Int? = null) : SleepyRoute
    @Serializable data object AllTables : SleepyRoute
    @Serializable data object CourseList : SleepyRoute
    @Serializable data object Semester : SleepyRoute
    @Serializable data class SemesterCourse(val courseId: Long) : SleepyRoute
    @Serializable data class EditTable(
        val tableId: Long = NO_ID,
        val pendingNew: Long = NO_ID,
        val prevDefault: Long = NO_ID,
    ) : SleepyRoute
    @Serializable data object Appearance : SleepyRoute
    @Serializable data class ScheduleBackground(val page: String = "Background") : SleepyRoute
    @Serializable data object SettingsHome : SleepyRoute
    @Serializable data object General : SleepyRoute
    @Serializable data object ScheduleDisplay : SleepyRoute
    @Serializable data object ControlGallery : SleepyRoute
    @Serializable data object Holiday : SleepyRoute
    @Serializable data object Export : SleepyRoute
    @Serializable data object Reminder : SleepyRoute
    @Serializable data object Guide : SleepyRoute
    @Serializable data object Welcome : SleepyRoute
    @Serializable data class GuideTopic(val topic: Int) : SleepyRoute
    @Serializable data object About : SleepyRoute
    @Serializable data object License : SleepyRoute
    @Serializable data object WidgetManagement : SleepyRoute
    @Serializable data class WidgetEdit(val widgetId: Int) : SleepyRoute
    @Serializable data object PeriodTables : SleepyRoute
    @Serializable data class PeriodEdit(val periodId: Long, val isNew: Boolean = false) : SleepyRoute

    companion object { const val NO_ID = -1L }
}

fun NavKey.holdsUnsavedInput(): Boolean = when (this) {
    is SleepyRoute.AddCourse, is SleepyRoute.EditTable, is SleepyRoute.PeriodEdit,
    SleepyRoute.Appearance, is SleepyRoute.ScheduleBackground, SleepyRoute.Reminder, SleepyRoute.Holiday,
    SleepyRoute.PeriodTables -> true
    is SleepyRoute.GuideTopic -> topic == 1
    else -> false
}
