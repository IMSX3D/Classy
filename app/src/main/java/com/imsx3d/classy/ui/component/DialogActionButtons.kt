package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.util.DialogActionsLayoutPolicyBridge
import com.imsx3d.classy.util.DialogButtonsLayoutPolicy

@Composable
fun DialogActionButtons(
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String? = null,
    onDismiss: () -> Unit = {},
    thirdText: String? = null,
    onThird: () -> Unit = {},
    destructive: Boolean = false,
    thirdDestructive: Boolean = false,
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    thirdEnabled: Boolean = true,
    confirmModifier: Modifier = Modifier
) {
    val colors = ClassyTheme.colors
    val action = com.imsx3d.classy.ui.theme.primaryActionColors()
    val confirmContainer = if (destructive) colors.destructiveContainer else action.container
    val confirmContent = if (destructive) colors.onDestructiveContainer else action.content
    val thirdContainer = if (thirdDestructive) colors.destructiveContainer else colors.neutralAction
    val thirdContent = if (thirdDestructive) colors.onDestructiveContainer else colors.contentPrimary

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val availableWidth = maxWidth.value
        val labels = listOfNotNull(dismissText, thirdText, confirmText)
        val horizontal = DialogActionsLayoutPolicyBridge.fit(labels, availableWidth)
        val weights = DialogButtonsLayoutPolicy.normalizedWeights(
            labels, DialogActionsLayoutPolicyBridge.LABEL_LARGE_FONT_DP_PER_CJK_CHAR
        )
        var wi = 0

        if (horizontal) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DialogButtonsLayoutPolicy.ROW_GAP_DP.dp)
            ) {
                if (dismissText != null) {
                    BlockButton(
                        text = dismissText,
                        onClick = onDismiss,
                        enabled = dismissEnabled,
                        container = colors.neutralAction,
                        content = colors.contentPrimary,
                        modifier = Modifier.weight(weights[wi++])
                    )
                }
                if (thirdText != null) {
                    BlockButton(
                        text = thirdText,
                        onClick = onThird,
                        enabled = thirdEnabled,
                        container = thirdContainer,
                        content = thirdContent,
                        modifier = Modifier.weight(weights[wi++])
                    )
                }
                BlockButton(
                    text = confirmText,
                    onClick = onConfirm,
                    enabled = confirmEnabled,
                    container = confirmContainer,
                    content = confirmContent,
                    modifier = Modifier.weight(weights[wi++]).then(confirmModifier)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(DialogButtonsLayoutPolicy.ROW_GAP_DP.dp)
            ) {
                if (dismissText != null) {
                    BlockButton(
                        text = dismissText,
                        onClick = onDismiss,
                        container = colors.neutralAction,
                        enabled = dismissEnabled,
                        content = colors.contentPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (thirdText != null) {
                    BlockButton(
                        text = thirdText,
                        onClick = onThird,
                        enabled = thirdEnabled,
                        container = thirdContainer,
                        content = thirdContent,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                BlockButton(
                    text = confirmText,
                    onClick = onConfirm,
                    enabled = confirmEnabled,
                    container = confirmContainer,
                    content = confirmContent,
                    modifier = Modifier.fillMaxWidth().then(confirmModifier)
                )
            }
        }
    }
}

@Composable
private fun BlockButton(
    text: String,
    onClick: () -> Unit,
    container: Color,
    content: Color,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = SleepyTheme.Buttons.regularHeight),
        shape = SleepyTheme.Buttons.shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content
        )
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
