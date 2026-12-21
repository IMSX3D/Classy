package com.imsx3d.classy.widget

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.component.resolveCourseCardSkin
import com.imsx3d.classy.util.*
import com.imsx3d.classy.util.hct.Hct
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class WidgetCourseColorsTest {
    private val values = mutableMapOf<String,Any>()
    private val prefs = Proxy.newProxyInstance(javaClass.classLoader,arrayOf(SharedPreferences::class.java)) { _,method,args ->
        when {
            method.name=="getAll" -> values.toMap()
            method.name=="contains" -> values.containsKey(args!![0])
            method.name.startsWith("get") -> values[args!![0]] ?: args[1]
            else -> error(method.name)
        }
    } as SharedPreferences
    private val context = object: ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name:String,mode:Int)=prefs
    }
    private fun rows() = (0..30).map { i -> CourseEntity(id=i+1L,groupId="g$i",tableId=1,
        courseName="Course $i",day=i%7+1,startNode=1,step=2,startWeek=1,endWeek=20,color="#FF6750A4") }

    @Test fun widgetUsesFullTableSlotsAndTheSameFinalSurfaceForEveryPresetSkinAndState() {
        val all = rows()
        val course = all.last()
        val slots = CourseColorUtil.slotsFor(all)
        val slot=slots.getValue(CourseColorUtil.colorSeed(course))
        val accent=Color(0xFF6750A4)
        for((key,classic) in listOf(null to true,"classic" to true,"default" to true,"spring" to false))
          for(dark in listOf(false,true)) for(preset in CourseColorPreset.entries) for(appearance in CourseAppearance.entries) {
            if(key==null) values.remove(AppPrefs.KEY_THEME) else values[AppPrefs.KEY_THEME]=key
            val ladder=if(classic) com.imsx3d.classy.ui.theme.DefaultUiPalette.create(dark).surfaces else null
            values[AppPrefs.KEY_COURSE_COLOR_PRESET]=preset.name
            values[AppPrefs.KEY_COURSE_COLOR_STYLE]=appearance.style
            values[AppPrefs.KEY_COURSE_COLORLESS]=appearance==CourseAppearance.NEUTRAL
            val snapshot=WidgetCourseColors(context,all,dark,accent)
            val source=CourseColorUtil.paletteFor("",dark,slot).let { (h,s,l)->CourseColorUtil.hslToColor(h,s,l) }
            val emphasis=CourseColorUtil.accentFor("",dark,slot).let { (h,s,l)->CourseColorUtil.hslToColor(h,s,l) }
            for((completed,holiday) in listOf(false to false,true to false,false to true)) {
                val app=resolveCourseCardSkin(appearance,source,dark,completed,holiday,CourseColorParams(preset),
                    slot,Hct.fromInt(accent.toArgb()).hue,emphasis,
                    ladder?.card ?: com.imsx3d.classy.ui.classy.classyGlasenseColors(dark).cardBackground,
                    ladder?.card)
                assertEquals(app,snapshot.skin(course,completed,holiday))
            }
        }
    }

    @Test fun fixedBarRowsAndWidgetColorlessKeepTheirOwnNeutralSurface() {
        val all=rows()
        values[AppPrefs.KEY_COURSE_COLOR_PRESET]=CourseColorPreset.Vivid.name
        values[AppPrefs.KEY_COURSE_COLOR_STYLE]=CourseAppearance.GLASS.style
        val bar=WidgetCourseColors(context,all,false,Color.Red,CourseAppearance.BAR).skin(all.first())
        assertNotNull(bar.stripe)
        assertNull(bar.gradient)
        assertTrue(CourseColorUtil.contrastRatio(bar.ink,bar.fill)>=4.5f)
        values[AppPrefs.KEY_WIDGET_COLORLESS]=true
        val neutral=WidgetCourseColors(context,all,false,Color.Red,CourseAppearance.BAR).skin(all.first())
        assertNull(neutral.stripe)
        val card=com.imsx3d.classy.ui.theme.DefaultUiPalette.create(false).surfaces.card
        assertEquals(resolveCourseCardSkin(CourseAppearance.NEUTRAL,Color.Blue,false,false,false,
            cardSurface=card,neutralSurfaceOverride=card),neutral)
    }
}
