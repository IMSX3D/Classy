package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.unit.*

private data class GridLabelRequest(val text: String,val style: TextStyle,val constraints: Constraints,
    val maxLines: Int,val softWrap: Boolean)

@Composable
internal fun GridPageLabel(text: String,color: Color,style: TextStyle,modifier: Modifier=Modifier,
    maxLines: Int=1,softWrap: Boolean=true) {
    if(LocalCourseGridPage.current==null) {Text(text,modifier,color=color,style=style,maxLines=maxLines,softWrap=softWrap);return}
    BoxWithConstraints(modifier) {
        val request=GridLabelRequest(text,style,constraints.copy(minWidth=0,minHeight=0),maxLines,softWrap)
        val layout by rememberGridPageText(request) {it.measure(text,style,maxLines=maxLines,softWrap=softWrap,constraints=request.constraints)}
        val paragraph=layout
        Box(Modifier.fillMaxSize().gridPagePaint(inputs=listOf(paragraph, color)) {
            paragraph?.let {drawText(it,color=color,topLeft=Offset(((size.width-it.size.width)/2).toInt().toFloat(),
                ((size.height-it.size.height)/2).toInt().toFloat()))}
        }.semantics {this.text=AnnotatedString(text);getTextLayoutResult {results->layout?.let {results.add(it);true} ?: false}})
    }
}

@Composable
internal fun GridPageBadge(text: String,fill: Color,ink: Color,style: TextStyle,shape: Shape,
    modifier: Modifier,onClick: () -> Unit) {
    val source=remember {MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()

    val feedback=MaterialTheme.colorScheme.onSurface.copy(alpha=if(pressed) .08f else .06f)
    BoxWithConstraints(modifier.clickable(interactionSource=source,indication=null,onClick=onClick)) {
        val request=GridLabelRequest(text,style,constraints.copy(minWidth=0,minHeight=0),1,false)
        val layout by rememberGridPageText(request) {it.measure(text,style,maxLines=1,softWrap=false,constraints=request.constraints)}
        val paragraph=layout
        Box(Modifier.fillMaxSize().gridPagePaint(inputs=listOf(paragraph, fill, ink, pressed, feedback),shape=shape,pass=3) {
            drawRect(fill)
            paragraph?.let {drawText(it,color=ink,topLeft=Offset(((size.width-it.size.width)/2).toInt().toFloat(),
                ((size.height-it.size.height)/2).toInt().toFloat()))}
            if(pressed) drawRect(feedback)
        })
    }
}
