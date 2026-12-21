package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import com.imsx3d.classy.diagnostics.accentBounds
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.classy.background.BackgroundContrast
import com.imsx3d.classy.ui.classy.glass.*

@Composable
internal fun NeutralTodayHead(day: String, date: String, mark: String?, reserveMark: Boolean,
    scale: Float, cellWidth: Dp, modifier: Modifier, region: String) {
    val glass = LocalClassyGlass.current
    val dark = glass?.dark ?: com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val shape = ClassyShapes.rounded((9*scale).dp)
    val (paint,markerBounds)=rememberNeutralMarkerPaint(dark,ClassyTheme.colors.page,region)
    val overlay=paint.overlay
    val surfaces=paint.surfaces
    val ink=paint.ink
    val accent = LocalSceneAccent.current?.color(AccentRole.Time,surfaces,3f,name="today.mark")?.color ?: ClassyTheme.colors.accent
    val omitCarrier = RenderIsolation.SelectedDay in LocalRenderIsolation.current
    if(com.imsx3d.classy.BuildConfig.DEBUG) SideEffect {
        com.imsx3d.classy.diagnostics.SceneAccentDiagnostics.paints["today.text"] = mapOf(
            "role" to "Text", "color" to ink.toArgb(), "surfaces" to surfaces.map { it.toArgb() },
            "minimum" to surfaces.minOf { BackgroundContrast.ratio(ink.toArgb(),it.toArgb()) },
            "required" to 4.5f, "fallback" to false)
    }
    val markHeight = with(LocalDensity.current) { (16*scale).sp.toDp() }
    Column(modifier,horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        if(reserveMark) Box(Modifier.height(markHeight),contentAlignment=Alignment.Center) {
            if(!mark.isNullOrBlank()) DayMarkBadge(mark,scale)
        }
        Column(Modifier.width(cellWidth).then(markerBounds).accentBounds("today")
            .then(if (omitCarrier) Modifier else Modifier.background(overlay,shape).border(.5.dp,ink.copy(alpha=.22f),shape))
            .padding(vertical=(2*scale).dp),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.Center) {
            Text(day,modifier=Modifier.accentBounds("today.weekday"),color=ink,style=MaterialTheme.typography.labelLarge.copy(letterSpacing=0.sp,
                fontWeight=FontWeight.SemiBold,fontSize=(12*scale).sp,lineHeight=(14*scale).sp),maxLines=1)
            Text(date,color=ink,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=0.sp,
                fontWeight=FontWeight.SemiBold,fontSize=(10*scale).sp,lineHeight=(12*scale).sp),
                modifier=Modifier.padding(top=(2*scale).dp).accentBounds("today.date"),maxLines=1,softWrap=false)
            Box(Modifier.padding(top=(2*scale).dp).width(18.dp).height(3.dp).accentBounds("today.mark")
                .background(accent,ClassyShapes.capsule))
        }
    }
}
