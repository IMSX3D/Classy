package com.imsx3d.classy.ui.screen.mine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.classy.background.ScheduleBackgroundSettings
import com.imsx3d.classy.ui.classy.mesh.*
import com.imsx3d.classy.ui.component.SettingsSliderRow
import kotlin.math.roundToInt

@Composable
internal fun MeshBackgroundControls(value: ScheduleBackgroundSettings, enabled:Boolean,
    onChange:(ScheduleBackgroundSettings)->Unit,onFinished:()->Unit,
    onResetMesh: () -> Unit = {
        onChange(value.copy(customMesh = null))
        onFinished()
    }) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    val accent=ClassyTheme.colors.accent
    val hue=MeshRender.oklchHue(accent.red,accent.green,accent.blue)
    val source=value.mesh()
    val spec=if(source.themed) source.copy(themed=false,hues=source.hues.map { normalizeHue(it+hue) }) else source
    fun edit(next:MeshSpec) { onChange(value.copy(customMesh=next.copy(name="Custom",darkHues=null,darkChroma=null,darkGlow=null).sanitized())) }
    TextButton({ expanded=!expanded }) { Text(stringResource(R.string.bg_mesh_designer)) }
    if(!expanded) return
    val hues=stringArrayResource(R.array.bg_hue_names)
    for(i in 0..2) {
        val valueLabel = "${spec.hues[i].roundToInt()}°"
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Text(hues[i],style=ClassyType.callout)
            Text(valueLabel,style=ClassyType.callout.copy(fontFeatureSettings = "tnum"))
        }
        com.imsx3d.classy.ui.classy.ClassySlider(
            value = spec.hues[i],
            onValueChange = { nextHue -> edit(spec.copy(hues = spec.hues.toMutableList().also { it[i] = nextHue })) },
            enabled = enabled, valueRange = 0f..359f, onValueChangeFinished = onFinished,
            spectrum = remember { (0..12).map { Color.hsv(it * 30f, .65f, .9f) } },
            modifier = Modifier.semantics { contentDescription = hues[i]; stateDescription = valueLabel },
        )
    }
    @Composable fun control(label:Int,current:Float,range:ClosedFloatingPointRange<Float>,change:(Float)->Unit) {
        SettingsSliderRow(stringResource(label),"%.2f".format(current),current,change,range,
            onValueChangeFinished=onFinished,enabled=enabled)
    }
    control(R.string.bg_chroma,spec.chroma,MeshSpec.MIN_CHROMA..MeshSpec.MAX_CHROMA) { edit(spec.copy(chroma=it)) }
    control(R.string.bg_glow_strength,spec.glow.strength,0f..MeshSpec.MAX_GLOW_STRENGTH) { edit(spec.copy(glow=spec.glow.copy(strength=it))) }
    control(R.string.bg_glow_radius,spec.glow.radius,MeshSpec.MIN_GLOW_RADIUS..MeshSpec.MAX_GLOW_RADIUS) { edit(spec.copy(glow=spec.glow.copy(radius=it))) }
    control(R.string.bg_glow_stretch,spec.glow.stretch,1f..MeshSpec.MAX_GLOW_STRETCH) { edit(spec.copy(glow=spec.glow.copy(stretch=it))) }
    control(R.string.bg_glow_angle,spec.glow.angle,-3.14f..3.14f) { edit(spec.copy(glow=spec.glow.copy(angle=it))) }
    val flow=(spec.warp.ax+spec.warp.ay)/2
    control(R.string.bg_flow,flow,0f..MeshSpec.MAX_WARP_AMPLITUDE) {
        val factor=it/flow.coerceAtLeast(.01f)
        edit(spec.copy(warp=spec.warp.copy(ax=if(flow==0f) it else spec.warp.ax*factor,ay=if(flow==0f) it else spec.warp.ay*factor)))
    }
    val layoutNames=stringArrayResource(R.array.bg_layout_names)
    MeshPresets.Layouts.withIndex().chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            for((index,layout) in row) FilterChip(spec.layout==layout.second,{
                edit(spec.copy(layout=layout.second));onFinished()
            },label={ Text(layoutNames[index]) },enabled=enabled,modifier=Modifier.weight(1f))
        }
    }
    TextButton({ advanced=!advanced }) { Text(stringResource(R.string.bg_mesh_advanced)) }
    if(advanced) {
        Text(stringResource(R.string.bg_mesh_drag_hint),style=ClassyType.footnote)
        MeshPointEditor(spec,enabled,::edit,onFinished)
        control(R.string.bg_glow_x,spec.glow.x,0f..1f) { edit(spec.copy(glow=spec.glow.copy(x=it))) }
        control(R.string.bg_glow_y,spec.glow.y,0f..1f) { edit(spec.copy(glow=spec.glow.copy(y=it))) }
    }
    Text(stringResource(R.string.bg_mesh_derive),style=ClassyType.footnote)
    TextButton(onResetMesh, enabled = enabled) { Text(stringResource(R.string.bg_mesh_reset)) }
}

