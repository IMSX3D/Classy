package com.imsx3d.classy.widget

import android.content.Context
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
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.value = _state.value.copy(loading = false, loadFailed = true)
            }
        }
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
