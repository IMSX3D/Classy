package com.imsx3d.classy.ui.screen.widget

import com.imsx3d.classy.ui.component.SettingsResetFeedback
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.SettingsChoiceRow
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SettingsResetRow
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.component.SettingsSection
import com.imsx3d.classy.ui.component.SettingsSwitchRow
import com.imsx3d.classy.ui.component.SupportingText
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.PreferenceGroup
import com.imsx3d.classy.widget.PlacedWidgetItem
import com.imsx3d.classy.widget.WidgetUpdater
import com.imsx3d.classy.widget.rememberWidgetManagementViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun WidgetManagementScreen(
    onBack: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val context = LocalContext.current
    var resetVersion by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    var refreshError by remember { mutableStateOf(false) }
    fun refreshWidgets(showFeedback: Boolean = false) {
        if (showFeedback && refreshing) return
        if (showFeedback) refreshing = true
        scope.launch {
            try {
                WidgetUpdater.notifyDataChanged(context)
                refreshError = false
                if (showFeedback) Toast.makeText(context, R.string.settings_widget_refresh_requested, Toast.LENGTH_SHORT).show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                refreshError = true
            } finally { if (showFeedback) refreshing = false }
        }
    }
    var widgetColorless by remember(resetVersion) { mutableStateOf(AppPrefs.isWidgetColorless(context)) }
    var showTableName by remember(resetVersion) { mutableStateOf(AppPrefs.isWidgetShowTableName(context)) }
    var useAlias by remember(resetVersion) { mutableStateOf(AppPrefs.isWidgetUseAlias(context)) }
    var nearestBusyDay by remember(resetVersion) { mutableStateOf(AppPrefs.isNearestBusyDay(context)) }
    val vm = rememberWidgetManagementViewModel()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.reload()
    }
    val items by vm.state.collectAsState()
    val palette = rememberDefaultUiPalette(forScheduleDisplay = true)
    var nameExpanded by remember { mutableStateOf(false) }

    ClassyScrollingPage(
        title = stringResource(R.string.widget_manage_title),
        onBack = onBack,
        groupedSpacing = true,
        headerSurface = palette?.navigationControlSurface,
        defaultAppearanceContent = palette != null,
    ) {
        item(key = "placed-widgets") {
            SettingsSection(title = stringResource(R.string.widget_placed_title)) {
                val placedWidgets = items
                when {
                    placedWidgets == null -> SupportingText(stringResource(R.string.loading))
                    placedWidgets.isEmpty() -> SupportingText(stringResource(R.string.widget_manage_empty))
                    else -> SettingsGroupCard {
                        placedWidgets.forEachIndexed { index, placed ->
                            key(placed.widgetId) {
                                if (index > 0) SettingsRowDivider()
                                PlacedWidgetRow(item = placed, onClick = { onSelect(placed.widgetId) })
                            }
                        }
                    }
                }
            }
        }
        item(key = "add-widget") { WidgetAddPanel(onRefresh = vm::reload) }
        item(key = "shared-widget-settings") {
            SettingsSection(title = stringResource(R.string.widget_content_section)) {
                SettingsGroupCard {
                    SettingsSwitchRow(
                        title = stringResource(R.string.widget_show_table_name),
                        checked = showTableName,
                        onCheckedChange = {
                            showTableName = it
                            AppPrefs.setWidgetShowTableName(context, it)
                            refreshWidgets()
                        }
                    )
                    SettingsRowDivider()
                    SettingsChoiceRow(
                        title = stringResource(R.string.widget_edit_section_alias),
                        subtitle = stringResource(R.string.widget_alias_hint),
                        options = listOf(stringResource(R.string.settings_name_original), stringResource(R.string.settings_name_alias)),
                        selectedKey = if (useAlias) 1 else 0,
                        onSelect = { index ->
                            val next = index == 1
                            if (next != useAlias) {
                                useAlias = next
                                AppPrefs.setWidgetUseAlias(context, next)
                                refreshWidgets()
                            }
                        },
                        expanded = nameExpanded,
                        onExpandedChange = { nameExpanded = it },
                    )
                    SettingsRowDivider()
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_nearest_busy_day),
                        subtitle = stringResource(R.string.settings_nearest_busy_day_sub),
                        checked = nearestBusyDay,
                        onCheckedChange = {
                            nearestBusyDay = it
                            AppPrefs.setNearestBusyDay(context, it)
                            refreshWidgets()
                        }
                    )
                }
            }
        }
        item(key = "widget-course-style") {
            SettingsSection(title = stringResource(R.string.widget_course_style_section)) {
                SettingsGroupCard {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_widget_colorless),
                        subtitle = stringResource(R.string.settings_widget_colorless_sub),
                        checked = widgetColorless,
                        onCheckedChange = {
                            widgetColorless = it
                            AppPrefs.setWidgetColorless(context, it)
                            refreshWidgets()
                        }
                    )
                }
            }
        }
        item(key = "refresh-widgets") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsGroupCard {
                    SettingsGroupRow(
                        title = stringResource(R.string.mine_refresh_widgets),
                        onClick = if (refreshing) null else ({
                            refreshWidgets(showFeedback = true)
                            vm.reload()
                        }),
                    )
                }
                SettingsResetRow(secondary = true) {
                    if (!SettingsResetFeedback.preferences(context, PreferenceGroup.Widgets) {
                        AppPrefs.resetGroup(context, PreferenceGroup.Widgets)
                    }) return@SettingsResetRow
                    resetVersion++
                    refreshWidgets()
                }
                if (refreshError) Text(stringResource(R.string.settings_widget_refresh_error),
                    color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

@Composable
private fun PlacedWidgetRow(item: PlacedWidgetItem, onClick: () -> Unit) {
    SettingsGroupRow(
        title = stringResource(item.variant.displayNameRes),
        subtitle = item.tableName ?: stringResource(R.string.widget_edit_default_label),
        onClick = onClick,
        trailing = {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    )
}
