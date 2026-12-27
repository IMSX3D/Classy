package com.imsx3d.classy.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.util.AppPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException

data class WidgetEditUiState(
    val currentBinding: Long? = null,
    val availableTables: List<TimeTableEntity> = emptyList(),
    val useAlias: Boolean = false,
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    val transparency: Int = 0,
)

class WidgetEditViewModel(
    val widgetId: Int,
    private val loadAvailableTables: suspend () -> List<TimeTableEntity> = {
        val repo = SleepyApp.get().repository
        val all = repo.getAllTables()
        val counts = all.associate { it.id to repo.countCourses(it.id) }
        WidgetEditCore.filterAvailableTables(all) { counts[it] ?: 0 }
    }
) : ViewModel() {

    private val ctx: Context get() = SleepyApp.get()

    private val _state = MutableStateFlow(WidgetEditUiState())
    val state: StateFlow<WidgetEditUiState> = _state.asStateFlow()

    private var reloadJob: Job? = null

    init { reload() }

    fun reload() {
        reloadJob?.cancel()
        _state.value = _state.value.copy(loading = _state.value.loading || _state.value.loadFailed, loadFailed = false)
        reloadJob = viewModelScope.launch {
            try {
                val available = loadAvailableTables()
                val raw = WidgetBindingStore.get(ctx, widgetId)
                _state.value = WidgetEditUiState(
                    currentBinding = WidgetEditCore.displayBinding(raw),
                    availableTables = available,
                    useAlias = AppPrefs.isWidgetUseAlias(ctx),
                    loading = false,
                    transparency = WidgetBindingStore.transparency(ctx, widgetId),
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.value = _state.value.copy(loading = false, loadFailed = true)
            }
        }
    }

    fun setTransparency(percent: Int) {
        val value = percent.coerceIn(0, 100)
        if (_state.value.transparency == value) return
        WidgetBindingStore.setTransparency(ctx, widgetId, value)
        _state.value = _state.value.copy(transparency = value)
        // Saving must survive a host disappearing while the editor is open.
        runCatching { refreshBackground() }.onFailure {
            android.util.Log.w("WidgetEdit", "Background refresh deferred", it)
        }
    }

    private fun refreshBackground() {
        val provider = AppWidgetManager.getInstance(ctx).getAppWidgetInfo(widgetId)?.provider ?: return
        if (provider.packageName != ctx.packageName) return
        ctx.sendBroadcast(Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
            component = provider
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(widgetId))
        })
    }

    fun setUseAlias(v: Boolean) {
        AppPrefs.setWidgetUseAlias(ctx, v)
        _state.value = _state.value.copy(useAlias = v)
        reload()
        viewModelScope.launch {
            runCatching { WidgetUpdater.notifyDataChanged(ctx) }
        }
    }

    fun setBinding(tableId: Long?) {
        if (tableId == null) WidgetBindingStore.remove(ctx, widgetId)
        else WidgetBindingStore.put(ctx, widgetId, tableId)
        _state.value = _state.value.copy(currentBinding = tableId)
        reload()
        viewModelScope.launch {
            runCatching { WidgetUpdater.notifyDataChanged(ctx) }
        }
    }
}
