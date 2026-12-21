package com.imsx3d.classy.ui.screen.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.data.repository.ScheduleRepository
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.HolidayRangeOps
import com.imsx3d.classy.util.WeekDisplayContext
import com.imsx3d.classy.util.WeekDisplayResolver
import com.imsx3d.classy.util.HolidayTransferEntry
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class ScheduleState(
    val holidaySnapshot: com.imsx3d.classy.util.ScheduleHolidaySnapshot = com.imsx3d.classy.util.ScheduleHolidaySnapshot(),
    val loading: Boolean = true,
    val tables: List<TimeTableEntity> = emptyList(),
    val selectedTableId: Long? = null,
    val courses: List<CourseEntity> = emptyList(),
    val currentWeek: Int = 1,
    val selectedWeek: Int = 1,
    val weekDisplayContext: WeekDisplayContext? = null,
    val weekDisplayTableId: Long? = null,
    val weekDisplayStartDate: String? = null,
    val weekDisplayMaxWeek: Int? = null,
    val weekSelectionManual: Boolean = false,
    val initialWeekSettled: Boolean = false,
    val nodesPerDay: Int = 12,
    val selectedCourseId: Long? = null,
    val showCourseDialog: Boolean = false,
    val error: String? = null,
    val effectivePeriodTable: com.imsx3d.classy.data.entity.PeriodTableEntity? = null,
    val transfers: List<HolidayTransferEntry> = emptyList()
) {
    val currentWeekCourses: List<CourseEntity>
        get() = effectiveCurrentTable?.let { table ->
            com.imsx3d.classy.util.CourseDateResolver.displayWeek(selectedWeek, table.startDate, table.maxWeek, courses, transfers)
        }.orEmpty()
            .let { list ->
                val tj = effectiveCurrentTable?.timeJson
                if (tj == null) list else list.map { c -> c.normalizeNode(tj) }
            }

    val currentTable: TimeTableEntity?
        get() = tables.find { it.id == selectedTableId }

    val effectiveCurrentTable: TimeTableEntity?
        get() = currentTable?.hydratedWith(effectivePeriodTable)

    fun transferDayFor(date: LocalDate): Int =
        com.imsx3d.classy.util.HolidayRangeOps.HolidayTransferOps.effectiveDayOfWeek(date, transfers)

    fun currentWeekForDisplay(table: TimeTableEntity, today: LocalDate = LocalDate.now()): Int? {
        val context = matchingWeekDisplayContext(table, today) ?: return null
        val parsedStart = parseDisplayStartDate(table) ?: return null
        val actualWeek = java.time.temporal.ChronoUnit.DAYS.between(
            DateUtils.mondayOf(parsedStart), today
        ).div(7).toInt() + 1
        if (context.semesterStatus != DateUtils.SemesterStatus.IN_RANGE ||
            actualWeek !in 1..table.maxWeek || context.actualWeek != actualWeek) return null
        return actualWeek
    }

    fun startDateForDisplay(table: TimeTableEntity, today: LocalDate = LocalDate.now()): String? {
        val parsedStart = parseDisplayStartDate(table) ?: return null
        if (table.id == selectedTableId && matchingWeekDisplayContext(table, today) == null) return null
        return parsedStart.toString()
    }

    private fun matchingWeekDisplayContext(table: TimeTableEntity, today: LocalDate): WeekDisplayContext? {
        val context = weekDisplayContext ?: return null
        val parsedStart = parseDisplayStartDate(table) ?: return null
        if (loading || selectedTableId != table.id || weekDisplayTableId != table.id ||
            weekDisplayStartDate != table.startDate || weekDisplayMaxWeek != table.maxWeek ||
            table.maxWeek < 1 || context.today != today
        ) return null
        val actualWeek = DateUtils.currentWeek(table.startDate, today).coerceIn(1, table.maxWeek)
        return context.takeIf { it.actualWeek == actualWeek }
    }

    private fun parseDisplayStartDate(table: TimeTableEntity): LocalDate? =
        runCatching { LocalDate.parse(table.startDate, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
}

class ScheduleViewModel(
    private val repo: ScheduleRepository = SleepyApp.get().repository
) : ViewModel() {

    private val _state = MutableStateFlow(ScheduleState())
    val state: StateFlow<ScheduleState> = _state.asStateFlow()

    val periodTablesSnapshot = repo.observeAllPeriodTables()
        .map<List<com.imsx3d.classy.data.entity.PeriodTableEntity>, List<com.imsx3d.classy.data.entity.PeriodTableEntity>?> { it }
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), null)

    val allPeriodTables = periodTablesSnapshot
        .map { it.orEmpty() }
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), emptyList())

    private var manualSelectDone = false

    private var coursesJob: Job? = null
    private var coursesLoadGeneration = 0L

    init {
        loadTables()
        viewModelScope.launch {
            com.imsx3d.classy.util.HolidayManager.revision.collect { refreshHolidaySnapshot() }
        }
        viewModelScope.launch {
            AppPrefs.changeBus.collect { key ->
                if (key.startsWith("holiday_transfer_")) refreshTransfer()
                if (key.startsWith("holiday_") || key == "__reset__") refreshHolidaySnapshot()
            }
        }
    }

    private fun loadTables() {
        viewModelScope.launch {
            combine(
                repo.observeAllTables(),
                kotlinx.coroutines.flow.flowOf(LocalDate.now())
            ) { tables, _ -> tables }
                .collect { tables ->
                    if (tables.isEmpty()) {
                        coursesJob?.cancel()
                        coursesLoadGeneration++
                        _state.update {
                            it.copy(
                                loading = false,
                                tables = emptyList(),
                                courses = emptyList(),
                                effectivePeriodTable = null,
                                transfers = emptyList(),
                                initialWeekSettled = false,
                                selectedTableId = null,
                                weekDisplayContext = null,
                                weekDisplayTableId = null,
                                weekDisplayStartDate = null,
                                weekDisplayMaxWeek = null,
                                weekSelectionManual = false
                            )
                        }
                        return@collect
                    }
                    val selectedId = _state.value.selectedTableId
                    val targetId: Long = if (manualSelectDone && selectedId != null && tables.any { t -> t.id == selectedId }) {
                        selectedId
                    } else {
                        tables.find { it.isDefault }?.id ?: tables.first().id
                    }
                    _state.update {
                        val changed = it.selectedTableId != targetId
                        it.copy(tables = tables, selectedTableId = targetId,
                            loading = it.loading || changed,
                            initialWeekSettled = if (changed) false else it.initialWeekSettled,
                            weekSelectionManual = if (changed) false else it.weekSelectionManual)
                    }
                    loadCourses(targetId)
                }
        }
    }

    private fun loadCourses(tableId: Long) {
        coursesJob?.cancel()
        val generation = ++coursesLoadGeneration
        _state.update { it.copy(transfers = AppPrefs.getHolidayTransfers(SleepyApp.get(), tableId)) }
        coursesJob = viewModelScope.launch {
            combine(
                repo.observeCourses(tableId),
                repo.observeEffectivePeriodTable(tableId)
            ) { courses, periodTable -> courses to periodTable }
                .collect { (courses, periodTable) ->
                    val raw = _state.value.tables.find { it.id == tableId }
                    val holidays = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.imsx3d.classy.util.ScheduleHolidaySnapshot.load(
                            SleepyApp.get(), raw?.startDate.orEmpty(), raw?.maxWeek ?: 20)
                    }
                    _state.update { st ->
                        if (!com.imsx3d.classy.util.TableLoadGuard.accepts(
                                st.selectedTableId, tableId, generation, coursesLoadGeneration
                            )) return@update st
                        val rawTable = st.tables.find { it.id == tableId }
                        val table = rawTable?.hydratedWith(periodTable)
                        val displayContext = table?.let {
                            WeekDisplayResolver.resolve(
                                startDate = it.startDate,
                                maxWeek = it.maxWeek,
                                now = LocalDateTime.now(),
                                courses = courses,
                                timeJson = it.timeJson,
                                enabled = false,
                transfers = com.imsx3d.classy.util.AppPrefs.getHolidayTransfers(com.imsx3d.classy.SleepyApp.get(), it.id)
                            )
                        }
                        val week = displayContext?.actualWeek ?: 1
                        st.copy(
                            holidaySnapshot = holidays,
                            loading = false,
                            courses = courses,
                            currentWeek = week,
                            selectedWeek = when {
                                !st.initialWeekSettled -> displayContext?.targetWeek ?: week
                                !st.weekSelectionManual -> displayContext?.targetWeek ?: week
                                else -> st.selectedWeek
                            },
                            weekDisplayContext = displayContext,
                            weekDisplayTableId = tableId.takeIf { displayContext != null },
                            weekDisplayStartDate = table?.startDate.takeIf { displayContext != null },
                            weekDisplayMaxWeek = table?.maxWeek.takeIf { displayContext != null },
                            initialWeekSettled = true,
                            nodesPerDay = table?.nodesPerDay ?: 12,
                            effectivePeriodTable = periodTable
                        )
                    }
                }
        }
    }

    fun selectTable(id: Long) {
        updateSelectedTable(id)
        viewModelScope.launch {
            try {
                repo.setDefault(id)
                com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(
                    com.imsx3d.classy.SleepyApp.get()
                )
            } catch (_: Exception) {}
        }
    }

    private fun updateSelectedTable(id: Long) {
        manualSelectDone = true
        _state.update {
            it.copy(
                loading = true,
                selectedTableId = id,
                initialWeekSettled = false,
                weekSelectionManual = false,
                weekDisplayContext = null,
                weekDisplayTableId = null,
                weekDisplayStartDate = null,
                weekDisplayMaxWeek = null
            )
        }
        loadCourses(id)
    }

    fun duplicateTable(id: Long) {
        viewModelScope.launch { awaitDuplicateTable(id) }
    }

    suspend fun awaitDuplicateTable(id: Long) {
        val source = requireNotNull(repo.getTable(id)) { "Timetable no longer exists" }
        val courses = repo.getCourses(id)
        val existingNames = repo.getAllTables().map { it.name }
        var index = 2
        var name = "${source.name}2"
        while (name in existingNames) { index++; name = "${source.name}$index" }
        repo.atomicEdit {
            val newId = repo.insertTable(
                source.copy(id = 0, name = name, isDefault = false, createdAt = System.currentTimeMillis(),
                    jwSourceJson = "")
            )
            if (courses.isNotEmpty()) {
                val groupMap = courses.associate { it.groupId to java.util.UUID.randomUUID().toString() }
                repo.insertCourses(courses.map { it.copy(id = 0, groupId = groupMap[it.groupId] ?: it.groupId, tableId = newId) })
            }
        }
        try {
            com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(com.imsx3d.classy.SleepyApp.get())
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) { }

    }

    suspend fun createEmptyTable(commitSelection: Boolean = true): Long {
        val existingNames = _state.value.tables.map { it.name }
        var index = _state.value.tables.size + 1
        var name = com.imsx3d.classy.SleepyApp.get().getString(R.string.default_table_with_num, index)
        while (name in existingNames) { index++; name = com.imsx3d.classy.SleepyApp.get().getString(R.string.default_table_with_num, index) }
        val now = LocalDate.now()
        val lastWeekMonday = now.with(java.time.DayOfWeek.MONDAY).minusWeeks(1)
        val isFirstTable = _state.value.tables.isEmpty()
        val table = TimeTableEntity(
            name = name,
            startDate = lastWeekMonday.toString(),
            isDefault = isFirstTable
        )
        val id = repo.insertTable(table)
        if (isFirstTable) {
            repo.setDefault(id)
        }
        if (commitSelection) {
            manualSelectDone = true
            _state.update {
                it.copy(selectedTableId = id, loading = true, initialWeekSettled = false,
                    weekSelectionManual = false, weekDisplayContext = null, weekDisplayTableId = null,
                    weekDisplayStartDate = null, weekDisplayMaxWeek = null)
            }
            loadCourses(id)
        } else {
        }
        try {
            com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(
                com.imsx3d.classy.SleepyApp.get()
            )
        } catch (_: Exception) {}
        return id
    }

    fun updatePeriodTableContent(table: com.imsx3d.classy.data.entity.PeriodTableEntity) {
        viewModelScope.launch {
            repo.savePeriodTable(table)
        }
    }

    suspend fun awaitUpdatePeriodTableContent(table: com.imsx3d.classy.data.entity.PeriodTableEntity) =
        repo.savePeriodTable(table)

    suspend fun saveTableEditor(draft: TimeTableEntity, targetPeriodId: Long?) {
        repo.saveTableEditor(draft, targetPeriodId)
        runCatching { java.time.LocalDate.parse(draft.startDate).toEpochDay() }.getOrNull()?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.let {
            com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.SETTING,
                com.imsx3d.classy.diagnostics.DiagnosticField.SETTING to "semester_start",
                com.imsx3d.classy.diagnostics.DiagnosticField.VALUE to it.toInt())
        }
        com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.SETTING,
            com.imsx3d.classy.diagnostics.DiagnosticField.SETTING to "semester_weeks",
            com.imsx3d.classy.diagnostics.DiagnosticField.VALUE to draft.maxWeek)
    }

    suspend fun awaitDeleteTable(id: Long) {
        repo.deleteTable(id)
        manualSelectDone = false
    }

    fun bindPeriodTable(timeTableId: Long, periodTableId: Long?) {
        viewModelScope.launch { repo.bindPeriodTable(timeTableId, periodTableId) }
    }

    suspend fun copyPeriodTable(sourceId: Long): Long = repo.copyPeriodTable(sourceId)

    suspend fun suggestPeriodTableCopyName(sourceId: Long): String? {
        val src = repo.getAllPeriodTables().firstOrNull { it.id == sourceId } ?: return null
        val courseNames = repo.getAllTables().map { it.name }
        val periodNames = repo.getAllPeriodTables().map { it.name }
        return com.imsx3d.classy.util.TimeTableUtils.suggestUniqueName(
            src.name, courseNames, periodNames
        )
    }

    suspend fun copyPeriodTableAs(sourceId: Long, newName: String): Long {
        val src = repo.getPeriodTable(sourceId) ?: return -1L
        val courseNames = repo.getAllTables().map { it.name }
        val periodNames = repo.getAllPeriodTables().map { it.name }
        if (newName.isNotBlank() && com.imsx3d.classy.util.TimeTableUtils.isTableNameTaken(
                newName, courseNames, periodNames
            )
        ) return -2L
        return repo.copyPeriodTableAs(sourceId, newName.ifBlank { src.name })
    }

    suspend fun getAllCourses(): List<com.imsx3d.classy.data.entity.CourseEntity> = repo.getAllCourses()

    suspend fun deletePeriodTable(id: Long): Boolean = repo.deletePeriodTable(id)

    suspend fun discardNewPeriodTable(id: Long) {
        check(repo.deletePeriodTable(id))
    }

    suspend fun insertPeriodTable(
        name: String,
        timeJson: String = com.imsx3d.classy.util.TimeTableUtils.DEFAULT_TIME_JSON,
        nodesPerDay: Int = 12,
        smartConfigJson: String = ""
    ): Long = repo.insertPeriodTable(
        com.imsx3d.classy.data.entity.PeriodTableEntity(
            name = name, nodesPerDay = nodesPerDay,
            timeJson = timeJson, smartConfigJson = smartConfigJson
        )
    )

    suspend fun insertPeriodTableWithUniqueName(
        name: String,
        defaultName: String,
        timeJson: String = com.imsx3d.classy.util.TimeTableUtils.DEFAULT_TIME_JSON,
        nodesPerDay: Int = 12,
        smartConfigJson: String = ""
    ): Long {
        val courseNames = repo.getAllTables().map { it.name }
        val periodNames = repo.getAllPeriodTables().map { it.name }
        val unique = com.imsx3d.classy.util.TimeTableUtils.suggestUniqueName(
            name, courseNames, periodNames, defaultName = defaultName
        )
        return insertPeriodTable(unique, timeJson, nodesPerDay, smartConfigJson)
    }

    suspend fun getAllTableNamesOnce(): List<String> = repo.getAllTables().map { it.name }

    suspend fun getAllPeriodTableNamesOnce(): List<String> = repo.getAllPeriodTables().map { it.name }

    fun updateTable(table: TimeTableEntity) {
        viewModelScope.launch { repo.updateTable(table) }
    }

    fun updateTableRemappingCourses(table: TimeTableEntity) {
        viewModelScope.launch { repo.updateTableRemappingCourses(table) }
    }

    fun deleteTable(id: Long) {
        viewModelScope.launch {
            repo.deleteTable(id)
            manualSelectDone = false
        }
    }

    suspend fun discardNewTable(newId: Long, fallbackId: Long?) {
        val targetId = repo.atomicEdit {
            repo.deleteTable(newId)
            val remaining = repo.getAllTables()
            val target = remaining.find { it.id == fallbackId }
                ?: remaining.find { it.isDefault }
                ?: remaining.firstOrNull()
            if (target != null && !target.isDefault) repo.setDefault(target.id)
            target?.id
        }
        if (targetId == null) manualSelectDone = false
        else if (_state.value.selectedTableId != targetId) updateSelectedTable(targetId)
    }

    fun changeWeek(week: Int) {
        val maxWeek = _state.value.currentTable?.maxWeek ?: 20
        if (week < 1 || week > maxWeek) return
        _state.update { it.copy(selectedWeek = week, weekSelectionManual = true) }
    }

    private fun recalculateWeekDisplay() {
        val current = _state.value
        val table = current.effectiveCurrentTable ?: return
        val context = WeekDisplayResolver.resolve(
            startDate = table.startDate,
            maxWeek = table.maxWeek,
            now = LocalDateTime.now(),
            courses = current.courses,
            timeJson = table.timeJson,
            enabled = false,
                transfers = com.imsx3d.classy.util.AppPrefs.getHolidayTransfers(com.imsx3d.classy.SleepyApp.get(), table.id)
        )
        _state.update {
            val selected = if (it.weekSelectionManual) it.selectedWeek else context.targetWeek
            it.copy(
                currentWeek = context.actualWeek,
                weekDisplayContext = context,
                weekDisplayTableId = table.id,
                weekDisplayStartDate = table.startDate,
                weekDisplayMaxWeek = table.maxWeek,
                selectedWeek = selected
            )
        }
    }

    suspend fun undoLastChange(): Boolean {
        val ok = repo.restoreLastSnapshot()
        if (ok) manualSelectDone = false
        return ok
    }

    suspend fun redoLastUndo(): Boolean {
        val ok = repo.redoLastUndo()
        if (ok) manualSelectDone = false
        return ok
    }

    fun openCourse(id: Long) {
        _state.update { it.copy(selectedCourseId = id, showCourseDialog = true) }
    }

    fun dismissCourseDialog() {
        _state.update { it.copy(showCourseDialog = false) }
    }

    fun refreshTransfer() {
        val id = _state.value.selectedTableId ?: return
        _state.update { it.copy(transfers = AppPrefs.getHolidayTransfers(SleepyApp.get(), id)) }
    }

    private fun refreshHolidaySnapshot() {
        val table = _state.value.currentTable ?: return
        viewModelScope.launch {
            val snapshot = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.imsx3d.classy.util.ScheduleHolidaySnapshot.load(SleepyApp.get(), table.startDate, table.maxWeek)
            }
            _state.update { if (it.currentTable == table) it.copy(holidaySnapshot = snapshot) else it }
        }
    }

    fun addEmptyCourse() {
        viewModelScope.launch {
            val tableId = _state.value.selectedTableId
                ?: createEmptyTable()
            val empty = CourseEntity(
                groupId = java.util.UUID.randomUUID().toString(),
                tableId = tableId,
                courseName = com.imsx3d.classy.SleepyApp.get().getString(com.imsx3d.classy.R.string.new_course),
                teacher = "",
                room = "",
                day = DateUtils.todayDayOfWeek(),
                startNode = 1,
                step = 1,
                startWeek = _state.value.currentWeek,
                endWeek = _state.value.currentWeek + 16,
                color = "#FF6750A4"
            )
            val id = repo.insertCourse(empty)
            openCourse(id)
        }
    }

    fun updateCourse(course: CourseEntity) {
        viewModelScope.launch { repo.updateCourse(course) }
    }

    fun deleteCourse(id: Long) {
        viewModelScope.launch {
            repo.deleteCourse(id)
            dismissCourseDialog()
        }
    }
}
