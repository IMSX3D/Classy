package com.imsx3d.classy.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import com.imsx3d.classy.data.StudioCommitGate
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import androidx.compose.ui.graphics.toArgb
import android.view.View
import android.widget.RemoteViews
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.CourseColorUtil
import com.imsx3d.classy.util.HolidayManager
import com.imsx3d.classy.util.CourseDisplayUtil
import com.imsx3d.classy.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import kotlin.math.roundToInt

open class WeekGridWidgetProvider : AppWidgetProvider() {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    open val variantHint: WidgetVariant = WidgetVariant.REGULAR

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WidgetVendorActions.XIAOMI_UPDATE_ACTION) {
            WidgetVendorActions.dispatchXiaomiUpdate(this, context, intent)
        } else {
            super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, awm: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        ioScope.launch {
            try {
                com.imsx3d.classy.diagnostics.DiagnosticWidgetEvents.updated(context, ids)
                for (id in ids) {
                    try { renderWidget(context, awm, id) }
                    catch (e: Throwable) { Log.e(TAG, "render failed $id", e) }
                }
                kotlinx.coroutines.withContext(Dispatchers.IO) { WidgetBoundaryScheduler.armNext(context) }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, awm: AppWidgetManager, id: Int, newOptions: android.os.Bundle
    ) {
        val pending = goAsync()
        ioScope.launch {
            try { renderWidget(context, awm, id) }
            catch (e: Throwable) { Log.e(TAG, "optionsChanged render failed $id", e) }
            finally { pending.finish() }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val pending = goAsync()
        ioScope.launch {
            try { com.imsx3d.classy.diagnostics.DiagnosticWidgetEvents.deleted(context, appWidgetIds) }
            finally { pending.finish() }
        }
        for (id in appWidgetIds) { WidgetBindingStore.remove(context, id) }
        WidgetUpdater.reconcileBindings(context)
    }

    private suspend fun renderWidget(context: Context, awm: AppWidgetManager, widgetId: Int) {
        val appearanceToken = StudioCommitGate.token()
        val gen = WidgetResizeCore.bump(widgetId)
        val data = loadWeekData(context, widgetId)
        val copyContext = widgetCopyContext(context)
        val dates = data.days.map(DayData::date)
        val holidays = weekGridHolidays(dates, dates.map { it.year }.distinct().flatMap { year ->
            runCatching { HolidayManager.getYearEntries(context, year) }.getOrDefault(emptyList())
        }, AppPrefs.getHolidayRanges(context))
        val scheme = resolveSchemePublic(context, data.themeKey, data.isDark)
        val views = RemoteViews(context.packageName, R.layout.widget_weekgrid_card)

        views.setInt(R.id.widget_card_background, "setColorFilter", scheme.bg.toArgb())

        val visible = data.visibleDays.sorted()
        WeekGridVisibleColumns.bindHeader(views, visible.size)
        val dayIds = intArrayOf(
            R.id.wg_hdr1_day, R.id.wg_hdr2_day, R.id.wg_hdr3_day, R.id.wg_hdr4_day,
            R.id.wg_hdr5_day, R.id.wg_hdr6_day, R.id.wg_hdr7_day
        )
        val dateIds = intArrayOf(
            R.id.wg_hdr1_date, R.id.wg_hdr2_date, R.id.wg_hdr3_date, R.id.wg_hdr4_date,
            R.id.wg_hdr5_date, R.id.wg_hdr6_date, R.id.wg_hdr7_date
        )
        val pillIds = intArrayOf(
            R.id.wg_hdr1_pill, R.id.wg_hdr2_pill, R.id.wg_hdr3_pill, R.id.wg_hdr4_pill,
            R.id.wg_hdr5_pill, R.id.wg_hdr6_pill, R.id.wg_hdr7_pill
        )
        val pillFill = if (scheme.isDark) 0xff93c5ff.toInt() else 0xff1264c1.toInt()
        val pillInk = if (scheme.isDark) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        val onSurface = scheme.onSurface.toArgb()
        val onVariant = scheme.onSurfaceVariant.toArgb()
        for (i in 0 until 7) {
            val dow = visible.getOrNull(i)
            if (dow == null) {
                views.setTextViewText(dayIds[i], "")
                views.setTextViewText(dateIds[i], "")
                views.setContentDescription(dateIds[i], null)
                views.setViewVisibility(pillIds[i], android.view.View.INVISIBLE)
                continue
            }
            val day = data.days.firstOrNull { it.dayOfWeek == dow }
            val isToday = day != null && DateUtils.isDateToday(day.date)
            val copy = widgetWeekGridDateCopy(copyContext, dow, day?.date, day?.date?.let(holidays::get))
            views.setTextViewText(dayIds[i], copy.dayLabel)
            views.setTextViewText(dateIds[i], copy.date)
            views.setContentDescription(dateIds[i], copy.dateDescription)
            if (isToday) {
                views.setViewVisibility(pillIds[i], android.view.View.VISIBLE)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    views.setColorStateList(
                        pillIds[i], "setBackgroundTintList",
                        android.content.res.ColorStateList.valueOf(pillFill)
                    )
                } else {
                    views.setInt(pillIds[i], "setBackgroundColor", pillFill)
                }
            } else {
                views.setViewVisibility(pillIds[i], android.view.View.INVISIBLE)
            }
            views.setTextColor(dayIds[i], if (isToday) pillFill else onVariant)
            views.setTextColor(dateIds[i], if (isToday) pillInk else onSurface)
        }

        val hasAny = data.days.any { it.courses.isNotEmpty() }
        val cornerText = if (hasAny) widgetWeekGridStatusText(copyContext, data.hasTable, data.semesterStatus, false) else ""
        views.setTextViewText(R.id.wg_corner, cornerText)
        views.setTextColor(R.id.wg_corner, onVariant)

        views.setTextViewText(
            R.id.wg_empty,
            if (data.loadFailed) WidgetReadTime.failure(copyContext, widgetId)
            else widgetWeekGridStatusText(copyContext, data.hasTable, data.semesterStatus, isEmpty = true)
        )
        views.setTextColor(R.id.wg_empty, onVariant)
        views.setEmptyView(R.id.wg_rows, R.id.wg_empty)

        val svcIntent = Intent(context, WeekGridRowService::class.java).apply {
            putExtra(WeekGridRowFactory.EXTRA_WIDGET_ID, widgetId)
            this.data = android.net.Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }
        views.setRemoteAdapter(R.id.wg_rows, svcIntent)
        val template = PendingIntent.getActivity(
            context, WidgetRoutes.tapRequestCode(widgetId), WidgetRoutes.tapIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setPendingIntentTemplate(R.id.wg_rows, template)
        views.setOnClickPendingIntent(R.id.wg_card, template)

        if (gen > 0 && WidgetResizeCore.isStale(widgetId, gen)) {
            Log.d(TAG, "skip stale id=$widgetId gen=$gen")
            return
        }
        StudioCommitGate.publishIfCurrent(appearanceToken) {
            awm.updateAppWidget(widgetId, views)
            if (data.hasTable && !data.loadFailed) WidgetReadTime.record(context, widgetId)
            awm.notifyAppWidgetViewDataChanged(widgetId, R.id.wg_rows)
        }
        Log.d(TAG, "renderWidget real-layout id=$widgetId hasAny=$hasAny visible=$visible")
    }


    companion object {
        private const val TAG = "WeekGridV19"

        internal fun weekGridBodyGeomPx(hPx: Int, density: Float, maxNode: Int): Pair<Int, Float> {
            fun dp(v: Float) = (v * density).roundToInt()
            val bodyH = (hPx - dp(6f) * 2 - dp(HEAD_H_DP)).coerceAtLeast(dp(20f))
            val totalGapH = dp(1.5f) * (maxNode + 1)
            val slotH = ((bodyH - totalGapH) / maxNode).toFloat().coerceAtLeast(dp(3f).toFloat())
            return bodyH to slotH
        }

        internal fun weekGridColorBand(slotHPx: Float, density: Float): Boolean =
            slotHPx < (9f * density).roundToInt()

        internal const val MIN_READABLE_SLOT_DP = 60f

        internal const val HEAD_H_DP = 34f

        internal fun weekGridRequiredHPx(density: Float, maxNode: Int): Int {
            fun dp(v: Float) = (v * density).roundToInt()
            return dp(6f) * 2 + dp(HEAD_H_DP) +
                maxNode * (dp(MIN_READABLE_SLOT_DP) + dp(1.5f)) + dp(1.5f)
        }

        internal fun timeSlotStarts(timeJson: String): List<String> = parseTimeSlots(timeJson)

        internal fun weekGridMaxNode(data: WeekData): Int {
            val slots = parseTimeSlots(data.days.firstOrNull()?.timeJson ?: "")
            return (data.days.flatMap { it.courses }
                .maxOfOrNull { it.startNode + it.step - 1 } ?: slots.size)
                .coerceAtLeast(1)
        }

        internal fun weekGridRoomLabelLayout(
            cardBottom: Float,
            unifiedPad: Float,
            roomReserveH: Float,
            requestedSize: Float
        ): Pair<Float, Float> {
            val size = requestedSize.coerceAtMost((roomReserveH / 1.1f).coerceAtLeast(0f))
            val baseline = cardBottom - unifiedPad - size * 0.3f
            return size to baseline
        }

        fun renderBitmap(context: Context, data: WeekData, wPx: Int, hPx: Int): Bitmap {
            val copyContext = widgetCopyContext(context)
            val density = context.resources.displayMetrics.density
            val isDark = data.isDark

            val scheme = resolveSchemePublic(context, data.themeKey, isDark)
            fun androidx.compose.ui.graphics.Color.toIntArgb(): Int =
                (0xFF shl 24) or ((this.red * 255).toInt() shl 16) or
                    ((this.green * 255).toInt() shl 8) or (this.blue * 255).toInt()
            val bgSurface       = scheme.surface.toIntArgb()
            val bgContainer     = scheme.surfaceContainer.toIntArgb()
            val fgPrimary       = scheme.primary.toIntArgb()
            val fgOnSurface     = scheme.onSurface.toIntArgb()
            val fgOnSurfaceVar  = scheme.onSurfaceVariant.toIntArgb()
            val gridLine        = scheme.surfaceVariant.toIntArgb()
            val colorless       = AppPrefs.isWidgetColorless(context)
            val barStyle = AppPrefs.getCourseColorStyle(context) == AppPrefs.COURSE_STYLE_BAR


            val timeJson = data.days.firstOrNull()?.timeJson ?: ""
            val allSlots = parseTimeSlots(timeJson)
            val maxNode = weekGridMaxNode(data)
            val allCourses = data.days.flatMap { it.courses }
            val courseColors = WidgetCourseColors(context,data.colorCourses,isDark,scheme.primary)
            val slots = allSlots.take(maxNode)
            val sortedDays = data.visibleDays.sorted()
            val dayCount = sortedDays.size.coerceIn(1, 7)
            val todayDow = LocalDate.now().dayOfWeek.value

            val dp = { v: Float -> (v * density).roundToInt() }
            val outerPad = dp(6f)
            val headH = dp(HEAD_H_DP)
            val timeW = dp(40f)
            val gapH = dp(1.5f)
            val gapW = dp(2.5f)

            val bodyW = wPx - outerPad * 2
            val (bodyH, slotH) = weekGridBodyGeomPx(hPx, density, maxNode)
            val totalGapW = gapW * (dayCount + 1)
            val dayW = ((bodyW - timeW - totalGapW) / dayCount)
                .toFloat().coerceAtLeast(dp(20f).toFloat())

            Log.d(TAG, "w=${wPx}x${hPx} maxNode=$maxNode dayCount=$dayCount " +
                "slotH=${slotH}px dayW=${dayW}px headH=${headH}px")

            val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)

            p.color = bgContainer
            val containerRect = RectF(0f, 0f, wPx.toFloat(), hPx.toFloat())
            c.drawRoundRect(containerRect, dp(12f).toFloat(), dp(12f).toFloat(), p)

            if (!data.hasTable || data.days.isEmpty() || data.days.all { it.courses.isEmpty() }) {
                val status = if (data.loadFailed) copyContext.getString(R.string.settings_widget_refresh_error)
                else widgetWeekGridStatusText(copyContext, data.hasTable, data.semesterStatus, isEmpty = true)
                val hint = when {
                    !data.hasTable -> copyContext.getString(R.string.widget_open_sleepy)
                    data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE -> copyContext.getString(R.string.today_semester_out_hint)
                    else -> null
                }
                p.textAlign = Paint.Align.CENTER
                p.color = fgOnSurface
                p.textSize = dp(15f).toFloat()
                p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                c.drawText(status, wPx / 2f, hPx / 2f - (if (hint == null) 0 else dp(8f)), p)
                if (hint != null) {
                    p.textSize = dp(11f).toFloat()
                    p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    p.color = fgOnSurfaceVar
                    c.drawText(hint, wPx / 2f, hPx / 2f + dp(12f), p)
                }
                return bmp
            }

            var x = outerPad.toFloat()
            var y = outerPad.toFloat()


            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            val status = widgetWeekGridStatusText(copyContext, data.hasTable, data.semesterStatus, isEmpty = false)
            if (status.isNotEmpty()) {
                p.color = fgOnSurfaceVar
                p.textSize = (headH * 0.30f).coerceAtMost(dp(10f).toFloat()).coerceAtLeast(dp(7f).toFloat())
                p.textAlign = Paint.Align.CENTER
                c.drawText(
                    status,
                    x + timeW / 2f, y + headH * 0.62f, p
                )
            }
            val dates = data.days.map(DayData::date)
            val holidays = weekGridHolidays(dates, dates.map { it.year }.distinct().flatMap { year ->
                HolidayManager.cachedYearEntries(context, year)
            }, AppPrefs.getHolidayRanges(context))
            for ((idx, dow) in sortedDays.withIndex()) {
                val cellX = x + timeW + gapW + idx * (dayW + gapW)
                val dayData = data.days.firstOrNull { it.dayOfWeek == dow }
                val isToday = dayData != null && DateUtils.isDateToday(dayData.date)
                val cx = cellX + dayW / 2f
                val copy = widgetWeekGridDateCopy(copyContext, dow, dayData?.date, dayData?.date?.let(holidays::get))
                val dateStr = copy.date

                val usableW = (dayW - dp(4f)).coerceAtLeast(dp(8f).toFloat())
                val nameByWidth = usableW / 2.2f
                val nameSize = minOf(headH * 0.38f, dp(12.5f).toFloat(), nameByWidth)
                    .coerceAtLeast(dp(8f).toFloat())
                val dateByWidth = usableW / 2.4f
                val dateSize = minOf(headH * 0.30f, dp(10f).toFloat(), dateByWidth)
                    .coerceAtLeast(dp(7f).toFloat())

                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.create(
                    Typeface.DEFAULT, if (isToday) Typeface.BOLD else Typeface.NORMAL
                )
                p.color = if (isToday) fgPrimary else fgOnSurface
                p.textSize = nameSize
                val nameBaseline = if (dateStr.isEmpty()) y + headH * 0.64f else y + headH * 0.44f
                val dayName = TextUtils.ellipsize(copy.dayLabel, TextPaint(p), usableW, TextUtils.TruncateAt.END)
                c.drawText(dayName.toString(), cx, nameBaseline, p)
                if (dateStr.isNotEmpty()) {
                    p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    p.color = if (isToday) fgPrimary else fgOnSurfaceVar
                    p.textSize = dateSize
                    c.drawText(dateStr, cx, y + headH * 0.88f, p)
                }
            }

            y = (outerPad + headH).toFloat()
            val bodyTop = y

            val renderNow = java.time.LocalDateTime.now()
            if (weekGridColorBand(slotH, density)) {
                for ((idx, dow) in sortedDays.withIndex()) {
                    val colX = x + timeW + gapW + idx * (dayW + gapW)
                    val dayData = data.days.firstOrNull { it.dayOfWeek == dow } ?: continue
                    for (laneRect in com.imsx3d.classy.util.ConflictLayoutEngine
                            .gridDayLanes(dayData.courses, dayData.timeJson)) {
                        val course = laneRect.course
                        val startIdx = (course.startNode - 1).coerceAtLeast(0)
                        val step = course.step.coerceAtLeast(1).coerceAtMost(maxNode - startIdx)
                        val top = bodyTop + gapH + startIdx * (slotH + gapH)
                        val barH = (slotH * step + gapH * (step - 1)).coerceAtLeast(1f)
                        val laneX = colX + dayW * laneRect.laneStartFraction
                        val laneW = dayW * laneRect.laneWidthFraction
                        val skin = courseColors.onDate(course,dayData.date,dayData.timeJson)
                        p.color = (skin.stripe ?: skin.fill).toArgb()
                        p.alpha = 255
                        val r = minOf(dp(4f).toFloat(), barH / 2f)
                        c.drawRoundRect(RectF(laneX, top, laneX + laneW, top + barH), r, r, p)
                        p.alpha = 255
                    }
                }
                return bmp
            }

            p.textAlign = Paint.Align.CENTER
            for (i in 1..maxNode) {
                val rowY = bodyTop + gapH + (i - 1) * (slotH + gapH)
                val slot = slots.getOrNull(i - 1)

                p.color = fgOnSurface
                p.textSize = (slotH * 0.40f)
                    .coerceAtMost(dp(13f).toFloat())
                    .coerceAtLeast(dp(8f).toFloat())
                p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                val cy = rowY + slotH / 2f + p.textSize * 0.35f
                c.drawText("$i", x + timeW / 2f, cy, p)

                if (slot != null && slotH > dp(18f)) {
                    p.color = fgOnSurfaceVar
                    p.textSize = (slotH * 0.20f)
                        .coerceAtMost(dp(7f).toFloat())
                        .coerceAtLeast(dp(4f).toFloat())
                    p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    c.drawText(slot, x + timeW / 2f, cy + p.textSize * 1.6f, p)
                }
            }

            val useAlias = AppPrefs.isWidgetUseAlias(context)

            val unifiedPad = dp(3f).toFloat()
            val nameMinDp = dp(11f).toFloat()
            val nameMaxDp = dp(13f).toFloat()
            val dayAvailW = (dayW - unifiedPad * 2).coerceAtLeast(dp(8f).toFloat())
            val nameMaxPxByW = dayAvailW * 0.92f
            val nameCeil = minOf(nameMaxDp, nameMaxPxByW)
            val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG)

            var minIdeal = nameCeil
            for (dow in sortedDays) {
                val dd = data.days.firstOrNull { it.dayOfWeek == dow } ?: continue
                for (course in dd.courses) {
                    val step = course.step.coerceIn(1, maxNode)
                    val cardH = slotH * step + gapH * (step - 1)
                    val hasRoom = course.room.isNotBlank()
                    val availCardHPre = (cardH - unifiedPad * 2).coerceAtLeast(0f)
                    val roomReservePre = if (hasRoom) (nameMinDp * 0.7f).coerceAtMost(availCardHPre * 0.35f) else 0f
                    val nameAvailH = (availCardHPre - roomReservePre).coerceAtLeast(0f)
                    val tokens = tokenizeName(CourseDisplayUtil.displayName(course, useAlias))
                    val unitH = measureUnitHeight(tokens, measurePaint).coerceAtLeast(1f)
                    val hi = nameCeil.coerceAtLeast(nameMinDp)
                    val ideal = (nameAvailH / unitH).coerceIn(nameMinDp, hi)
                    if (ideal < minIdeal) minIdeal = ideal
                }
            }
            val unifiedCharSize = minIdeal
            Log.d(TAG, "v21 unifiedCharSize=${unifiedCharSize.toInt()}px (全表最小理想字号, token化) nameMin=${nameMinDp.toInt()}px nameMax=${nameCeil.toInt()}px slotH=${slotH}px dayW=${dayW}px")

            for ((idx, dow) in sortedDays.withIndex()) {
                val colX = x + timeW + gapW + idx * (dayW + gapW)
                val dayData = data.days.firstOrNull { it.dayOfWeek == dow } ?: continue
                val isToday = DateUtils.isDateToday(dayData.date)


                val holidaySnapshot = com.imsx3d.classy.util.ScheduleHolidaySnapshot.load(context, dayData.date.toString(), 1)
                val laneRects = com.imsx3d.classy.util.ConflictLayoutEngine.gridDayLanes(dayData.courses, dayData.timeJson)
                for (laneRect in laneRects) {
                    val course = laneRect.course
                    val startIdx = (course.startNode - 1).coerceAtLeast(0)
                    val step = course.step.coerceAtLeast(1)
                        .coerceAtMost(maxNode - startIdx)
                    val cardTop = bodyTop + gapH + startIdx * (slotH + gapH)
                    val cardH = slotH * step + gapH * (step - 1)
                    val laneX = colX + dayW * laneRect.laneStartFraction
                    val laneW = dayW * laneRect.laneWidthFraction
                    val cardRect = RectF(laneX, cardTop, laneX + laneW, cardTop + cardH)

                    val mode = AppPrefs.getCompletedGridMode(context).forOccurrence(course,dayData.date,dayData.timeJson,renderNow)
                    if (mode == com.imsx3d.classy.util.CompletedGridMode.Hide) continue
                    val skin = courseColors.skin(course,
                        com.imsx3d.classy.util.CourseCompletion.isCompleted(course,dayData.date,dayData.timeJson,renderNow),
                        holidaySnapshot.grey(dayData.date,AppPrefs.getHolidayTransfers(context,course.tableId)))
                    val progress = com.imsx3d.classy.util.ScheduleMoment.progress(course,dayData.date,dayData.timeJson,renderNow)
                    drawWidgetCourseSurface(c,cardRect,skin,density,dp(4f).toFloat(),progress)
                    val stripWidth = if(skin.stripe!=null) minOf(3f*density,laneW*.12f) else 0f
                    val textColor = skin.ink.toArgb()
                    p.color = textColor
                    p.textAlign = Paint.Align.CENTER

                    val roomChars = course.room.takeIf { it.isNotBlank() }
                        ?.filter { it != '\n' && it != ' ' }?.toList() ?: emptyList()

                    val availCardH = cardRect.height() - unifiedPad * 2
                    val hasRoom = roomChars.isNotEmpty()
                    val roomReserveH = if (hasRoom) (nameMinDp * 0.7f).coerceAtMost(availCardH * 0.35f) else 0f
                    val nameAvailH = (availCardH - roomReserveH).coerceAtLeast(0f)
                    val charSize = unifiedCharSize

                    val nameText = CourseDisplayUtil.displayName(course, useAlias)
                    val contentLeft = cardRect.left + unifiedPad + stripWidth
                    val innerW = (cardRect.width() - unifiedPad * 2 - stripWidth).coerceAtLeast(1f).toInt()
                    val nameLines = (nameAvailH / (charSize * 1.25f)).toInt().coerceIn(1, 5)
                    val nameLayout = cardTextLayout(
                        text = nameText, size = charSize, color = textColor,
                        bold = true, widthPx = innerW, maxLines = nameLines, alpha = 255
                    )
                    val nameTop = cardRect.top + unifiedPad +
                        if (AppPrefs.isCourseTitleCentered(context, widget = true))
                            ((nameAvailH - nameLayout.height).coerceAtLeast(0f)) / 2f else 0f
                    c.save()
                    c.translate(contentLeft, nameTop)
                    nameLayout.draw(c)
                    c.restore()

                    if (roomChars.isNotEmpty()) {
                        val roomStr = course.room.filter { it != '\n' && it != ' ' }
                        val roomRequested = (charSize * 0.52f)
                            .coerceAtMost(dp(7.5f).toFloat()).coerceAtLeast(dp(5f).toFloat())
                        val roomSize = roomRequested
                            .coerceAtMost((roomReserveH / 1.1f).coerceAtLeast(1f))
                        val roomLayout = cardTextLayout(
                            text = roomStr, size = roomSize, color = textColor,
                            bold = false, widthPx = innerW, maxLines = 1, alpha = 160
                        )
                        val roomTop = cardRect.bottom - unifiedPad - roomLayout.height
                        c.save()
                        c.translate(contentLeft, roomTop)
                        roomLayout.draw(c)
                        c.restore()
                    }
                }
            }

            return bmp
        }

        private fun cardTextLayout(
            text: String, size: Float, color: Int, bold: Boolean,
            widthPx: Int, maxLines: Int, alpha: Int
        ): android.text.StaticLayout {
            val tp = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            tp.textSize = size
            tp.color = color
            tp.alpha = alpha
            tp.typeface = Typeface.create(
                Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL
            )
            return android.text.StaticLayout.Builder
                .obtain(text, 0, text.length, tp, widthPx.coerceAtLeast(1))
                .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setMaxLines(maxLines.coerceAtLeast(1))
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .build()
        }

        internal fun parseTimeSlots(timeJson: String): List<String> {
            return try {
                val arr = org.json.JSONArray(timeJson)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    o.getString("start")
                }
            } catch (e: Exception) {
                listOf("08:00","08:55","10:00","10:55","14:00","14:55",
                    "16:00","16:55","19:00","19:55","20:50","21:45")
            }
        }


        private enum class TT { CJK, LATIN, PUNCT }

        private data class NameToken(val type: TT, val text: String)

        private val PUNCT_CHARS = setOf(
            '(', ')', '（', '）', '〔', '〕', '【', '】', '《', '》', '〈', '〉',
            '「', '」', '『', '』', '[', ']', '{', '}', '〈', '〉',
            '—', '–', '～', '~', '…', '·', '・', '、', '，', '。', '：', '；',
            '！', '？', '”', '“', '’', '‘', '"', '\'', '/', '／', '｜', '|'
        )

        private fun isLatin(ch: Char): Boolean =
            (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9')

        private fun isCJK(ch: Char): Boolean =
            (ch in '一'..'鿿' || ch in '㐀'..'䶿' || ch in '豈'..'﫿')

        private fun tokenizeName(name: String): List<NameToken> {
            val s = name.filter { it != '\n' && it != ' ' }
            if (s.isEmpty()) return emptyList()
            val tokens = ArrayList<NameToken>()
            val sb = StringBuilder()
            var runType: TT? = null

            fun flush() {
                if (sb.isNotEmpty() && runType != null) {
                    tokens.add(NameToken(runType!!, sb.toString()))
                    sb.clear()
                }
                runType = null
            }

            for (ch in s) {
                val c = ch
                val t = when {
                    isCJK(c) -> TT.CJK
                    c in PUNCT_CHARS -> TT.PUNCT
                    isLatin(c) -> TT.LATIN
                    else -> TT.CJK
                }
                if (t != runType) { flush(); runType = t }
                sb.append(c)
            }
            flush()

            return tokens.map { tok ->
                if (tok.type == TT.LATIN && tok.text.length == 1) NameToken(TT.CJK, tok.text) else tok
            }
        }

        private fun measureUnitHeight(tokens: List<NameToken>, paint: Paint): Float {
            var h = 0f
            for (tok in tokens) {
                when (tok.type) {
                    TT.CJK -> h += tok.text.length * 1f
                    TT.LATIN -> {
                        paint.textSize = 1f
                        h += paint.measureText(tok.text)
                    }
                    TT.PUNCT -> {
                        paint.textSize = 1f
                        for (ch in tok.text) h += paint.measureText(ch.toString())
                    }
                }
            }
            return h
        }

        private fun isDarkOn(color: Int): Boolean {
            val r = Color.red(color); val g = Color.green(color); val b = Color.blue(color)
            return (0.299 * r + 0.587 * g + 0.114 * b) / 255.0 < 0.55
        }

        fun loadWeekData(context: Context, appWidgetId: Int): WeekData {
            val today = LocalDate.now()
            val isSystemDark = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            val isDark = AppPrefs.isDarkMode(context, isSystemDark)
            val themeKey = AppPrefs.getThemeKey(context)
            val showDate = AppPrefs.isShowDate(context)
            val visibleDays = AppPrefs.getVisibleDays(context, emptySet())
            return try {
                val loaded = kotlinx.coroutines.runBlocking {
                    val app = SleepyApp.get()
                    val repo = app.repository
                    val t = WidgetTableResolver.resolveBoundTable(appWidgetId)
                        ?: WidgetTableResolver.resolveCurrentTable()
                    val status = if (t != null)
                        DateUtils.semesterStatus(t.startDate, t.maxWeek, today)
                    else DateUtils.SemesterStatus.IN_RANGE
                    val colorCourses = if (t != null) repo.getCourses(t.id) else emptyList()
                    val map = if (t != null) {
                        val week = DateUtils.currentWeek(t.startDate, today)
                        (1..7).map { dow ->
                            val date = DateUtils.dateOfWeekDay(today, dow)
                            val courses = HolidayTransferHelper.coursesOn(context, t, date, colorCourses)
                            dow to courses
                        }
                    } else emptyList()
                    Triple(t, status, map to colorCourses)
                }
                val (t, status, courseData) = loaded
                val (daysPerCourse,colorCourses) = courseData
                if (t == null) {
                    WeekData(days = emptyList(), hasTable = false, isDark = isDark,
                        themeKey = themeKey,
                        showDate = showDate, visibleDays = visibleDays)
                } else {
                    val days = daysPerCourse.map { (dow, courses) ->
                        val date = DateUtils.dateOfWeekDay(today, dow)
                        DayData(date = date, dayOfWeek = dow, courses = courses, timeJson = t.timeJson)
                    }
                    WeekData(days = days, hasTable = true, isDark = isDark,
                        themeKey = themeKey,
                        showDate = showDate, visibleDays = AppPrefs.getVisibleDays(context,
                            days.filter { it.courses.isNotEmpty() }.map { it.dayOfWeek }.toSet()),
                        semesterStatus = status, colorCourses = colorCourses)
                }
            } catch (e: Throwable) {
                Log.e(TAG, "loadWeekData failed", e)
                WeekData(days = emptyList(), loadFailed = true, hasTable = false, isDark = isDark,
                    themeKey = themeKey,
                    showDate = showDate, visibleDays = visibleDays)
            }
        }
    }
}
