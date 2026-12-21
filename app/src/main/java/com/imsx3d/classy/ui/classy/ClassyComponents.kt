package com.imsx3d.classy.ui.classy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.component.LocalNavExtraBottomPadding
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.ui.theme.primaryFilledButtonColors


@Composable
fun ClassyText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = ClassyType.body,
    color: Color = ClassyTheme.colors.contentPrimary,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = color,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = overflow
    )
}

@Composable
fun ClassyIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color = ClassyTheme.colors.contentSecondary,
    size: Dp = 20.dp
) {
    Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = modifier.size(size))
}

@Composable
fun Modifier.classyCard(
    color: Color = ClassyTheme.colors.card,
    shape: Shape = ClassyShapes.card
): Modifier = this.clip(shape).background(color)

@Composable
fun ClassyPage(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit
) {
    ClassyPageCanvas(modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier.widthIn(max = ClassyLayout.readingWidth).fillMaxSize(),
            contentPadding = classyPagePadding(),
            verticalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)
        ) {
            item(key = "classy-page-header") {
                ClassyPageTitle(title, subtitle)
            }
            content()
        }
    }
}

@Composable
private fun ClassyPageCanvas(modifier: Modifier, content: @Composable () -> Unit) {
    val colors = ClassyTheme.colors
    Box(modifier.fillMaxSize().background(com.imsx3d.classy.ui.theme.LocalDefaultUiPalette.current?.surfaces?.base ?: colors.page),
        contentAlignment = Alignment.TopCenter) { content() }
}

@Composable
private fun classyPagePadding() = PaddingValues(
    start = ClassySpace.page,
    end = ClassySpace.page,
    top = ClassySpace.statusToTitle,
    bottom = maxOf(ClassySpace.page, LocalNavExtraBottomPadding.current),
)

@Composable
private fun ClassyPageTitle(title: String, subtitle: String?) {
    Column(Modifier.fillMaxWidth().padding(bottom = ClassySpace.titleToContent - ClassySpace.groupGap)) {
        ClassyText(title, Modifier.semantics { heading() }, style = ClassyType.pageTitle)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            ClassyText(subtitle, style = ClassyType.callout, color = ClassyTheme.colors.contentSecondary)
        }
    }
}

@Composable
fun ClassyGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    topSpacing: Dp = ClassySpace.sectionTop - ClassySpace.groupGap,
    cardColor: Color = ClassyTheme.colors.card,
    cardOutline: Color? = null,
    rowDividerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ClassyTheme.colors
    val shape = ClassyTheme.shapes.xl
    Column(modifier.fillMaxWidth()) {
        if (title != null) {
            ClassyText(
                text = title,
                modifier = Modifier
                    .padding(top = topSpacing, bottom = ClassySpace.sectionBottom)
                    .semantics { heading() },
                style = ClassyType.footnote,
                color = colors.contentSecondary
            )
        }
        CompositionLocalProvider(LocalGroupRowDivider provides rowDividerColor) {
            Column(
                Modifier.fillMaxWidth().classyCard(cardColor, shape)
                    .then(if (cardOutline == null) Modifier else Modifier.border(0.5.dp, cardOutline, shape)),
                content = content
            )
        }
        if (footer != null) {
            ClassyText(
                text = footer,
                modifier = Modifier.padding(top = ClassySpace.sectionBottom),
                style = ClassyType.footnote,
                color = colors.contentSecondary
            )
        }
    }
}

private val LocalGroupRowDivider = staticCompositionLocalOf<Color?> { null }

@Composable
fun ClassyRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = false,
    destructive: Boolean = false,
    value: String? = null,
    badge: Boolean = false,
    badgeDescription: String? = null,
    chevron: Boolean = onClick != null,
    iconTreatment: ClassyRowIconTreatment = ClassyRowIconTreatment.Backed,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = ClassyTheme.colors
    val textStart = if (icon != null) ClassySpace.cardInset + IconBlockSize + IconGap else ClassySpace.cardInset
    Column(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.noRippleClickable(onClick).semantics { role = Role.Button } else Modifier)
            .then(if (badge && badgeDescription != null) Modifier.semantics { stateDescription = badgeDescription } else Modifier)
    ) {
        if (showDivider) ClassyDivider(Modifier.padding(start = textStart), LocalGroupRowDivider.current ?: colors.separator)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (icon != null) ClassySpace.rowMinWithIcon else ClassySpace.rowMin)
                .padding(horizontal = ClassySpace.cardInset, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                when (iconTreatment) {
                    ClassyRowIconTreatment.Backed -> ClassyIconBlock(
                        icon, modifier = Modifier.testTag("classy-row-leading-icon"))
                    ClassyRowIconTreatment.Unbacked -> Box(Modifier.size(IconBlockSize)
                        .testTag("classy-row-leading-icon"), contentAlignment = Alignment.Center) {
                        ClassyIcon(icon, size = 18.dp)
                    }
                }
                Spacer(Modifier.size(IconGap))
            }
            Column(Modifier.weight(1f)) {
                ClassyText(title, color = if (destructive) colors.destructive else colors.contentPrimary)
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    ClassyText(subtitle, style = ClassyType.callout, color = colors.contentSecondary)
                }
            }
            if (badge) {
                Spacer(Modifier.size(8.dp))
                ClassyDot()
            }
            if (value != null) {
                Spacer(Modifier.size(8.dp))
                ClassyText(value, style = ClassyType.callout, color = colors.contentSecondary)
            }
            if (trailing != null) {
                Spacer(Modifier.size(8.dp))
                trailing()
            }
            if (chevron) {
                Spacer(Modifier.size(4.dp))
                ClassyIcon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, tint = colors.contentTertiary, size = 18.dp)
            }
        }
    }
}

