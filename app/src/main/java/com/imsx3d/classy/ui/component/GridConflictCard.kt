package com.imsx3d.classy.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.imsx3d.classy.util.CompletedGridMode
import kotlin.math.roundToInt

private data class ConflictTextRequest(val name: String,val sub: String,val width: Int,val height: Int,
    val titleStyle: TextStyle,val infoStyle: TextStyle,val centered: Boolean)

@Composable
internal fun GridConflictCard(name: String,sub: String,skin: CourseCardSkin,shape: Shape,
    titleStyle: TextStyle,infoStyle: TextStyle,centered: Boolean,mode: CompletedGridMode,
    source: MutableInteractionSource?,modifier: Modifier,progress: Float?,onClick: () -> Unit) {
    val interactions=source ?: remember {MutableInteractionSource()}
    val pressed by interactions.collectIsPressedAsState()

    val feedback=MaterialTheme.colorScheme.onSurface.copy(alpha=if(pressed) .08f else .06f)
    val density=LocalDensity.current
    val borderCache=remember {GridCourseBorder()}
    val skinBorderCache=remember {GridCourseBorder()}
    BoxWithConstraints(modifier.padding(2.dp)) {
        val request=with(density) {ConflictTextRequest(name,sub,(maxWidth-8.dp).roundToPx().coerceAtLeast(1),
            (maxHeight-8.dp).roundToPx().coerceAtLeast(0),titleStyle,infoStyle,centered)}
        val plan by rememberGridPageText(request) {measurer ->
            val info=if(sub.isBlank()) null else measurer.measure(sub,infoStyle,maxLines=2,overflow=TextOverflow.Ellipsis,
                constraints=Constraints(maxWidth=request.width,maxHeight=request.height))
            val titleHeight=(request.height-(info?.size?.height ?: 0)).coerceAtLeast(0)
            val titlePaint=if(sub.isBlank()) titleStyle.copy(textAlign=TextAlign.Center) else titleStyle
            val fitted=if(name.any {it.code<128 && it.isLetter()})
                layoutCourseTitle(name,titlePaint,request.width,6,measurer,systemHyphens=true) else null
            val title=measurer.measure(fitted?.text ?: name,fitted?.style ?: titlePaint,
                maxLines=6,overflow=TextOverflow.Ellipsis,
                constraints=Constraints(minWidth=if(sub.isBlank()) request.width else 0,
                    maxWidth=request.width,maxHeight=titleHeight))
            GridCourseTextPlan(buildList {
                val x=((request.width-title.size.width)/2f).roundToInt()
                add(GridTextRun(title,Offset(x.toFloat(),if(centered) ((titleHeight-title.size.height)/2f).roundToInt().toFloat() else 0f),name))
                if(info!=null) add(GridTextRun(info,Offset(((request.width-info.size.width)/2f).roundToInt().toFloat(),titleHeight.toFloat()),sub))
            })
        }
        Box(Modifier.fillMaxSize().gridPagePaint(inputs=listOf(skin, plan, mode, pressed, feedback),shape=shape,frost=if(mode==CompletedGridMode.Hide) null else skin.frost,skin=skin,progress=progress) {
            if(mode!=CompletedGridMode.Hide) {
                drawGridCourseSurface(skin,shape,borderCache,drawBorder=false)
                plan?.runs?.forEach {drawText(it.layout,color=skin.ink,topLeft=it.offset+Offset(4*this.density,4*this.density))}
                if(pressed) drawRect(feedback)
                borderCache.draw(this,shape,conflictBorderColor(skin.fill),1f)
                skin.outline?.let {skinBorderCache.draw(this,shape,it,.5f)}
            }
        }.clickable(interactionSource=interactions,indication=null,onClick=onClick)) {
            plan?.runs?.forEach {run -> Box(Modifier.offset {
                IntOffset(run.offset.x.toInt()+with(density){4.dp.roundToPx()},run.offset.y.toInt()+with(density){4.dp.roundToPx()})
            }.size(with(density){run.layout.size.width.toDp()},with(density){run.layout.size.height.toDp()})
                .semantics {text=AnnotatedString(run.semanticText);getTextLayoutResult {it.add(run.layout);true}}) }
        }
    }
}
