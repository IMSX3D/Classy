package com.imsx3d.classy.ui.classy

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.theme.SleepyTheme

@Composable
fun ClassySearchField(value: String, onValueChange: (String) -> Unit, hint: String,
    modifier: Modifier = Modifier) {
    TextField(value = value, onValueChange = onValueChange, modifier = modifier,
        singleLine = true, shape = ClassyShapes.capsule, colors = SleepyTheme.fieldColors(search = true),
        textStyle = ClassyType.callout,
        placeholder = { Text(hint, style = ClassyType.callout) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = if (value.isNotEmpty()) {
            { IconButton(onClick = { onValueChange("") }) {
                Icon(Icons.Outlined.Close, stringResource(R.string.classy_search_clear))
            } }
        } else null)
}
