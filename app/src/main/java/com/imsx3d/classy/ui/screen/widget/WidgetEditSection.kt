package com.imsx3d.classy.ui.screen.widget

import androidx.compose.runtime.Composable
import com.imsx3d.classy.data.entity.TimeTableEntity

data class WidgetEditScope(
    val widgetId: Int,
    val currentBinding: Long?,
    val availableTables: List<TimeTableEntity>,
    val onSelectTable: (Long?) -> Unit,
    val useAlias: Boolean = false,
    val onUseAliasChange: (Boolean) -> Unit = {},
)

sealed interface WidgetEditSection {
    val titleRes: Int

    @Composable
    fun Content(scope: WidgetEditScope)
}
