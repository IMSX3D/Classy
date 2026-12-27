package com.imsx3d.classy.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.R
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.CourseCompletion
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.LocalDateTime

internal object CompletedWidgetCourses {
    private const val FILE = "widget_completed_view"
    fun isRevealed(context: Context, id: Int, date: LocalDate) =
        context.getSharedPreferences(FILE, 0).getString(id.toString(), null) == date.toString()
    fun toggle(context: Context, id: Int, date: LocalDate) {
        val revealed = isRevealed(context, id, date)
        context.getSharedPreferences(FILE, 0).edit {
            if (revealed) remove(id.toString()) else putString(id.toString(), date.toString())
        }
    }
    fun remove(context: Context, id: Int) {
        context.getSharedPreferences(FILE, 0).edit { remove(id.toString()) }
    }

    fun compactLabel(copy: Context, day: String, count: Int, tight: Boolean): android.text.SpannableString {
        val action = copy.getString(R.string.widget_completed_count, count)
        val text = if (tight) day + "\u2009" + action.replace(" ", "") else "$day\u2002$action"
        return android.text.SpannableString(text).apply {
            setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, day.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    fun bindCompact(views: RemoteViews, target: Int, copy: Context, day: String, count: Int,
        revealed: Boolean, titleColor: Int, tight: Boolean = false) {
        val arrow = if (revealed) R.drawable.widget_chevron_open else R.drawable.widget_chevron_closed
        views.setTextViewCompoundDrawablesRelative(target, 0, 0, arrow, 0)
        val label = compactLabel(copy, day, count, tight).apply {
            val flags = android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            setSpan(android.text.style.ForegroundColorSpan(titleColor), 0, day.length, flags)
        }
        views.setTextViewText(target, label)
    }

    fun footer(context: Context, views: RemoteViews, id: Int, count: Int, scheme: WidgetScheme,
        date: LocalDate = LocalDate.now(), prefix: String? = null) {
        views.setViewVisibility(R.id.widget_completed_footer, if (count > 0) View.VISIBLE else View.GONE)
        if (count <= 0) return
        val revealed = isRevealed(context, id, date)
        val action = context.getString(
            if (revealed) R.string.completed_courses_collapse else R.string.completed_courses_view, count)
        val label = if (prefix == null) action else "$prefix\n$action"
        views.setTextViewText(R.id.widget_completed_footer, label)
        views.setContentDescription(R.id.widget_completed_footer, label)
        views.setTextColor(R.id.widget_completed_footer,
            com.imsx3d.classy.util.CourseColorUtil.textColorOn(
                scheme.bg, scheme.isDark, scheme.onSurfaceVariant).toArgb())
        // The card already covers the footer. A second translucent fill would leave a band.
        val fill = if (WidgetBindingStore.transparency(context, id) == 0) scheme.bg.toArgb()
            else android.graphics.Color.TRANSPARENT
        views.setInt(R.id.widget_completed_footer, "setBackgroundColor", fill)
        views.setOnClickPendingIntent(R.id.widget_completed_footer, toggleIntent(context, id, date))
    }

    fun toggleIntent(context: Context, id: Int, date: LocalDate): PendingIntent {
        val intent = Intent(context, CompletedWidgetCoursesReceiver::class.java).apply {
            data = Uri.parse("classy://completed/$id/$date")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            putExtra("date", date.toString())
        }
        return PendingIntent.getBroadcast(context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

class CompletedWidgetCoursesReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val date = runCatching { LocalDate.parse(intent.getStringExtra("date")) }.getOrNull() ?: return
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID || date != LocalDate.now()) return
        val manager = AppWidgetManager.getInstance(context)
        val twoDay = manager.getAppWidgetInfo(id)?.provider?.className == TwoDayWidgetReceiver::class.java.name
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeout(9_000) {
                    val app = context.applicationContext
                    if (twoDay) TwoDayColumnsPusher.toggleCompleted(app, manager, id, date)
                    else CourseRowPusher.toggleCompleted(app, manager, id, date)
                }
            }
            catch (error: Exception) { android.util.Log.w("CompletedWidgetCourses", "Widget refresh deferred", error) }
            finally { pending.finish() }
        }
    }
}

internal fun WidgetData.withCompletionPolicy(context: Context, id: Int, now: LocalDateTime = LocalDateTime.now()): WidgetData {
    val partition = CourseCompletion.partition(courses, date, timeJson, now, AppPrefs.isCollapseCompleted(context))
    return copy(courses = if (CompletedWidgetCourses.isRevealed(context, id, date)) courses else partition.visible,
        completedCount = partition.collapsed.size)
}

internal fun DayData.withCompletionPolicy(context: Context, id: Int, now: LocalDateTime): DayData {
    val partition = CourseCompletion.partition(courses, date, timeJson, now, AppPrefs.isCollapseCompleted(context))
    return copy(courses = if (CompletedWidgetCourses.isRevealed(context, id, date)) courses else partition.visible,
        completedCount = partition.collapsed.size)
}

internal fun TwoDayData.withCompletionPolicy(context: Context, id: Int, now: LocalDateTime = LocalDateTime.now()) =
    copy(days = days.map { it.withCompletionPolicy(context, id, now) })
internal fun WeekData.withCompletionPolicy(context: Context, id: Int, now: LocalDateTime = LocalDateTime.now()) =
    copy(days = days.map { it.withCompletionPolicy(context, id, now) },
        compactWindow = compactWindow.map { it.withCompletionPolicy(context, id, now) })
