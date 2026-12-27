package com.imsx3d.classy.widget

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.ClassyShapes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.CourseColorUtil
import com.imsx3d.classy.util.CourseDisplayUtil
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.TimeTableUtils
import com.imsx3d.classy.util.WeekDisplayStatus
import java.time.LocalDate
import kotlin.math.roundToInt

// RemoteViews cannot install a custom outline provider. Paint the continuous
// silhouette into the surface itself, including when the launcher takes a snapshot.
internal fun Canvas.drawWidgetSurface(
    w: Int, h: Int, density: Float, shortestSideDp: Float, maxRadiusDp: Float, paint: Paint,
) {
    // Choose the design step before pixel rounding. At 470 dpi a 60dp edge becomes 176px (59.91dp).
    val radius = minOf(ClassyShapes.fitRadius(shortestSideDp.dp), maxRadiusDp.dp)
    val outline = ClassyShapes.rounded(radius).createOutline(
        Size(w.toFloat(), h.toFloat()), LayoutDirection.Ltr, Density(density))
    drawPath(Path().apply { addOutline(outline) }.asAndroidPath(), paint)
}

private fun widgetCornerPx(context: Context) = context.resources.getDimension(R.dimen.widget_corner_radius)

internal enum class CourseWidget(val maxRadiusDp: Float) {
    NEAREST(16f), TODAY(24f), TWO_DAY(28f),
}

object WidgetBitmapRenderers {

    data class Scheme(
        val bg: Int,
        val primary: Int,
        val primaryContainer: Int,
        val onPrimaryContainer: Int,
        val onSurface: Int,
        val onSurfaceVariant: Int,
        val surfaceContainer: Int,
        val surfaceVariant: Int,
        val isDark: Boolean
    )

    private fun scheme(context: Context, themeKey: String, isDark: Boolean): Scheme {
        val s = resolveSchemePublic(context, themeKey, isDark)
        fun androidx.compose.ui.graphics.Color.toIntArgb(): Int =
            (0xFF shl 24) or ((this.red * 255).toInt() shl 16) or
                ((this.green * 255).toInt() shl 8) or (this.blue * 255).toInt()
        return Scheme(
            bg = s.bg.toIntArgb(),
            primary = s.primary.toIntArgb(),
            primaryContainer = s.primaryContainer.toIntArgb(),
            onPrimaryContainer = s.onPrimaryContainer.toIntArgb(),
            onSurface = s.onSurface.toIntArgb(),
            onSurfaceVariant = s.onSurfaceVariant.toIntArgb(),
            surfaceContainer = s.surfaceContainer.toIntArgb(),
            surfaceVariant = s.surfaceVariant.toIntArgb(),
            isDark = isDark
        )
    }