@Composable
private fun MeshPointEditor(spec:MeshSpec,enabled:Boolean,onChange:(MeshSpec)->Unit,onFinished:()->Unit) {
    val current by rememberUpdatedState(spec)
    val change by rememberUpdatedState(onChange)
    val finish by rememberUpdatedState(onFinished)
    var moving by remember { mutableStateOf<Offset?>(null) }
    val label=stringResource(R.string.bg_mesh_advanced)
    fun nearest(p:Offset,w:Float,h:Float):Pair<Int,Int> =
        ((p.y/h*(current.layout.size+1)-1).roundToInt().coerceIn(current.layout.indices)) to
            ((p.x/w*(current.layout[0].length+1)-1).roundToInt().coerceIn(current.layout[0].indices))
    fun assign(row:Int,col:Int,role:Char,base:MeshSpec=current):MeshSpec = base.copy(layout=base.layout.toMutableList().also {
        it[row]=it[row].toCharArray().also { chars -> chars[col]=role }.concatToString()
    })
    Canvas(Modifier.fillMaxWidth().height(200.dp).background(ClassyTheme.colors.card)
        .semantics { contentDescription=label }
        .pointerInput(enabled) { if(enabled) detectTapGestures { p ->
            val (r,c)=nearest(p,size.width.toFloat(),size.height.toFloat())
            change(assign(r,c,('0'.code+(current.layout[r][c]-'0'+1)%4).toChar()));finish()
        } }
        .pointerInput(enabled) { if(enabled) {
            var start:Pair<Int,Int>?=null;var light=false
            detectDragGestures(onDragStart={ p ->
                moving=p
                light=(p-Offset(current.glow.x*size.width,current.glow.y*size.height)).getDistance()<24.dp.toPx()
                start=nearest(p,size.width.toFloat(),size.height.toFloat())
            },onDrag={ point,delta ->
                point.consume();moving=(moving ?: point.position)+delta
                if(light) change(current.copy(glow=current.glow.copy(x=(moving!!.x/size.width).coerceIn(0f,1f),y=(moving!!.y/size.height).coerceIn(0f,1f))))
            },onDragCancel={ moving=null },onDragEnd={
                if(!light && start!=null && moving!=null) {
                    val (r,c)=start!!;val (rr,cc)=nearest(moving!!,size.width.toFloat(),size.height.toFloat())
                    change(assign(rr,cc,current.layout[r][c],assign(r,c,current.layout[rr][cc])))
                }
                moving=null;finish()
            })
        } }) {
        val roleColors=listOf(Color(0xFF779CA8),Color(0xFF6979BB),Color(0xFF3A3A4A),Color(0xFFE8A93A))
        spec.layout.forEachIndexed { r,row -> row.forEachIndexed { c,ch ->
            drawCircle(roleColors[ch-'0'],10.dp.toPx(),Offset(size.width*(c+1)/(row.length+1),size.height*(r+1)/(spec.layout.size+1)))
        } }
        drawCircle(Color.White,15.dp.toPx(),Offset(spec.glow.x*size.width,spec.glow.y*size.height))
        drawCircle(Color(0xFFE8A93A),10.dp.toPx(),Offset(spec.glow.x*size.width,spec.glow.y*size.height))
        moving?.let { drawCircle(Color(0xFF6979BB),12.dp.toPx(),it) }
    }
}
