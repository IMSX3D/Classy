package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.theme.glasenseM3Scheme
import com.imsx3d.classy.ui.theme.noRippleClickable

@Composable
internal fun CompletedCourseSummary(count: Int, expanded: Boolean, onClick: () -> Unit) {
    Text(stringResource(if (expanded) R.string.completed_courses_collapse else R.string.completed_courses_view, count),
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics { role = Role.Button }.noRippleClickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        style = ClassyType.caption, color = glasenseM3Scheme().onSurfaceVariant)
}
