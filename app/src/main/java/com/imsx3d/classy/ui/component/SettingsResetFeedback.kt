package com.imsx3d.classy.ui.component

import android.content.Context
import android.widget.Toast
import com.imsx3d.classy.R
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.PreferenceGroup
import kotlinx.coroutines.CancellationException

internal enum class ResetResult { Restored, Unchanged, Failed }

internal fun <T> checkedReset(read: () -> T, write: () -> Unit, accepted: (T) -> Boolean): ResetResult {
    return try {
        val before = read()
        write()
        val after = read()
        when {
            !accepted(after) -> ResetResult.Failed
            before == after -> ResetResult.Unchanged
            else -> ResetResult.Restored
        }
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: Exception) {
        ResetResult.Failed
    }
}

internal object SettingsResetFeedback {
    private var latest: Toast? = null

    fun show(context: Context, result: ResetResult, draft: Boolean = false): Boolean {
        val label = when (result) {
            ResetResult.Restored -> if (draft) R.string.reset_draft_updated else R.string.settings_reset_done
            ResetResult.Unchanged -> if (draft) R.string.reset_draft_unchanged else R.string.reset_already_default
            ResetResult.Failed -> R.string.reset_action_failed
        }
        latest?.cancel()
        latest = Toast.makeText(context.applicationContext, context.getString(label), Toast.LENGTH_SHORT)
            .also { it.show() }
        return result != ResetResult.Failed
    }

    fun preferences(context: Context, group: PreferenceGroup?, write: () -> Unit): Boolean {
        val result = preferenceReset(context, group, write)
        return show(context, result)
    }
}

internal fun preferenceReset(context: Context, group: PreferenceGroup?, write: () -> Unit): ResetResult {
    val groups = group?.let { listOf(it) } ?: PreferenceGroup.entries
    var cleared = false
    return checkedReset(
        read = {
            groups.map { effectiveValues(context, it) } to
                (group == null && AppPrefs.hasExtraResetValues(context))
        },
        write = {
            write()
            cleared = AppPrefs.resetKeysCleared(context, group)
        },
        accepted = { cleared },
    )
}

private fun effectiveValues(c: Context, group: PreferenceGroup): List<Any?> = with(AppPrefs) {
    when (group) {
        PreferenceGroup.Start -> listOf(getStartView(c))
        PreferenceGroup.Grid -> listOf(isCourseTitleCentered(c), getGridSubInfo(c), getGridScale(c),
            getGridRowScale(c), isGridAdaptiveHeight(c), getGridCornerRatio(c))
        PreferenceGroup.Week -> listOf(getDisplayMode(c), getWeekScale(c), isWeekTwoColumn(c), isWeekHideEmptyDays(c))
        PreferenceGroup.Days -> listOf(getVisibleDays(c), getWeekendVisibility(c), isShowDate(c))
        PreferenceGroup.HolidayDisplay -> listOf(isHolidayGreyHoliday(c), getHolidayStyle(c))
        PreferenceGroup.GridLab -> listOf(isGridAutoHideEmptyEvening(c), getGridEveningStart(c), isGridPinchZoom(c))
        PreferenceGroup.Theme -> listOf(getThemeKey(c), getThemeMode(c), getSceneAccentStyle(c))
        PreferenceGroup.CourseDisplay -> listOf(getCourseAppearance(c), getShowCurrentCourse(c), getPeriodAxisStyle(c),
            getCourseTimeMode(c), getGridDividerMode(c), isCollapseCompleted(c), getCompletedGridMode(c))
        PreferenceGroup.Material -> listOf(getDockMaterialChoice(c), getDockClarity(c), isDockThemeTint(c),
            getFrostedFinish(c), isReduceTransparency(c))
        PreferenceGroup.Navigation -> listOf(getNavigationPosition(c), isShowNavigationAddButton(c))
        PreferenceGroup.CourseColors -> listOf(getCourseColorParams(c))
        PreferenceGroup.FontSize -> listOf(getAppFontSize(c))
        PreferenceGroup.General -> listOf(isHapticsEnabled(c), isHighRefresh(c))
        PreferenceGroup.Language -> listOf(getLanguage(c))
        PreferenceGroup.Updates -> listOf(isUpdateCheckEnabled(c), updateChannel(c))
        PreferenceGroup.Reminders -> listOf(hasNonDefaultReminderSettings(c))
        PreferenceGroup.Widgets -> listOf(isWidgetShowTableName(c), isCourseTitleCentered(c, widget = true),
            isWidgetUseAlias(c), isWidgetColorless(c), isWidgetSeparator(c), isVertPunctReplace(c), isNearestBusyDay(c))
    }
}
