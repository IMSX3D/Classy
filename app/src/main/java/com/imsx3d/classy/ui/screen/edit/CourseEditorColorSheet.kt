package com.imsx3d.classy.ui.screen.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.util.*
import com.imsx3d.classy.util.hct.Hct

@Composable internal fun CourseEditorColorSheet(state: ClassyOverlayState<String>,name: String,onSelected: (String) -> Unit) {
    val context=LocalContext.current
    val dark=com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val params=AppPrefs.getCourseColorParams(context)
    val seed=CourseColorUtil.paletteFor(name,false)
    val base=Hct.fromInt(CourseColorUtil.hslToColorInt(seed.first,seed.second,seed.third))
    val sources=(0 until 8).map {slot ->
        val hue=CourseColorUtil.paletteFor(name,false,slot).first
        Color(Hct.from(hue.toDouble(),base.chroma,base.tone).toInt())
    }
    val hue=com.imsx3d.classy.util.hct.Hct.fromInt(ClassyTheme.colors.accent.toArgb()).hue
    var pending by rememberSaveable {mutableStateOf<String?>(null)}
    val title=stringResource(R.string.course_color)
    ClassySheet.Shell(state,title,onClosed={
        pending?.let {pending=null;onSelected(it)}
    },header={ClassyOverlayTitle(title)}) {
        val choices=listOf("auto" to stringResource(R.string.edit_color_auto))+
            sources.mapIndexed {index,color -> String.format("#%08X",color.toArgb()) to stringResource(R.string.edit_palette_color,index+1)}+
            ("more" to stringResource(R.string.edit_more_colors))
        choices.forEachIndexed {index,(id,label) ->
            Row(Modifier.fillMaxWidth().heightIn(min=56.dp).classyU13RowClick(state.isOpen,androidx.compose.ui.semantics.Role.Button) {
                if (state.requestClose(ClassyCloseSource.Cancel) == ClassyCloseResult.Closed) pending=id
            }.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                if(index in 1..sources.size) Box(Modifier.size(24.dp).clip(ClassyShapes.capsule).background(
                    Color(CourseColorMath.detail(sources[index-1],index-1,dark,params,hue).argb)))
                ClassyText(label)
            }
        }
    }
}
