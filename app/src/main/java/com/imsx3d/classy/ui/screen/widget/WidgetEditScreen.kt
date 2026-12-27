package com.imsx3d.classy.ui.screen.widget

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.initializer
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.component.SupportingText
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.widget.WidgetEditViewModel

@Composable
fun WidgetEditScreen(
    widgetId: Int,
    onBack: () -> Unit
) {
    val vm: WidgetEditViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        key = "widget-edit-$widgetId",
        factory = remember(widgetId) {
            androidx.lifecycle.viewmodel.viewModelFactory {
                initializer { WidgetEditViewModel(widgetId) }
            }
        }
    )
    androidx.compose.runtime.LaunchedEffect(vm) {
        if (!vm.state.value.loading) vm.reload()
    }
    val state by vm.state.collectAsState()

    val sections: List<WidgetEditSection> = remember {
        listOf(WidgetEditScheduleSection)
    }
    val scope = remember(state.currentBinding, state.availableTables, state.useAlias) {
        WidgetEditScope(
            widgetId = widgetId,
            currentBinding = state.currentBinding,
            availableTables = state.availableTables,
            onSelectTable = { vm.setBinding(it) },
            useAlias = state.useAlias,
            onUseAliasChange = { vm.setUseAlias(it) }
        )
    }

    val title = stringResource(R.string.widget_edit_title)
    val hint = stringResource(R.string.widget_instance_hint)
    val listState = rememberLazyListState()
    val palette = rememberDefaultUiPalette(forScheduleDisplay = true)
    val editorContent: LazyListScope.() -> Unit = {
        when {
            state.loading -> item {
                SupportingText(stringResource(R.string.loading))
            }
            state.loadFailed -> item {
                SettingsGroupCard {
                    SettingsGroupRow(
                        title = stringResource(R.string.widget_tables_retry),
                        onClick = vm::reload
                    )
                }
            }
            else -> {
                item { WidgetEditBackground(widgetId, state.transparency, vm::setTransparency) }
                items(sections.size) { idx -> sections[idx].Content(scope) }
            }
        }
    }
    if (palette == null) {
        ClassyScrollingPage(
            title = title,
            onBack = onBack,
            subtitle = hint,
            listState = listState,
            content = editorContent,
        )
    } else {
        val inherited = MaterialTheme.colorScheme
        val colors = remember(inherited, palette) {
            palette.scheduleDisplayScheme(inherited).copy(
                surfaceContainer = palette.surfaces.card,
                primaryContainer = palette.surfaces.card,
                onPrimaryContainer = palette.text,
            )
        }
        CompositionLocalProvider(LocalDefaultUiPalette provides palette) {
            MaterialTheme(colorScheme = colors) {
                ClassyScrollingPage(
                    title = title,
                    onBack = onBack,
                    listState = listState,
                    groupedSpacing = true,
                    containerColor = palette.surfaces.base,
                ) {
                    item { SupportingText(hint) }
                    editorContent()
                }
            }
        }
    }
}