@Composable
fun ClassyDivider(modifier: Modifier = Modifier, color: Color = ClassyTheme.colors.separator) {
    Box(modifier.fillMaxWidth().height(0.5.dp).background(color))
}

private val IconBlockSize = 28.dp
private val IconGap = 12.dp

enum class ClassyRowIconTreatment { Backed, Unbacked }

@Composable
fun ClassyIconBlock(icon: ImageVector, modifier: Modifier = Modifier) {
    val colors = ClassyTheme.colors
    Box(
        modifier
            .size(IconBlockSize)
            .clip(ClassyShapes.rounded(ClassyShapes.radiusInner))
            .background(colors.fill),
        contentAlignment = Alignment.Center
    ) {
        ClassyIcon(icon, tint = colors.contentSecondary, size = 18.dp)
    }
}

enum class ClassyButtonStyle { Primary, Secondary, Text, Destructive }

@Composable
fun ClassyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ClassyButtonStyle = ClassyButtonStyle.Primary,
    prominent: Boolean = false,
    enabled: Boolean = true
) {
    val c = ClassyTheme.colors
    val buttonColors = when (style) {
        ClassyButtonStyle.Primary -> primaryFilledButtonColors()
        ClassyButtonStyle.Secondary -> ButtonDefaults.buttonColors(containerColor = c.accentSoft, contentColor = c.accent)
        ClassyButtonStyle.Text -> ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = c.accent)
        ClassyButtonStyle.Destructive -> ButtonDefaults.buttonColors(
            containerColor = c.destructiveContainer, contentColor = c.onDestructiveContainer)
    }
    ClassyU13PressSurface(
        enabled = enabled,
        fill = if (enabled) buttonColors.containerColor else buttonColors.disabledContainerColor,
        modifier = modifier.heightIn(min = if (prominent) 56.dp else 48.dp)
            .defaultMinSize(minWidth = ButtonDefaults.MinWidth, minHeight = ButtonDefaults.MinHeight),
        onClick = onClick
    ) {
        Text(text = text, modifier = Modifier.padding(ButtonDefaults.ContentPadding),
            color = if (enabled) buttonColors.contentColor else buttonColors.disabledContentColor,
            style = if (prominent) ClassyType.headline else ClassyType.calloutEmphasized)
    }
}

enum class ClassySelectionStyle { Neutral, Accent }

@Immutable
data class ClassySelectionColors(val container: Color, val content: Color)

@Composable
fun classySelection(style: ClassySelectionStyle = ClassySelectionStyle.Accent): ClassySelectionColors {
    val c = ClassyTheme.colors
    return when (style) {
        ClassySelectionStyle.Neutral -> ClassySelectionColors(container = c.fill, content = c.contentPrimary)
        ClassySelectionStyle.Accent -> ClassySelectionColors(container = c.accentSoft, content = c.accent)
    }
}

@Composable
fun ClassyDot(modifier: Modifier = Modifier, color: Color = ClassyTheme.colors.accent) {
    Box(modifier.size(8.dp).background(color, ClassyShapes.capsule))
}

@Composable
fun ClassyPill(text: String, modifier: Modifier = Modifier) {
    val c = ClassyTheme.colors
    ClassyText(
        text = text,
        modifier = modifier.clip(ClassyShapes.capsule).background(c.card).padding(horizontal = 12.dp, vertical = 6.dp),
        style = ClassyType.callout,
        color = c.contentSecondary
    )
}

@Composable
fun ClassyProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val c = ClassyTheme.colors
    Canvas(modifier.fillMaxWidth().height(4.dp)) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = c.fill, size = size, cornerRadius = radius)
        drawRoundRect(
            color = c.accent,
            size = Size(size.width * progress.coerceIn(0f, 1f), size.height),
            cornerRadius = radius
        )
    }
}

@Composable
fun ClassyEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = ClassyTheme.colors
    Column(
        modifier.fillMaxWidth().classyCard().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) ClassyIcon(icon, size = 32.dp)
        ClassyText(title, style = ClassyType.headline, textAlign = TextAlign.Center)
        if (message != null) {
            ClassyText(message, style = ClassyType.callout, color = c.contentSecondary, textAlign = TextAlign.Center)
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(8.dp))
            ClassyButton(actionLabel, onAction, Modifier.fillMaxWidth())
        }
    }
}
