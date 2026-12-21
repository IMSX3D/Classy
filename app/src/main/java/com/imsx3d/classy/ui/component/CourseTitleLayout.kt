package com.imsx3d.classy.ui.component

import androidx.compose.runtime.*
import androidx.compose.ui.text.*
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import com.imsx3d.classy.util.GridTextPolicy

internal val LocalCourseTextMeasurer = staticCompositionLocalOf<TextMeasurer?> { null }
internal data class CourseTitleLayout(val text: String, val style: TextStyle, val layout: TextLayoutResult)

@Composable
internal fun rememberCourseTitle(name: String, style: TextStyle, width: Int, lines: Int,
    measurer: TextMeasurer): CourseTitleLayout = remember(name,style,width,lines,measurer) {
    layoutCourseTitle(name,style,width,lines,measurer,systemHyphens=false)
}

internal fun layoutCourseTitle(name: String, style: TextStyle, width: Int, lines: Int,
    measurer: TextMeasurer, systemHyphens: Boolean): CourseTitleLayout {
    fun measure(text: String, paint: TextStyle) = measurer.measure(text,paint,softWrap=false,maxLines=1).size.width.toFloat()
    val wordTokens = CourseTitleWords.tokens(name)
    val tokens = if (systemHyphens) GridTextPolicy.joinHyphenatedWords(wordTokens) else wordTokens
    val longest = tokens.filterNot { it.isBlank() || it.all { c -> Character.UnicodeScript.of(c.code) == Character.UnicodeScript.HAN } }
        .maxOfOrNull { measure(it,style) } ?: 0f
    val scale = if(systemHyphens) GridTextPolicy.hyphenatedTitleFontScale(longest,width.toFloat())
        else GridTextPolicy.titleFontScale(longest,width.toFloat())
    val fitted = style.copy(fontSize=style.fontSize*scale,lineHeight=style.lineHeight*scale,
        hyphens=if(systemHyphens) Hyphens.Auto else style.hyphens,
        lineBreak=if(systemHyphens) LineBreak.Paragraph else style.lineBreak,
        localeList=if(systemHyphens && longest>width) androidx.compose.ui.text.intl.LocaleList("en-US,zh-CN") else style.localeList)
    val constraints = Constraints(maxWidth = width)
    val identifier = if (systemHyphens && tokens.singleOrNull() == name) {
        GridTextPolicy.wrapGridIdentifier(name, width.toFloat(), lines) { measure(it, fitted) }
    } else null
    val wrapped = identifier ?: GridTextPolicy.wrapTitle(name, width.toFloat(), tokens, canHyphenate = { token ->
        systemHyphens && GridTextPolicy.isDictionaryHyphenCandidate(token) && measure(token, fitted) > width &&
            measurer.measure(token, fitted, constraints = constraints).lineCount <= minOf(lines, 2)
    }) { measure(it, fitted) }
    return CourseTitleLayout(wrapped,fitted,measurer.measure(wrapped,fitted,softWrap=true,maxLines=lines,
        overflow=TextOverflow.Ellipsis,constraints=constraints))
}