    private val dayLabels = arrayOf("", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    private fun drawCourse(
        c: Canvas, p: Paint, course: CourseEntity, timeJson: String, x: Float, y: Float, w: Float, h: Float,
        scheme: Scheme, density: Float, fontSizeSp: Float = 11f, colorless: Boolean = false,
        displayMode: String = "node",
        groupRows: List<CourseEntity> = listOf(course),
        useAlias: Boolean = false,
        courseColors: WidgetCourseColors, date: LocalDate, copy: Context
    ) {
        val skin = courseColors.onDate(course,date,timeJson)
        val textColor = skin.ink.toArgb()
        val pad = (3f * density).coerceAtLeast(1f)
        drawWidgetCourseSurface(c,RectF(x,y,x+w,y+h),skin,density,8f*density,
            courseColors.progress(course,date,timeJson))

        val timeStr = if (displayMode == "time" && timeJson.isNotBlank()) {
            TimeTableUtils.courseTimeString(
                courseStartNode = course.startNode,
                courseStep = course.step,
                timeJson = timeJson,
                ownTime = course.ownTime,
                startTime = course.startTime,
                endTime = course.endTime
            ) ?: course.shortNodeString(copy)
        } else {
            course.shortNodeString(copy)
        }
        val hasMeta = timeStr.isNotBlank() || course.room.isNotBlank()

        val nameSize = fontSizeSp * density
        val metaSize = (fontSizeSp - 2f) * density
        val lineGap = 2f * density

        p.textSize = metaSize
        val metaLines = if (hasMeta) {
            courseMetaLines(
                measure = { t -> p.measureText(t) },
                maxWidth = w - pad * 2,
                timeStr = timeStr,
                room = course.room
            )
        } else emptyList()

        p.textSize = nameSize
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.isAntiAlias = true
        val fmName = p.fontMetrics
        val nameH = fmName.descent - fmName.ascent

        var metaH = 0f
        var fmMeta: Paint.FontMetrics? = null
        if (metaLines.isNotEmpty()) {
            p.textSize = metaSize
            fmMeta = p.fontMetrics
            metaH = fmMeta!!.descent - fmMeta.ascent
        }
        val metaLineCount = metaLines.size
        val metaBlockH = if (metaLineCount > 0) (metaLineCount - 1) * (metaH + lineGap) + metaH else 0f

        val totalH = nameH + (if (metaLineCount > 0) lineGap + metaBlockH else 0f)
        val blockTop = y + (h - totalH) / 2f

        p.textSize = nameSize
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.color = textColor
        val name = CourseDisplayUtil.displayName(course, useAlias)
        val maxWidth = w - pad * 2
        val displayName = if (p.measureText(name) > maxWidth) {
            var n = name
            while (n.isNotEmpty() && p.measureText("$n…") > maxWidth) n = n.dropLast(1)
            "$n…"
        } else name
        c.drawText(displayName, x + pad, blockTop - fmName.ascent, p)

        if (metaLines.isNotEmpty()) {
            p.textSize = metaSize
            p.typeface = Typeface.DEFAULT
            p.color = textColor
            var my = blockTop + nameH + lineGap
            for (line in metaLines) {
                c.drawText(ellipsize(p, line, maxWidth), x + pad, my - fmMeta!!.ascent, p)
                my += metaH + lineGap
            }
        }
    }

    fun renderToday(
        context: Context, data: WidgetData, wDp: Float, hDp: Float,
        variant: WidgetVariant = WidgetVariant.REGULAR,
        emptyHeader: Boolean = false,
        headerSpace: Boolean = false,
        showBackToToday: Boolean = true,
        visibleCourses: List<com.imsx3d.classy.data.entity.CourseEntity>? = null
    ): Bitmap = renderTodayRegular(
        context, data, wDp, hDp, emptyHeader, headerSpace, showBackToToday,
        visibleCourses
    )

    fun todayCompactTexts(context: Context, data: WidgetData): List<String> {
        val copy = widgetCopyContext(context)
        return todayCompactTexts({ resId -> copy.getString(resId) }, AppPrefs.isWidgetUseAlias(context), data)
    }

    fun todayCompactTexts(resolve: (Int) -> String, data: WidgetData): List<String> =
        todayCompactTexts(resolve, useAlias = false, data = data)

    fun todayCompactTexts(resolve: (Int) -> String, useAlias: Boolean, data: WidgetData): List<String> {
        if (!data.hasTable) return listOf(resolve(R.string.widget_create_schedule))
        if (data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE) {
            val statusRes = if (data.semesterStatus == DateUtils.SemesterStatus.BEFORE_START)
                R.string.semester_not_started else R.string.semester_ended
            return listOf(resolve(statusRes))
        }
        if (data.courses.isEmpty()) return listOf(resolve(R.string.today_no_course))
        return data.courses.map { CourseDisplayUtil.displayName(it, useAlias) }
    }

    data class TodayHeaderParts(
        val title: String,
        val rightText: String?,
        val rightIsAction: Boolean
    )

    fun todayHeaderParts(
        data: WidgetData, dayName: String, showDate: Boolean,
        resolve: (Int) -> String,
        showBackToToday: Boolean = true,
        weekDisplayStatus: WeekDisplayStatus = data.weekDisplayStatus
    ): TodayHeaderParts {
        val statusText = when (weekDisplayStatus) {
            WeekDisplayStatus.NEAREST_BUSY_DAY -> resolve(R.string.schedule_nearest_busy_day)
            WeekDisplayStatus.NORMAL -> null
        }
        val title = if (data.isToday) "${resolve(R.string.today_today)} · $dayName"
                    else "${data.dateLabel} · $dayName"
        val displayTitle = statusText?.let { "$it · $dayName" } ?: title
        return if (!data.isToday && showBackToToday) {
            TodayHeaderParts(displayTitle, resolve(R.string.today_nav_back_to_today), true)
        } else if (showDate && data.isToday) {
            TodayHeaderParts(displayTitle, data.dateLabel, false)
        } else {
            TodayHeaderParts(displayTitle, null, false)
        }
    }

    private fun ellipsize(p: Paint, text: String, maxW: Float): String {
        if (p.measureText(text) <= maxW) return text
        var t = text
        while (t.isNotEmpty() && p.measureText("$t…") > maxW) t = t.dropLast(1)
        return "$t…"
    }

    private fun ellipsizeBy(measure: (String) -> Float, text: String, maxW: Float): String {
        if (measure(text) <= maxW) return text
        var t = text
        while (t.isNotEmpty() && measure("$t…") > maxW) t = t.dropLast(1)
        return "$t…"
    }

    private fun drawCourseCountChip(
        canvas: Canvas, paint: Paint, copy: Context, count: Int, left: Float, top: Float,
        columnWidth: Float, height: Float, density: Float, scheme: Scheme
    ) {
        paint.textSize = 9f * density
        val maxChipWidth = columnWidth - 2f * density
        val fullText = widgetCourseCountText(copy, count)
        val text = if (paint.measureText(fullText) + 6f * density <= maxChipWidth) fullText else count.toString()
        val textWidth = paint.measureText(text)
        if (textWidth > maxChipWidth) return
        val chipWidth = (textWidth + 12f * density).coerceAtMost(maxChipWidth)
        val chipLeft = left + (columnWidth - chipWidth) / 2f
        paint.color = scheme.surfaceVariant
        canvas.drawRoundRect(RectF(chipLeft, top, chipLeft + chipWidth, top + height), 50f, 50f, paint)
        paint.color = scheme.onSurfaceVariant
        val metrics = paint.fontMetrics
        val baseline = top + (height - (metrics.descent - metrics.ascent)) / 2f - metrics.ascent
        canvas.drawText(text, left + (columnWidth - textWidth) / 2f, baseline, paint)
    }

    private fun renderTodayRegular(
        context: Context, data: WidgetData, wDp: Float, hDp: Float,
        emptyHeader: Boolean,
        headerSpace: Boolean,
        showBackToToday: Boolean = true,
        visibleCourses: List<com.imsx3d.classy.data.entity.CourseEntity>? = null
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val w = (wDp * density).toInt()
        val h = (hDp * density).toInt()
        val s = scheme(context, data.themeKey, data.isDark)
        val courseColors = WidgetCourseColors(context,data.colorCourses,s.isDark,androidx.compose.ui.graphics.Color(s.primary))
        val colorless = AppPrefs.isWidgetColorless(context)
        val useAlias = AppPrefs.isWidgetUseAlias(context)
        val displayMode = AppPrefs.getDisplayMode(context)
        val showDate = AppPrefs.isShowDate(context)
        val ctx = widgetCopyContext(context)

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(c)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.color = s.bg
        canvas.drawWidgetSurface(w, h, density, minOf(wDp, hDp), CourseWidget.TODAY.maxRadiusDp, p)

        val pad = 10f * density
        var y = pad

        if (!emptyHeader) {
            val header = todayHeaderParts(
                data, widgetWeekdayText(ctx, data.date), showDate,
                resolve = { ctx.getString(it) },
                showBackToToday = showBackToToday
            )
            val titleX = pad
            val rightX = w - pad
            p.color = s.primary
            p.textSize = 13f * density
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(
                ellipsize(p, header.title, (rightX - 4f * density - titleX).coerceAtLeast(40f * density)),
                titleX, y + 13f * density, p
            )
            if (header.rightText != null) {
                if (header.rightIsAction) {
                    p.color = s.primary
                    p.textSize = 11f * density
                    p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                } else {
                    p.color = s.onSurfaceVariant
                    p.textSize = 12f * density
                    p.typeface = Typeface.DEFAULT
                }
                val rw = p.measureText(header.rightText)
                canvas.drawText(header.rightText, rightX - rw, y + 13f * density, p)
            }
        }

        if (!headerSpace) y += 20f * density

        if (!data.hasTable) {
            p.color = s.onSurface
            p.textSize = 15f * density
            canvas.drawText(ctx.getString(R.string.widget_create_schedule), pad, y + 15f * density, p)
            return bmp.apply { eraseColor(Color.TRANSPARENT); Canvas(this).drawBitmap(c, 0f, 0f, null) }
        }

        if (data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE) {
            val statusRes = if (data.semesterStatus == DateUtils.SemesterStatus.BEFORE_START)
                R.string.semester_not_started else R.string.semester_ended
            p.color = s.onSurface
            p.textSize = 15f * density
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(ctx.getString(statusRes), pad, y + 15f * density, p)
            y += 22f * density
            p.color = s.onSurfaceVariant
            p.textSize = 11f * density
            p.typeface = Typeface.DEFAULT
            canvas.drawText(ctx.getString(R.string.today_semester_out_hint), pad, y + 11f * density, p)
            return bmp.apply { eraseColor(Color.TRANSPARENT); Canvas(this).drawBitmap(c, 0f, 0f, null) }
        }

        if (data.courses.isEmpty()) {
            p.color = s.onSurface
            p.textSize = 16f * density
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(ctx.getString(R.string.today_no_course), pad, y + 16f * density, p)
            y += 22f * density
            p.color = s.onSurfaceVariant
            p.textSize = 12f * density
            p.typeface = Typeface.DEFAULT
            canvas.drawText(ctx.getString(R.string.today_rest), pad, y + 12f * density, p)
            return bmp.apply { eraseColor(Color.TRANSPARENT); Canvas(this).drawBitmap(c, 0f, 0f, null) }
        }


        val rowH = 30f * density
        val rowGap = 4f * density
        val rowW = w - pad * 2

        val laneRows = com.imsx3d.classy.util.ConflictLayoutEngine.weekLaneRows(data.courses, data.timeJson)
        val sepColor = (s.onSurface and 0x00FFFFFF) or 0x4D000000
        val stackGap = 3f * density
        val spans = TodayRowGeometry.rowSpans(visibleCourses ?: data.courses, headerSpace, data.timeJson)
        spans.forEach { span ->
            val row = span.row
            val y = span.topDp * density
            if (row.laneCount == 1) {
                drawCourse(canvas, p, row.courses[0], data.timeJson, pad, y, rowW, rowH, s, density,
                    fontSizeSp = 11f, colorless = colorless, displayMode = displayMode,
                    groupRows = data.courses.filter { it.groupId == row.courses[0].groupId },
                    useAlias = useAlias, courseColors = courseColors, date = data.date, copy = ctx)
            } else {
                val laneGap = 5f * density
                val laneW = (rowW - laneGap * (row.laneCount - 1)) / row.laneCount
                val laneRowTotalH = (span.bottomDp - span.topDp) * density
                repeat(row.laneCount) { li ->
                    val laneX = pad + li * (laneW + laneGap)
                    if (li > 0) {
                        val sepX = laneX - laneGap / 2f
                        val keepColor = p.color
                        p.color = sepColor
                        canvas.drawRect(sepX - 0.5f * density, y, sepX + 0.5f * density,
                            y + laneRowTotalH, p)
                        p.color = keepColor
                    }
                    val laneCourses = row.courses.filter { row.laneOf[it.id] == li }
                    var ly = y
                    laneCourses.forEachIndexed { ci, laneCourse ->
                        drawCourse(canvas, p, laneCourse, data.timeJson, laneX, ly, laneW, rowH, s, density,
                            fontSizeSp = 10f, colorless = colorless, displayMode = displayMode,
                            groupRows = data.courses.filter { it.groupId == laneCourse.groupId },
                            useAlias = useAlias, courseColors = courseColors, date = data.date, copy = ctx)
                        ly += rowH
                        if (ci < laneCourses.size - 1) ly += stackGap
                    }
                }
            }
        }


        return bmp.apply { eraseColor(Color.TRANSPARENT); Canvas(this).drawBitmap(c, 0f, 0f, null) }
    }

    fun todayContentHeightDp(data: WidgetData, headerSpace: Boolean = false): Float {
        if (!data.hasTable) return TodayRowGeometry.contentTopDp(headerSpace) + 20f
        if (data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE)
            return TodayRowGeometry.contentTopDp(headerSpace) + 22f + 14f
        if (data.courses.isEmpty()) return TodayRowGeometry.contentTopDp(headerSpace) + 22f + 14f
        return TodayRowGeometry.contentHeightDp(data.courses, headerSpace, data.timeJson)
    }


    const val NAV_BUTTON_W_DP = 40f
    const val NAV_BUTTON_H_DP = 28f
    const val NAV_HEADER_H_DP = 36f


    fun renderNavRefresh(context: Context, data: WidgetData): Bitmap {
        val density = context.resources.displayMetrics.density
        val w = (NAV_BUTTON_W_DP * density).toInt()
        val h = (NAV_BUTTON_H_DP * density).toInt()
        val s = scheme(context, data.themeKey, data.isDark)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.color = s.surfaceVariant
        c.drawRoundRect(RectF(4f * density, 3f * density, w - 4f * density, h - 3f * density),
            7f * density, 7f * density, p)

        val cx = w / 2f
        val cy = h / 2f
        val r = 5.5f * density
        val arcRect = RectF(cx - r, cy - r, cx + r, cy + r)
        p.color = s.onSurfaceVariant
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f * density
        p.strokeCap = Paint.Cap.ROUND
        c.drawArc(arcRect, -90f, 270f, false, p)

        val tipX = cx
        val tipY = cy - r
        val path = android.graphics.Path().apply {
            moveTo(tipX + 3.5f * density, tipY - 1f * density)
            lineTo(tipX - 2.5f * density, tipY - 1f * density)
            lineTo(tipX, tipY + 3f * density)
            close()
        }
        p.style = Paint.Style.FILL
        c.drawPath(path, p)
        return bmp
    }

    const val NAV_CAPSULE_H_DP = 20f
    const val NAV_CAPSULE_MIN_W_DP = 30f


    data class TodayNavHeaderColors(val title: Int, val action: Int, val bg: Int)


    fun twoDayCompactTexts(context: Context, data: TwoDayData): List<String> {
        val copy = widgetCopyContext(context)
        return twoDayCompactTexts({ resId -> copy.getString(resId) }, AppPrefs.isWidgetUseAlias(context), data)
    }

    fun twoDayCompactTexts(resolve: (Int) -> String, data: TwoDayData): List<String> =
        twoDayCompactTexts(resolve, useAlias = false, data = data)

    fun twoDayCompactTexts(resolve: (Int) -> String, useAlias: Boolean, data: TwoDayData): List<String> {
        if (!data.hasTable || data.days.isEmpty()) return listOf(resolve(R.string.widget_create_schedule))
        if (data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE) {
            val statusRes = if (data.semesterStatus == DateUtils.SemesterStatus.BEFORE_START)
                R.string.semester_not_started else R.string.semester_ended
            return listOf(resolve(statusRes))
        }
        val today = data.days.first()
        if (today.courses.isEmpty()) return listOf(resolve(R.string.no_course))
        return data.days.flatMap { it.courses }.map { CourseDisplayUtil.displayName(it, useAlias) }
    }

    fun twoDayContentHeightDp(data: TwoDayData): Float {
        var h = 12f
        if (!data.hasTable || data.days.isEmpty()) return h + 20f
        if (data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE) return h + 22f + 14f
        val colH = data.days.maxOf { day ->
            if (day.courses.isEmpty()) return@maxOf 20f + 16f
            var cy = 20f
            val rows = com.imsx3d.classy.util.ConflictLayoutEngine.weekLaneRows(day.courses, day.timeJson)
            rows.forEach { row ->
                if (row.laneCount == 1) {
                    cy += 36f + 6f
                } else {
                    val maxStack = row.courses.groupBy { row.laneOf[it.id] }.values
                        .maxOf { it.size }.coerceAtLeast(1)
                    cy += maxStack * 36f + (maxStack - 1) * 3f + 6f
                }
            }
            cy
        }
        h += colH + 12f
        return h
    }

    fun weekListContentHeightDp(context: Context, data: WeekData): Float {
        val outerPad = 6f
        if (!data.hasTable) return outerPad * 2 + 20f
        val visibleDays = data.resolvedVisibleDays(context)
        val shownDays = if (visibleDays.isEmpty()) data.days
            else data.days.filter { it.dayOfWeek in visibleDays }.sortedBy { it.dayOfWeek }
        if (shownDays.isEmpty()) return outerPad * 2 + 20f
        val statusH = if (data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE) 16f else 0f
        val colH = shownDays.maxOf { day ->
            var cy = statusH + 12f + 14f
            if (day.courses.isNotEmpty()) {
                cy += 14f + 6f
                cy += day.courses.size * 16f + (day.courses.size - 1) * 3f
            }
            cy
        }
        return outerPad * 2 + colH
    }

    fun weekViewContentHeightDp(
        context: Context, data: WeekData, wDp: Float,
        maxCoursesPerDay: Int = Int.MAX_VALUE
    ): Float {
        val outerPad = 6f
        if (!data.hasTable) return outerPad * 2 + 20f
        val visibleDays = data.resolvedVisibleDays(context)
        val shownDays = if (visibleDays.isEmpty()) data.days
            else data.days.filter { it.dayOfWeek in visibleDays }.sortedBy { it.dayOfWeek }
        if (shownDays.isEmpty()) return outerPad * 2 + 20f
        val statusH = if (data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE) 16f else 0f
        val density = context.resources.displayMetrics.density
        val p = android.graphics.Paint().apply {
            textSize = 9f * density
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.NORMAL)
        }
        val fm = p.fontMetrics
        val lineH = (fm.descent - fm.ascent) / density
        val colGap = 4f
        val colW = (wDp - outerPad * 2 - colGap * (shownDays.size - 1)) / shownDays.size
        val textPad = 4f
        val maxTextWidth = colW - textPad * 2
        val colH = shownDays.maxOf { day ->
            var cy = statusH + 12f + 14f
            if (day.courses.isNotEmpty()) {
                cy += 14f + 4f
                val useAlias = AppPrefs.isWidgetUseAlias(context)
                day.courses.take(maxCoursesPerDay).forEachIndexed { idx, course ->
                    val name = CourseDisplayUtil.displayName(course, useAlias)
                    val lines = wrapMax2Lines(name, p, maxTextWidth * density)
                    cy += lines.size * lineH
                    cy += 3f
                    if (idx < day.courses.size - 1) {
                    }
                }
            }
            cy
        }
        return outerPad * 2 + colH
    }

