package com.imsx3d.classy.ui.classy

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.util.hct.Hct
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nevoit.glasense.theme.GlasenseColors
import com.nevoit.glasense.theme.GlasenseDarkPalette
import com.nevoit.glasense.theme.GlasenseLightPalette
import com.nevoit.glasense.theme.GlasenseSpecs
import com.nevoit.glasense.theme.GlasenseSpecsStandard
import com.nevoit.glasense.theme.GlasenseSpecsVariant
import com.nevoit.glasense.theme.GlasenseTheme
import com.nevoit.glasense.theme.GlasenseType

object ClassyType {
    val pageTitle = style(32, 40, FontWeight.SemiBold)
    val scheduleTitle = style(28, 36, FontWeight.SemiBold)
    val title = style(20, 28, FontWeight.SemiBold)
    val courseDetailTitle = title.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Heading)
    val headline = style(16, 22, FontWeight.SemiBold, letterSpacing = 0.1)
    val body = style(16, 22, FontWeight.Normal, letterSpacing = 0.2)
    val callout = style(14, 20, FontWeight.Normal, letterSpacing = 0.15)
    val calloutEmphasized = callout.copy(fontWeight = FontWeight.SemiBold)
    val footnote = style(12, 16, FontWeight.Normal, letterSpacing = 0.3)
    val footnoteEmphasized = footnote.copy(fontWeight = FontWeight.SemiBold)
    val caption = style(11, 14, FontWeight.Normal, letterSpacing = 0.3)
    val settingsSection = calloutEmphasized
    val settingsValue = callout
    val importantTime = headline.copy(fontFeatureSettings = "tnum")
    val emphasizedValue = style(28, 36, FontWeight.SemiBold)

    val material = Typography(
        headlineLarge = pageTitle,
        headlineMedium = pageTitle,
        headlineSmall = title,
        titleLarge = title,
        titleMedium = headline,
        titleSmall = callout,
        bodyLarge = body,
        bodyMedium = callout,
        bodySmall = footnote,
        labelLarge = calloutEmphasized,
        labelMedium = footnote,
        labelSmall = caption
    )

    val glasense = GlasenseType(
        largeTitle = pageTitle.copy(fontWeight = FontWeight.Normal),
        largeTitleEmphasized = pageTitle,
        title1 = title.copy(fontWeight = FontWeight.Normal),
        title1Emphasized = title,
        title2 = title.copy(fontWeight = FontWeight.Normal),
        title2Emphasized = title,
        title3 = title.copy(fontWeight = FontWeight.Normal),
        title3Emphasized = title,
        headline = headline,
        body = body,
        bodyEmphasized = headline,
        subHeadline = callout,
        subHeadlineEmphasized = calloutEmphasized,
        footnote = footnote,
        footnoteEmphasized = footnoteEmphasized,
        subHeadline2 = callout
    )

    val all: List<TextStyle>
        get() = listOf(pageTitle, scheduleTitle, title, headline, body, callout, calloutEmphasized, footnote, footnoteEmphasized, caption, emphasizedValue)

    private fun style(size: Int, lineHeight: Int, weight: FontWeight, letterSpacing: Double = 0.0) =
        TextStyle(fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight, letterSpacing = letterSpacing.sp)
}

