package com.imsx3d.classy.widget

import android.content.Context
import android.graphics.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.component.CourseCardSkin
import com.imsx3d.classy.ui.component.resolveVersionedCourseCardSkin
import com.imsx3d.classy.util.*
import com.imsx3d.classy.util.hct.Hct
import java.time.LocalDate
import java.time.LocalDateTime

internal class WidgetCourseColors(private val context: Context, rows: List<CourseEntity>,
    private val dark: Boolean, accent: Color, appearanceOverride: CourseAppearance? = null) {
    private val groups = rows.groupBy { it.groupId }
    private val slots = CourseColorUtil.slotsFor(rows)
    private val params = AppPrefs.getCourseColorParams(context)
    private val hue = Hct.fromInt(accent.toArgb()).hue
    private val ladder = if (com.imsx3d.classy.ui.theme.resolveTheme(context,AppPrefs.getThemeKey(context),dark).classic)
        com.imsx3d.classy.ui.theme.DefaultUiPalette.create(dark).surfaces else null
    private val now = LocalDateTime.now()
    private val holidays = mutableMapOf<LocalDate, ScheduleHolidaySnapshot>()
    val appearance = if (AppPrefs.isWidgetColorless(context)) CourseAppearance.NEUTRAL
        else appearanceOverride ?: AppPrefs.getCourseAppearance(context)

    fun skin(course: CourseEntity, completed: Boolean = false, holiday: Boolean = false): CourseCardSkin {
        val group = groups[course.groupId] ?: listOf(course)
        val slot = slots[CourseColorUtil.colorSeed(course)]
        val source = CourseColorUtil.pickCourseColorComposeWithGroupRows(course,group,dark,Color.Gray,false,slot)
        val emphasis = CourseColorUtil.pickAccentComposeWithGroupRows(course,group,dark,Color.Gray,false,slot)
        return resolveVersionedCourseCardSkin(course.colorRenderVersion,appearance,source,dark,completed,holiday,params,
            slot ?: CourseColorUtil.colorSeed(course).hashCode(),hue,emphasis,
            ladder?.card ?: com.imsx3d.classy.ui.classy.classyGlasenseColors(dark).cardBackground,ladder?.card)
    }

    fun onDate(course: CourseEntity, date: LocalDate, timeJson: String): CourseCardSkin {
        val holiday = holidays.getOrPut(date) { ScheduleHolidaySnapshot.load(context,date.toString(),1) }
            .grey(date,AppPrefs.getHolidayTransfers(context,course.tableId))
        return skin(course,CourseCompletion.isCompleted(course,date,timeJson,now),holiday)
    }

    fun progress(course: CourseEntity, date: LocalDate, timeJson: String): Float? =
        ScheduleMoment.progress(course,date,timeJson,now)
}

internal fun drawWidgetCourseSurface(canvas: Canvas, rect: RectF, skin: CourseCardSkin,
    density: Float, radius: Float, progress: Float? = null, stripe: Boolean = true) {
    val save = canvas.save()
    val path = Path().apply { addRoundRect(rect,radius,radius,Path.Direction.CW) }
    canvas.clipPath(path)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = skin.fill.toArgb(); canvas.drawRect(rect,p)
    progress?.let { p.color=skin.progressFill.toArgb(); canvas.drawRect(rect.left,rect.top,rect.right,rect.top+rect.height()*it.coerceIn(0f,1f),p) }
    skin.gradient?.let {
        val diagonal = 48f*density/kotlin.math.sqrt(2f)
        p.shader = LinearGradient(rect.left,rect.top,rect.left+diagonal,rect.top+diagonal,
            it.map(Color::toArgb).toIntArray(),null,Shader.TileMode.CLAMP)
        canvas.drawRect(rect,p); p.shader=null
    }
    skin.topHighlight?.let {
        p.shader=LinearGradient(rect.left,0f,rect.right,0f,
            intArrayOf(it.copy(alpha=0f).toArgb(),it.toArgb(),it.copy(alpha=0f).toArgb()),null,Shader.TileMode.CLAMP)
        p.strokeWidth=density
        canvas.drawLine(rect.left,rect.top+.5f*density,rect.right,rect.top+.5f*density,p)
        p.shader=null
    }
    if(stripe) skin.stripe?.let {
        val inset = GridTextPolicy.stripeInset(rect.width() / density) * density
        p.color=it.toArgb()
        canvas.drawRoundRect(RectF(rect.left+inset,rect.top+7*density,rect.left+inset+3*density,
            maxOf(rect.top+7*density,rect.bottom-7*density)),2*density,2*density,p)
    }
    skin.outline?.let {
        p.color=it.toArgb();p.style=Paint.Style.STROKE;p.strokeWidth=.5f*density
        canvas.drawRoundRect(rect,radius,radius,p)
    }
    canvas.restoreToCount(save)
}
