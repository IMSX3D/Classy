package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.theme.SleepyTheme

@Composable
internal fun SettingsTextFieldRow(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    error: String? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = SleepyTheme.fieldColors(inlineRow = true)
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        singleLine = true,
        textStyle = ClassyType.body,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RectangleShape,
        isError = error != null,
        supportingText = error?.let { message -> { Text(message) } },
        trailingIcon = trailingIcon,
        colors = colors.copy(errorIndicatorColor = colors.errorLabelColor),
    )
}
