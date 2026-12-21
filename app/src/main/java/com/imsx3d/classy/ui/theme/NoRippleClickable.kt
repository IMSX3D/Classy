package com.imsx3d.classy.ui.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal const val TOUCH_FEEDBACK_ALPHA = 0.08f

fun Modifier.noRippleClickable(onClick: () -> Unit): Modifier =
    shapedClickFeedback(null, Dp.Unspecified, Dp.Unspecified, 0.dp, 0.dp, Color.Unspecified, onClick)

fun Modifier.noRippleClickable(
    feedbackShape: Shape,
    feedbackHeight: Dp = Dp.Unspecified,
    feedbackWidth: Dp = Dp.Unspecified,
    feedbackTop: Dp = 0.dp,
    feedbackInset: Dp = 0.dp,
    feedbackInk: Color = Color.Unspecified,
    onClick: () -> Unit,
): Modifier = shapedClickFeedback(feedbackShape, feedbackHeight, feedbackWidth, feedbackTop, feedbackInset, feedbackInk, onClick)

private fun Modifier.shapedClickFeedback(shape: Shape?, height: Dp, width: Dp, top: Dp, inset: Dp,
    feedbackInk: Color, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    val feedback = (if (feedbackInk == Color.Unspecified) MaterialTheme.colorScheme.onSurface else feedbackInk)
        .copy(alpha = TOUCH_FEEDBACK_ALPHA)
    drawWithContent {
        drawContent()
        if (pressed) {
            if (shape == null) drawRect(feedback)
            else {
                val insetPx = inset.roundToPx().toFloat()
                val y = (top.toPx() + insetPx).coerceIn(0f, size.height)
                val h = (if (height == Dp.Unspecified) size.height - y - insetPx else height.toPx()).coerceIn(0f, size.height - y)
                val w = (if (width == Dp.Unspecified) size.width - insetPx * 2 else width.toPx()).coerceIn(0f, size.width)
                val outline = shape.createOutline(Size(w, h), layoutDirection, this)
                translate(left = (size.width - w) / 2, top = y) { drawOutline(outline, feedback) }
            }
        }
    }.clickable(
        interactionSource = source,
        indication = null,
        onClick = onClick
    )
}