@Immutable
data class ClassyColors(
    val page: Color,
    val card: Color,
    val elevated: Color,
    val contentPrimary: Color,
    val contentSecondary: Color,
    val contentTertiary: Color,
    val separator: Color,
    val fill: Color,
    val accent: Color,
    val accentSoft: Color,
    val destructive: Color
) {
    private val darkActionHost = Hct.fromInt(page.toArgb()).tone < 50
    private val dangerAction = classyDangerActionColors(destructive.toArgb(), darkActionHost)
    val destructiveContainer = Color(dangerAction.first)
    val onDestructiveContainer = Color(dangerAction.second)
    val errorContent = if (darkActionHost) onDestructiveContainer else destructiveContainer
    val neutralAction = if (!darkActionHost) fill else Color(classyNeutralActionColor(
        fill.toArgb(), page.toArgb(), card.toArgb(), elevated.toArgb()))

    companion object {
        const val SECONDARY_ALPHA = 0.6f

        const val LIGHT_FILL_ALPHA = 0.08f

        fun from(g: GlasenseColors, dark: Boolean,
            ladder: com.imsx3d.classy.ui.theme.SurfaceLadder? = null) = ClassyColors(
            page = g.pageBackground,
            card = g.cardBackground,
            elevated = g.elevatedCardBackground,
            contentPrimary = g.content,
            contentSecondary = if (ladder != null) g.contentVariant else g.content.copy(alpha = SECONDARY_ALPHA),
            contentTertiary = g.content.copy(alpha = 0.35f),
            separator = g.content.copy(alpha = if (dark) 0.12f else 0.08f),
            fill = ladder?.recessed ?: if (dark) g.scrimNormal else g.content.copy(alpha = LIGHT_FILL_ALPHA),
            accent = g.primary,
            accentSoft = g.primary.copy(alpha = if (dark) 0.20f else 0.14f),
            destructive = g.error
        )
    }
}

fun classyGlasenseColors(dark: Boolean): GlasenseColors {
    val base = if (dark) GlasenseDarkPalette else GlasenseLightPalette
    val secondary = base.content.copy(alpha = ClassyColors.SECONDARY_ALPHA)
    return base.copy(contentVariant = secondary, onSegmentedControlBackground = secondary)
}

object ClassySpace {
    val page = 16.dp
    val cardInset = 16.dp
    val rowMin = 48.dp
    val rowMinWithIcon = 52.dp
    val groupGap = 12.dp
    val sectionTop = 24.dp
    val sectionBottom = 8.dp
    val labelGap = 4.dp
    val titleToContent = 20.dp
    val statusToTitle = 12.dp
}

object ClassyTheme {
    val type get() = ClassyType
    val shapes get() = ClassyShapes
    val space get() = ClassySpace

    val colors: ClassyColors
        @Composable get() {
            val source = GlasenseTheme.colors
            val dark = GlasenseTheme.darkTheme
            val ladder = com.imsx3d.classy.ui.theme.LocalSurfaceLadder.current
            return remember(source, dark, ladder) { ClassyColors.from(source, dark, ladder) }
        }
}

internal object ClassyActionPalette {
    const val dangerChromaCap = 36.0
    const val dangerLightTone = 40.0
    const val dangerDarkTone = 30.0
    const val dangerLightInkTone = 100.0
    const val dangerDarkInkTone = 82.0
    const val neutralDarkLift = 8.0
}

internal fun classyMutedDanger(argb: Int): Int = Hct.fromInt(argb).let {
    Hct.from(it.hue, minOf(it.chroma, ClassyActionPalette.dangerChromaCap), it.tone).toInt()
}

internal fun classyDangerActionColors(argb: Int, dark: Boolean): Pair<Int, Int> = Hct.fromInt(argb).let {
    val chroma = minOf(it.chroma, ClassyActionPalette.dangerChromaCap)
    Hct.from(it.hue, chroma, if (dark) ClassyActionPalette.dangerDarkTone else ClassyActionPalette.dangerLightTone).toInt() to
        Hct.from(it.hue, chroma, if (dark) ClassyActionPalette.dangerDarkInkTone else ClassyActionPalette.dangerLightInkTone).toInt()
}

internal fun classyDangerFieldColor(argb: Int, dark: Boolean): Int =
    classyDangerActionColors(argb, dark).let { if (dark) it.second else it.first }

internal fun classyNeutralActionColor(fill: Int, page: Int, card: Int, elevated: Int): Int {
    if (Hct.fromInt(page).tone >= 50) return fill
    val source = Hct.fromInt(fill)
    val host = maxOf(Hct.fromInt(page).tone, Hct.fromInt(card).tone, Hct.fromInt(elevated).tone)
    return Hct.from(source.hue, source.chroma, (host + ClassyActionPalette.neutralDarkLift).coerceAtMost(100.0)).toInt()
}
