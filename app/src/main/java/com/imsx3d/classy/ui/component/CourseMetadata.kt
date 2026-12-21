package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.imsx3d.classy.ui.classy.ClassyType
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CourseMetadata(
    time: String,
    room: String,
    color: Color,
    modifier: Modifier = Modifier,
    teacher: String = "",
    showIcons: Boolean = true,
    style: TextStyle = ClassyType.callout,
) {
    if (time.isBlank() && room.isBlank() && teacher.isBlank()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val baseline = Modifier.alignByBaseline()
        if (time.isNotBlank()) MetadataItem(time, Icons.Outlined.AccessTime.takeIf { showIcons }, color, style, baseline)
        if (room.isNotBlank()) MetadataItem(room, Icons.Outlined.LocationOn.takeIf { showIcons }, color, style, baseline)
        if (teacher.isNotBlank()) MetadataItem(teacher, null, color, style, baseline)
    }
}

@Composable
internal fun MetadataItem(
    text: String,
    icon: ImageVector?,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textModifier: Modifier = Modifier,
    iconGap: Dp = 4.dp,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(iconGap)) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color,
            modifier = metadataOpticalCenter(style).size(14.dp))
        Text(text, modifier = textModifier.alignByBaseline(), color = color, style = style)
    }
}

@Composable
internal fun RowScope.metadataOpticalCenter(style: TextStyle): Modifier {
    val fontSize = style.fontSize.takeIf { it.isSp } ?: 14.sp
    val capCenterAboveBaseline = with(LocalDensity.current) { (fontSize.toPx() * .35f).roundToInt() }
    return Modifier.alignBy { it.measuredHeight / 2 + capCenterAboveBaseline }
}
