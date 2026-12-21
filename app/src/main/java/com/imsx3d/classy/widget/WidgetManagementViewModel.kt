package com.imsx3d.classy.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imsx3d.classy.SleepyApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import androidx.compose.runtime.Composable
import androidx.activity.compose.LocalActivity
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel

data class PlacedWidgetItem(
    val widgetId: Int,
    val variant: WidgetVariantInfo,
    val tableName: String? = null
)

class WidgetManagementViewModel : ViewModel() {

    private val _state = MutableStateFlow<List<PlacedWidgetItem>?>(null)
    val state: StateFlow<List<PlacedWidgetItem>?> = _state.asStateFlow()
    private var reloadJob: Job? = null

    init { reload() }

    fun reload() {
        if (reloadJob?.isActive == true) return
        reloadJob = viewModelScope.launch {
            val ctx = SleepyApp.get()
            val repo = SleepyApp.get().repository
            val awm = AppWidgetManager.getInstance(ctx)
            val items = withContext(Dispatchers.IO) {
                val nameById = runCatching { repo.getAllTables() }
                    .getOrDefault(emptyList())
                    .associate { it.id to it.name }
                WidgetManagementCore.buildPlacedItems(
                    variants = ALL_WIDGET_VARIANTS,
                    idsFor = { variant ->
                        runCatching {
                            awm.getAppWidgetIds(ComponentName(ctx, variant.receiverClass))
                        }.getOrDefault(intArrayOf())
                    },
                    bindingFor = { id -> WidgetBindingStore.get(ctx, id) },
                    tableNameFor = { bound -> nameById[bound] }
                )
            }
            _state.value = items
        }
    }
}

@Composable
fun rememberWidgetManagementViewModel(): WidgetManagementViewModel = viewModel(
    viewModelStoreOwner = (LocalActivity.current as? ViewModelStoreOwner)
        ?: checkNotNull(LocalViewModelStoreOwner.current)
)