    private fun renderWeekListCompact(
        context: Context, data: WeekData, wDp: Float, hDp: Float,
        visibleByCol: List<List<com.imsx3d.classy.data.entity.CourseEntity>?>?,
        footerByCol: List<String?>?
    ): Bitmap {
        val todayDow = LocalDate.now().dayOfWeek.value
        val visibleDays = data.resolvedVisibleDays(context)
        val compactData = data.copy(days = compactShownDays(data, visibleDays, todayDow))
        return renderWeekListRegular(context, compactData, wDp, hDp, visibleByCol, footerByCol)
    }

    fun renderWeekList(
        context: Context, data: WeekData, wDp: Float, hDp: Float,
        variant: WidgetVariant = WidgetVariant.REGULAR,
        visibleByCol: List<List<com.imsx3d.classy.data.entity.CourseEntity>?>? = null,
        footerByCol: List<String?>? = null
    ): Bitmap {
        if (variant == WidgetVariant.SMALL && wDp < 150f) {
            return renderWeekListCompact(context, data, wDp, hDp, visibleByCol, footerByCol)
        }
        return renderWeekListRegular(context, data, wDp, hDp, visibleByCol, footerByCol)
    }

    private fun renderWeekListRegular(
        context: Context, data: WeekData, wDp: Float, hDp: Float,
        visibleByCol: List<List<com.imsx3d.classy.data.entity.CourseEntity>?>?,
        footerByCol: List<String?>?
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val copy = widgetCopyContext(context)
        val w = (wDp * density).toInt()
        val h = (hDp * density).toInt()
        val s = scheme(context, data.themeKey, data.isDark)
        val courseColors = WidgetCourseColors(context,data.colorCourses,s.isDark,androidx.compose.ui.graphics.Color(s.primary))
        val colorless = AppPrefs.isWidgetColorless(context)
        val useAlias = AppPrefs.isWidgetUseAlias(context)
        val visibleDays = data.resolvedVisibleDays(context)
        val shownDays = if (visibleDays.isEmpty()) data.days
            else data.days.filter { it.dayOfWeek in visibleDays }.sortedBy { it.dayOfWeek }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(c)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.color = s.bg
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()),
            widgetCornerPx(context), widgetCornerPx(context), p)

        val outerPad = 6f * density
        val innerW = w - outerPad * 2
        val innerH = h - outerPad * 2

        if (!data.hasTable || shownDays.isEmpty()) {
            p.color = s.onSurface
            p.textSize = 15f * density
            canvas.drawText(SleepyApp.get().getString(R.string.widget_create_schedule),
                outerPad, outerPad + 15f * density, p)
            return bmp.apply { eraseColor(Color.TRANSPARENT); Canvas(this).drawBitmap(c, 0f, 0f, null) }
        }

        val todayDow = LocalDate.now().dayOfWeek.value
        val colGap = 4f * density
        val dayCount = shownDays.size
        val colW = (innerW - colGap * (dayCount - 1)) / dayCount

        var colTop = outerPad
        if (data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE) {
            val statusRes = if (data.semesterStatus == DateUtils.SemesterStatus.BEFORE_START)
                R.string.semester_not_started else R.string.semester_ended
            p.color = s.onSurfaceVariant
            p.textSize = 10f * density
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val statusText = SleepyApp.get().getString(statusRes)
            val stw = p.measureText(statusText)
            canvas.drawText(statusText, (w - stw) / 2f, outerPad + 10f * density, p)
            colTop = outerPad + 16f * density
        }

        for (i in shownDays.indices) {
            val day = shownDays[i]
            val x = outerPad + i * (colW + colGap)
            val isToday = DateUtils.isDateToday(day.date)
            val cardBg = if (isToday) s.primaryContainer else s.surfaceContainer

            p.color = cardBg
            canvas.drawRoundRect(RectF(x, colTop, x + colW, outerPad + innerH),
                14f * density, 14f * density, p)

            var cy = colTop + 12f * density

            p.color = if (isToday) s.onPrimaryContainer else s.onSurface
            p.textSize = 12f * density
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val title = dayLabels[day.dayOfWeek]
            val tw = p.measureText(title)
            canvas.drawText(title, x + (colW - tw) / 2, cy, p)
            cy += 14f * density

            if (day.courses.isNotEmpty()) {
                val chipH = 14f * density
                drawCourseCountChip(canvas, p, copy, day.courses.size, x, cy, colW, chipH, density, s)
                cy += chipH + 6f * density

                p.textSize = 9f * density
                p.typeface = Typeface.DEFAULT
                val coursePad = 3f * density
                val courseRowH = 16f * density
                val courseGap = 3f * density
                (visibleByCol?.getOrNull(i) ?: day.courses).forEachIndexed { idx, course ->
                    val name = CourseDisplayUtil.displayName(course, useAlias)
                    val skin = courseColors.onDate(course,day.date,day.timeJson)
                    drawWidgetCourseSurface(canvas,RectF(x+coursePad,cy,x+colW-coursePad,cy+courseRowH),
                        skin,density,4f*density,courseColors.progress(course,day.date,day.timeJson))
                    p.color = skin.ink.toArgb()
                    p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    val maxTextWidth = colW - coursePad * 2 - 4f * density
                    val displayName = if (p.measureText(name) > maxTextWidth) {
                        var n = name
                        while (n.isNotEmpty() && p.measureText("$n…") > maxTextWidth) n = n.dropLast(1)
                        "$n…"
                    } else name
                    val fm = p.fontMetrics
                    val textBaseline = cy + (courseRowH - (fm.descent - fm.ascent)) / 2f - fm.ascent
                    canvas.drawText(displayName, x + coursePad + 2f * density, textBaseline, p)
                    p.typeface = Typeface.DEFAULT
                    cy += courseRowH + courseGap
                }
                footerByCol?.getOrNull(i)?.let { more ->
                    p.color = s.onSurfaceVariant
                    p.textSize = 9f * density
                    p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    val mw = p.measureText(more)
                    canvas.drawText(more, x + (colW - mw) / 2f, cy + 11f * density, p)
                    p.typeface = Typeface.DEFAULT
                }
            }
        }

        return bmp.apply { eraseColor(Color.TRANSPARENT); Canvas(this).drawBitmap(c, 0f, 0f, null) }
    }

    fun compactShownDays(data: WeekData, visibleDays: Set<Int>, todayDow: Int): List<DayData> {
        if (data.compactWindow.isNotEmpty()) {
            val win = if (visibleDays.isEmpty()) data.compactWindow
                else data.compactWindow.filter { it.dayOfWeek in visibleDays }.ifEmpty { data.compactWindow }
            return win.sortedBy { it.date }
        }
        val pool = if (visibleDays.isEmpty()) data.days
            else data.days.filter { it.dayOfWeek in visibleDays }
        val dows = weekViewCompactColumns(data.copy(days = pool), todayDow)
        return data.days.filter { it.dayOfWeek in dows }.sortedBy { it.dayOfWeek }
    }

    fun compactWindowDates(today: LocalDate, todayFirst: Boolean): List<LocalDate> =
        if (todayFirst) listOf(today, today.plusDays(1), today.plusDays(2))
        else listOf(today.minusDays(1), today, today.plusDays(1))

    fun weekViewCompactColumns(data: WeekData, todayDow: Int, maxColumns: Int = 3): List<Int> {
        val pool = data.days.filter { it.courses.isNotEmpty() }.map { it.dayOfWeek }
            .ifEmpty { data.days.map { it.dayOfWeek } }
            .toMutableList()
        if (todayDow !in pool) pool.add(todayDow)
        return pool.sortedBy { kotlin.math.abs(it - todayDow) }.take(maxColumns).sorted()
    }

    fun weekGridMinimumTodayData(data: WeekData, today: LocalDate): WidgetData {
        val timeJson = data.days.firstOrNull()?.timeJson ?: ""
        val targetDate = if (data.weekDisplayStatus == WeekDisplayStatus.NEAREST_BUSY_DAY) {
            data.days.minByOrNull { it.date }?.date ?: today
        } else today
        val targetDay = data.days.firstOrNull { it.date == targetDate }
        return WidgetData(
            date = targetDate,
            courses = targetDay?.courses ?: emptyList(),
            timeJson = timeJson,
            hasTable = data.hasTable,
            isDark = data.isDark,
            themeKey = data.themeKey,
            semesterStatus = data.semesterStatus,
            isToday = targetDate == today,
            weekDisplayStatus = data.weekDisplayStatus,
            colorCourses = data.colorCourses
        )
    }

    fun courseMetaLines(
        measure: (String) -> Float,
        maxWidth: Float,
        timeStr: String,
        room: String
    ): List<String> {
        val time = timeStr.trim()
        val place = room.trim()
        if (time.isBlank() && place.isBlank()) return emptyList()
        if (place.isBlank()) return listOf(time)
        if (time.isBlank()) return listOf(place)
        val combined = "$time · $place"
        if (measure(combined) <= maxWidth) return listOf(combined)
        val sepW = measure(" · ")
        val halfW = ((maxWidth - sepW) / 2f).coerceAtLeast(0f)
        return listOf(
            ellipsizeBy(measure, time, halfW) + " · " + ellipsizeBy(measure, place, halfW)
        )
    }

    fun renderWeekView(
        context: Context, data: WeekData, wDp: Float, hDp: Float,
        variant: WidgetVariant = WidgetVariant.REGULAR,
        maxCoursesPerDay: Int = 5,
        visibleByCol: List<List<com.imsx3d.classy.data.entity.CourseEntity>?>? = null,
        footerByCol: List<String?>? = null
    ): Bitmap {
        if (variant == WidgetVariant.SMALL && wDp < 150f) {
            return renderWeekViewCompact(context, data, wDp, hDp, maxCoursesPerDay)
        }
        return renderWeekViewRegular(context, data, wDp, hDp, maxCoursesPerDay, visibleByCol, footerByCol)
    }

    private fun renderWeekViewCompact(
        context: Context, data: WeekData, wDp: Float, hDp: Float,
        maxCoursesPerDay: Int = 5
    ): Bitmap {
        val todayDow = LocalDate.now().dayOfWeek.value
        val visibleDays = data.resolvedVisibleDays(context)
        val compactData = data.copy(days = compactShownDays(data, visibleDays, todayDow))
        return renderWeekViewRegular(context, compactData, wDp, hDp, maxCoursesPerDay)
    }

    private fun renderWeekViewRegular(
        context: Context, data: WeekData, wDp: Float, hDp: Float,
        maxCoursesPerDay: Int = 5,
        visibleByCol: List<List<com.imsx3d.classy.data.entity.CourseEntity>?>? = null,
        footerByCol: List<String?>? = null
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val copy = widgetCopyContext(context)
        val w = (wDp * density).toInt()
        val h = (hDp * density).toInt()
        val s = scheme(context, data.themeKey, data.isDark)
        val showSeparator = AppPrefs.isWidgetSeparator(context)
        val useAlias = AppPrefs.isWidgetUseAlias(context)
        val visibleDays = data.resolvedVisibleDays(context)
        val shownDays = if (visibleDays.isEmpty()) data.days
            else data.days.filter { it.dayOfWeek in visibleDays }.sortedBy { it.dayOfWeek }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(c)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.color = s.bg
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()),
            widgetCornerPx(context), widgetCornerPx(context), p)

        val outerPad = 6f * density
        val innerW = w - outerPad * 2
        val innerH = h - outerPad * 2

        if (!data.hasTable || shownDays.isEmpty()) {
            p.color = s.onSurface
            p.textSize = 15f * density
            canvas.drawText(SleepyApp.get().getString(R.string.widget_create_schedule),
                outerPad, outerPad + 15f * density, p)
            return bmp.apply { eraseColor(Color.TRANSPARENT); Canvas(this).drawBitmap(c, 0f, 0f, null) }
        }

        val todayDow = LocalDate.now().dayOfWeek.value
        val colGap = 4f * density
        val dayCount = shownDays.size
        val colW = (innerW - colGap * (dayCount - 1)) / dayCount

        var colTop = outerPad
        if (data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE) {
            val statusRes = if (data.semesterStatus == DateUtils.SemesterStatus.BEFORE_START)
                R.string.semester_not_started else R.string.semester_ended
            p.color = s.onSurfaceVariant
            p.textSize = 10f * density
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val statusText = SleepyApp.get().getString(statusRes)
            val stw = p.measureText(statusText)
            canvas.drawText(statusText, (w - stw) / 2f, outerPad + 10f * density, p)
            colTop = outerPad + 16f * density
        }

        for (i in shownDays.indices) {
            val day = shownDays[i]
            val x = outerPad + i * (colW + colGap)
            val isToday = DateUtils.isDateToday(day.date)
            val cardBg = if (isToday) s.primaryContainer else s.surfaceContainer

            p.color = cardBg
            canvas.drawRoundRect(RectF(x, colTop, x + colW, outerPad + innerH),
                14f * density, 14f * density, p)

            var cy = colTop + 12f * density

            p.color = if (isToday) s.onPrimaryContainer else s.onSurface
            p.textSize = 12f * density
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val title = dayLabels[day.dayOfWeek]
            val tw = p.measureText(title)
            canvas.drawText(title, x + (colW - tw) / 2, cy, p)
            cy += 14f * density

            if (day.courses.isNotEmpty()) {
                val chipH = 14f * density
                drawCourseCountChip(canvas, p, copy, day.courses.size, x, cy, colW, chipH, density, s)
                cy += chipH + 4f * density

                p.textSize = 9f * density
                p.typeface = Typeface.DEFAULT
                p.style = Paint.Style.FILL
                val textPad = 4f * density
                val maxTextWidth = colW - textPad * 2
                val courseGap = 3f * density
                val fm = p.fontMetrics
                val lineH = fm.descent - fm.ascent
                val courses = visibleByCol?.getOrNull(i) ?: day.courses.take(maxCoursesPerDay)
                courses.forEachIndexed { idx, course ->
                    val name = CourseDisplayUtil.displayName(course, useAlias)
                    p.color = if (isToday)
                        (0xD1 shl 24) or (s.onPrimaryContainer and 0x00FFFFFF)
                    else
                        s.onSurfaceVariant

                    val lines = wrapMax2Lines(name, p, maxTextWidth)
                    lines.forEach { line ->
                        canvas.drawText(line, x + textPad, cy - fm.ascent, p)
                        cy += lineH
                    }

                    if (idx < courses.size - 1) {
                        if (showSeparator) {
                            cy += courseGap / 2f
                            p.color = (s.onSurfaceVariant and 0x00FFFFFF) or 0x66000000
                            p.style = Paint.Style.STROKE
                            p.strokeWidth = 1f * density
                            canvas.drawLine(x + textPad, cy, x + colW - textPad, cy, p)
                            p.style = Paint.Style.FILL
                            p.strokeWidth = 0f
                            cy += courseGap / 2f
                        } else {
                            cy += courseGap
                        }
                    } else {
                        cy += courseGap
                    }
                }
                footerByCol?.getOrNull(i)?.let { more ->
                    p.color = s.onSurfaceVariant
                    p.textSize = 9f * density
                    p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    val mw = p.measureText(more)
                    canvas.drawText(more, x + (colW - mw) / 2f, cy - fm.ascent, p)
                    p.typeface = Typeface.DEFAULT
                }
            }
        }

        return bmp.apply { eraseColor(Color.TRANSPARENT); Canvas(this).drawBitmap(c, 0f, 0f, null) }
    }

    fun renderTwoDay(
        context: Context, data: TwoDayData, wDp: Float, hDp: Float,
        variant: WidgetVariant = WidgetVariant.REGULAR,
        visibleByCol: List<List<com.imsx3d.classy.data.entity.CourseEntity>?>? = null,
        footerTexts: List<String?>? = null,
        statusByCol: List<String?>? = null
    ): Bitmap {
        return renderTwoDayRegular(context, data, wDp, hDp, visibleByCol, footerTexts, statusByCol)
    }

    private fun renderTwoDayRegular(
        context: Context, data: TwoDayData, wDp: Float, hDp: Float,
        visibleByCol: List<List<com.imsx3d.classy.data.entity.CourseEntity>?>?,
        footerTexts: List<String?>?,
        statusByCol: List<String?>?
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val w = (wDp * density).toInt()
        val h = (hDp * density).toInt()
        val s = scheme(context, data.themeKey, data.isDark)
        val courseColors = WidgetCourseColors(context,data.colorCourses,s.isDark,androidx.compose.ui.graphics.Color(s.primary))
        val colorless = AppPrefs.isWidgetColorless(context)
        val useAlias = AppPrefs.isWidgetUseAlias(context)
        val displayMode = AppPrefs.getDisplayMode(context)
        val showDate = AppPrefs.isShowDate(context)

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(c)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.color = s.bg
        canvas.drawWidgetSurface(w, h, density, minOf(wDp, hDp), CourseWidget.TWO_DAY.maxRadiusDp, p)

        val ctx = widgetCopyContext(context)
        val pad = 12f * density
        var y = pad


        if (!data.hasTable || data.days.isEmpty()) {
            p.color = s.onSurface
            p.textSize = 15f * density
            canvas.drawText(ctx.getString(R.string.widget_create_schedule), pad, y + 15f * density, p)
            return bmp.apply { eraseColor(Color.TRANSPARENT); Canvas(this).drawBitmap(c, 0f, 0f, null) }
        }

        if (data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE) {
            val statusRes = if (data.semesterStatus == DateUtils.SemesterStatus.BEFORE_START)
                R.string.semester_not_started else R.string.semester_ended
            p.color = s.onSurface
            p.textSize = 15f * density
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(ctx.getString(statusRes), pad, y + 15f * density, p)
            y += 22f * density
            p.color = s.onSurfaceVariant
            p.textSize = 11f * density
            p.typeface = Typeface.DEFAULT
            canvas.drawText(ctx.getString(R.string.today_semester_out_hint), pad, y + 11f * density, p)
            return bmp.apply { eraseColor(Color.TRANSPARENT); Canvas(this).drawBitmap(c, 0f, 0f, null) }
        }

        val colGap = 10f * density
        val colW = (w - pad * 2 - colGap * (data.days.size - 1)) / data.days.size
        val listTop = y
        val listBottom = h - pad
        val listH = (listBottom - listTop).coerceAtLeast(40f * density)
        val referenceDate = data.days.first().date

        data.days.forEachIndexed { colIdx, day ->
            val colX = pad + colIdx * (colW + colGap)
            val colCourses = visibleByCol?.getOrNull(colIdx) ?: day.courses
            val colStatus = statusByCol?.getOrNull(colIdx)

            p.color = s.primary
            p.textSize = 12f * density
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val title = widgetTwoDayTitle(ctx, day.date, referenceDate, includeDate = false)
            canvas.drawText(title, colX, listTop + 12f * density, p)
            val titleW = p.measureText(title)

            if (showDate) {
                p.color = s.onSurfaceVariant
                p.textSize = 10f * density
                p.typeface = Typeface.DEFAULT
                canvas.drawText(day.dayLabel, colX + titleW + 6f * density, listTop + 12f * density, p)
            }

            var cy = listTop + 20f * density

            if (colStatus != null) {
            } else if (colCourses.isEmpty()) {
                p.color = s.onSurfaceVariant
                p.textSize = 11f * density
                canvas.drawText(ctx.getString(R.string.no_course), colX, cy + 11f * density, p)
            } else {
                val rowGap = 6f * density
                val maxRowH = 36f * density
                val stackGap = 3f * density
                val laneGap = 5f * density
                val sepColor = (s.onSurface and 0x00FFFFFF) or 0x4D000000
                val laneRows = com.imsx3d.classy.util.ConflictLayoutEngine.weekLaneRows(colCourses, day.timeJson)
                laneRows.forEach { row ->
                    if (row.laneCount == 1) {
                        drawCourse(canvas, p, row.courses[0], day.timeJson, colX, cy, colW, maxRowH, s, density,
                            fontSizeSp = 10f, colorless = colorless, displayMode = displayMode,
                            groupRows = day.courses.filter { it.groupId == row.courses[0].groupId },
                            useAlias = useAlias, courseColors = courseColors, date = day.date, copy = ctx)
                        cy += maxRowH + rowGap
                    } else {
                        val laneW = (colW - laneGap * (row.laneCount - 1)) / row.laneCount
                        val maxStack = row.courses.groupBy { row.laneOf[it.id] }.values
                            .maxOf { it.size }.coerceAtLeast(1)
                        val laneRowTotalH = maxStack * maxRowH + (maxStack - 1) * stackGap
                        repeat(row.laneCount) { li ->
                            val laneX = colX + li * (laneW + laneGap)
                            if (li > 0) {
                                val sepX = laneX - laneGap / 2f
                                val keepColor = p.color
                                p.color = sepColor
                                canvas.drawRect(sepX - 0.5f * density, cy, sepX + 0.5f * density,
                                    cy + laneRowTotalH, p)
                                p.color = keepColor
                            }
                            val laneCourses = row.courses.filter { row.laneOf[it.id] == li }
                            var ly = cy
                            laneCourses.forEach { laneCourse ->
                                drawCourse(canvas, p, laneCourse, day.timeJson, laneX, ly, laneW, maxRowH, s, density,
                                    fontSizeSp = 9f, colorless = colorless, displayMode = displayMode,
                                    groupRows = day.courses.filter { it.groupId == laneCourse.groupId },
                                    useAlias = useAlias, courseColors = courseColors, date = day.date, copy = ctx)
                                ly += maxRowH
                                if (ly < cy + laneRowTotalH) ly += stackGap
                            }
                        }
                        cy += laneRowTotalH + rowGap
                    }
                }
            }

            if (colIdx < data.days.size - 1) {
                val sepX = colX + colW + colGap / 2f
                p.color = (s.onSurfaceVariant and 0x00FFFFFF) or 0x20000000
                canvas.drawRect(sepX - 0.5f * density, listTop, sepX + 0.5f * density, listBottom, p)
            }
        }

        footerTexts?.forEachIndexed { colIdx, text ->
            if (text == null) return@forEachIndexed
            p.textSize = 11f * density
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val tw = p.measureText(text)
            val pillW = (tw + 16f * density).coerceAtMost(colW)
            val pillH = 18f * density
            val cx = pad + colIdx * (colW + colGap) + colW / 2f
            val left = (cx - pillW / 2f).coerceIn(pad, w - pad - pillW)
            val top = h - pad - pillH
            p.color = s.surfaceVariant
            canvas.drawRoundRect(RectF(left, top, left + pillW, top + pillH), pillH / 2f, pillH / 2f, p)
            p.color = s.onSurfaceVariant
            val fm = p.fontMetrics
            canvas.drawText(text, cx - tw / 2f, top + pillH / 2f - (fm.ascent + fm.descent) / 2f, p)
        }

        return bmp.apply { eraseColor(Color.TRANSPARENT); Canvas(this).drawBitmap(c, 0f, 0f, null) }
    }

    internal fun wrapMax2Lines(
        text: String,
        paint: Paint,
        maxWidth: Float
    ): List<String> {
        val charsFit = paint.breakText(text, true, maxWidth, null)
        if (charsFit <= 0) return listOf("…")
        if (charsFit >= text.length) return listOf(text)

        val lastSpace = text.lastIndexOf(' ', charsFit)
        val line1End: Int
        val remainderStart: Int
        if (lastSpace > 0 && lastSpace > charsFit * 4 / 5) {
            line1End = lastSpace
            remainderStart = lastSpace + 1
        } else {
            line1End = charsFit
            remainderStart = charsFit
        }

        val line1 = text.substring(0, line1End)
        val remainder = text.substring(remainderStart)
        if (remainder.isEmpty()) return listOf(line1)

        val charsFit2 = paint.breakText(remainder, true, maxWidth, null)
        if (charsFit2 >= remainder.length) return listOf(line1, remainder)

        var lo = 0
        var hi = remainder.length
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (paint.measureText(remainder.substring(0, mid) + "…") <= maxWidth) lo = mid
            else hi = mid - 1
        }
        val line2 = if (lo == 0) "…" else remainder.substring(0, lo) + "…"
        return listOf(line1, line2)
    }
}
