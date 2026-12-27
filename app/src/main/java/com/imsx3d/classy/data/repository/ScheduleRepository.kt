package com.imsx3d.classy.data.repository

import com.imsx3d.classy.data.jw.coherentSelection
import com.imsx3d.classy.data.AppDatabase
import com.imsx3d.classy.data.diff.DiffResult
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.data.undo.UndoManager
import com.imsx3d.classy.data.undo.UndoSnapshot
import com.imsx3d.classy.SleepyApp
import androidx.room.withTransaction
import com.imsx3d.classy.data.StudioCommitGate
import com.imsx3d.classy.ui.screen.studio.StudioCourseEdit
import com.imsx3d.classy.ui.screen.studio.StudioCourseColor
import com.imsx3d.classy.ui.screen.studio.studioCourseIdentity
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.ConflictLayoutEngine
import com.imsx3d.classy.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.flow.flatMapLatest

class ScheduleRepository(private val db: AppDatabase) {

    private val courseDao = db.courseDao()
    private val tableDao = db.timeTableDao()
    private val periodTableDao = db.periodTableDao()


    val canUndo: Boolean get() = UndoManager.hasSnapshot
    val canRedo: Boolean get() = UndoManager.hasRedoSnapshot

    suspend fun <T> readConsistently(block: suspend () -> T): T = StudioCommitGate.read { db.withTransaction { block() } }

    private val writeMutex = Mutex()
    private class EditContext(val repository: ScheduleRepository) :
        AbstractCoroutineContextElement(Key) {
        companion object Key : CoroutineContext.Key<EditContext>
    }

    suspend fun <T> atomicEdit(recordUndo: Boolean = true, block: suspend () -> T): T = StudioCommitGate.read {
        atomicEditInsideGate(recordUndo, block)
    }

    private suspend fun editWithUndoReceipt(block: suspend () -> Unit): UndoSnapshot? = StudioCommitGate.read {
        var receipt: UndoSnapshot? = null
        atomicEditInsideGate(true, block) { receipt = it }
        receipt
    }

    private suspend fun <T> atomicEditInsideGate(
        recordUndo: Boolean, block: suspend () -> T, onCaptured: ((UndoSnapshot) -> Unit)? = null,
    ): T {
        if (coroutineContext[EditContext]?.repository === this) return block()
        return writeMutex.withLock {
            val before = snapshotCurrent()
            val result = db.withTransaction {
                withContext(EditContext(this@ScheduleRepository)) { block() }
            }
            withContext(NonCancellable) {
                val after = snapshotCurrent()
                if (before != after) {
                    if (recordUndo) {
                        val previous = UndoManager.peek()
                        UndoManager.capture(
                            tables = before.tables, courses = before.courses,
                            defaultTableId = before.defaultTableId, periodTables = before.periodTables,
                            holidayTransfers = before.holidayTransfers
                        )
                        // A nested batch can keep the old slot. Only return this edit's own snapshot.
                        UndoManager.peek()?.takeUnless { it === previous }?.let { onCaptured?.invoke(it) }
                    }
                    (before.tables.map { it.id } - after.tables.map { it.id }.toSet()).forEach {
                        AppPrefs.clearHolidayTransfers(SleepyApp.get(), it)
                    }
                    onDataChanged()
                }
            }
            result
        }
    }

    internal suspend fun studioFailureSnapshot(): Pair<List<TimeTableEntity>, List<CourseEntity>> {
        check(StudioCommitGate.status.value == StudioCommitGate.Status.Failed)
        return db.withTransaction { tableDao.getAll() to courseDao.getAll() }
    }

    internal suspend fun commitStudioColors(edits: List<StudioCourseEdit>, cancel: Boolean,
        afterDatabase: suspend () -> Unit) = writeMutex.withLock {
        val before = snapshotCurrent().let { snapshot -> snapshot.copy(courses = snapshot.courses.map { row ->
            edits.firstOrNull { it.id == row.id && it.tableId == row.tableId }?.before?.apply(row) ?: row
        }) }
        db.withTransaction {
            if (!cancel) edits.filter { it.groupId != null }.distinctBy { it.tableId to it.groupId }.forEach { edit ->
                val members = courseDao.getByGroupId(edit.tableId, requireNotNull(edit.groupId)).map { it.id }.sorted()
                check(members == edit.groupMembers) { "The selected course group changed elsewhere" }
            }
            val updates = edits.mapNotNull { edit ->
                val row = courseDao.getById(edit.id)
                if (cancel) {
                    if (row == null || row.tableId != edit.tableId || StudioCourseColor.from(row) != edit.after) null
                    else edit.before.apply(row)
                } else {
                    check(row != null && row.tableId == edit.tableId) { "A selected course no longer exists" }
                    check(edit.sourceIdentity == null || edit.sourceIdentity == studioCourseIdentity(row)) {
                        "A selected course record changed elsewhere"
                    }
                    val current = StudioCourseColor.from(row)
                    check(current == edit.before || current == edit.after) { "A selected course color changed elsewhere" }
                    if (current == edit.after) null else edit.after.apply(row)
                }
            }
            if (updates.isNotEmpty()) courseDao.updateAll(updates)
        }
        afterDatabase()
        if (!cancel && edits.isNotEmpty()) UndoManager.capture(
            tables = before.tables, courses = before.courses, defaultTableId = before.defaultTableId,
            periodTables = before.periodTables, holidayTransfers = before.holidayTransfers)
    }

    private suspend fun snapshotCurrent(): UndoSnapshot = UndoSnapshot(
        periodTables = periodTableDao.getAll(),
        tables = tableDao.getAll(),
        courses = courseDao.getAll(),
        defaultTableId = tableDao.getDefault()?.id,
        holidayTransfers = tableDao.getAll().associate { it.id to AppPrefs.getHolidayTransfers(SleepyApp.get(), it.id) }
    )

    private suspend fun applySnapshot(snap: UndoSnapshot) {
        db.withTransaction {
            courseDao.deleteAll()
            tableDao.deleteAll()
            periodTableDao.deleteAll()
            periodTableDao.insertAll(snap.periodTables)
            tableDao.insertAll(snap.tables)
            courseDao.insertAll(snap.courses)
            snap.defaultTableId?.let { tableDao.setDefault(it) }
        }
    }

    suspend fun restoreLastSnapshot(expected: UndoSnapshot? = null): Boolean = StudioCommitGate.read { writeMutex.withLock {
        val undoSnap = UndoManager.peek() ?: return@withLock false
        if (expected != null && undoSnap !== expected) return@withLock false
        val redoSnap = snapshotCurrent()
        applySnapshot(undoSnap)
        withContext(NonCancellable) {
            restoreTransfers(undoSnap, redoSnap)
            UndoManager.poll()
            UndoManager.recordRedo(redoSnap)
            com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.DATA,
                com.imsx3d.classy.diagnostics.DiagnosticField.STEP to "undo",
                com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to "success",
                com.imsx3d.classy.diagnostics.DiagnosticField.COUNT to undoSnap.courses.size)
            onDataChanged()
        }
        true
    }

    }

    suspend fun redoLastUndo(): Boolean = StudioCommitGate.read { writeMutex.withLock {
        val redoSnap = UndoManager.peekRedo() ?: return@withLock false
        val undoSnap = snapshotCurrent()
        applySnapshot(redoSnap)
        withContext(NonCancellable) {
            restoreTransfers(redoSnap, undoSnap)
            UndoManager.pollRedo()
            UndoManager.reinsertForRedoSymmetry(undoSnap)
            com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.DATA,
                com.imsx3d.classy.diagnostics.DiagnosticField.STEP to "redo",
                com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to "success",
                com.imsx3d.classy.diagnostics.DiagnosticField.COUNT to redoSnap.courses.size)
            onDataChanged()
        }
        true
    }

    }

    private fun restoreTransfers(target: UndoSnapshot, previous: UndoSnapshot) {
        val ctx = SleepyApp.get()
        (previous.tables.map { it.id } - target.tables.map { it.id }.toSet()).forEach {
            AppPrefs.clearHolidayTransfers(ctx, it)
        }
        target.tables.forEach { table ->
            AppPrefs.setHolidayTransfers(ctx, table.id, target.holidayTransfers[table.id].orEmpty())
        }
    }


    fun observeAllTables(): Flow<List<TimeTableEntity>> = StudioCommitGate.observe { tableDao.observeAll() }

    fun observeTable(id: Long): Flow<TimeTableEntity?> = StudioCommitGate.observe { tableDao.observeById(id) }

    suspend fun getAllTables(): List<TimeTableEntity> = StudioCommitGate.read { tableDao.getAll() }

    suspend fun getTable(id: Long): TimeTableEntity? = StudioCommitGate.read { tableDao.getById(id) }

    suspend fun getDefaultTable(): TimeTableEntity? = StudioCommitGate.read { tableDao.getDefault() }

    suspend fun insertTable(table: TimeTableEntity): Long = atomicEdit() {
        val id = tableDao.insert(table)
        if (table.isDefault || tableDao.count() == 1) {
            tableDao.setDefault(id)
        }
        return@atomicEdit id
    }

    internal suspend fun importAsNewTable(
        table: TimeTableEntity, courses: List<CourseEntity>, keepGroups: Boolean
    ): Long = atomicEdit {
        require(courses.isNotEmpty())
        table.periodTableId?.let { requireNotNull(periodTableDao.getById(it)) }
        val nodes = com.imsx3d.classy.util.TimeTableUtils.maxStandardNode(table.timeJson)
        val id = insertTable(table.copy(id = 0, nodesPerDay = nodes.coerceAtLeast(1)))
        val rows = courses.map { it.copy(id = 0, tableId = id) }
        if (keepGroups) insertCoursesKeepingGroups(rows) else insertCourses(rows)
        setDefault(id)
        id
    }

    suspend fun updateTable(table: TimeTableEntity): Unit = atomicEdit() {
        tableDao.update(table)
        onDataChanged()
    }

    suspend fun updateTableRemappingCourses(table: TimeTableEntity): Unit = atomicEdit() {
        val oldJson = tableDao.getById(table.id)?.timeJson.orEmpty()
        tableDao.update(table)
        if (table.timeJson != oldJson) {
            val courses = courseDao.getByTable(table.id)
            val remapped = courses.map { c ->
                if (c.ownTime) {
                    val mapped = com.imsx3d.classy.util.TimeTableUtils.timeToNode(
                        c.startTime, c.endTime, table.timeJson
                    )
                    if (mapped != null) c.copy(startNode = mapped.first, step = mapped.second) else c
                } else {
                    val (node, step) = com.imsx3d.classy.util.TimeTableUtils.remapCourseNodes(
                        c.startNode, c.step, oldJson, table.timeJson
                    )
                    c.copy(startNode = node, step = step)
                }
            }
            val changed = remapped.filterIndexed { i, c -> c != courses[i] }
            if (changed.isNotEmpty()) courseDao.updateAll(changed)
        }
        onDataChanged()
    }

    suspend fun saveTableEditor(draft: TimeTableEntity, targetPeriodId: Long?): Unit = atomicEdit {
        val stored = checkNotNull(tableDao.getById(draft.id))
        if (targetPeriodId != null) checkNotNull(periodTableDao.getById(targetPeriodId))
        val metadata = stored.copy(name = draft.name, startDate = draft.startDate, maxWeek = draft.maxWeek)
        if (stored.periodTableId != targetPeriodId) {
            updateTable(metadata)
            bindPeriodTable(stored.id, targetPeriodId)
        } else if (targetPeriodId != null) {
            updateTable(metadata)
            val period = checkNotNull(periodTableDao.getById(targetPeriodId))
            savePeriodTable(period.copy(timeJson = draft.timeJson,
                smartConfigJson = draft.smartConfigJson, nodesPerDay = draft.nodesPerDay))
        } else {
            updateTableRemappingCourses(metadata.copy(timeJson = draft.timeJson,
                smartConfigJson = draft.smartConfigJson, nodesPerDay = draft.nodesPerDay))
        }
    }

    suspend fun deleteTable(id: Long): Unit = atomicEdit() {
        tableDao.deleteById(id)
        onDataChanged()
    }

    suspend fun setDefault(id: Long): Unit = atomicEdit(recordUndo = false) {
        tableDao.setDefault(id)
        onDataChanged()
    }


    fun observeAllPeriodTables(): Flow<List<com.imsx3d.classy.data.entity.PeriodTableEntity>> =
        StudioCommitGate.observe { periodTableDao.observeAll() }

    suspend fun getAllPeriodTables(): List<com.imsx3d.classy.data.entity.PeriodTableEntity> =
        StudioCommitGate.read { periodTableDao.getAll() }

    suspend fun getPeriodTable(id: Long): com.imsx3d.classy.data.entity.PeriodTableEntity? =
        StudioCommitGate.read { periodTableDao.getById(id) }

    suspend fun periodTableBoundCount(id: Long): Int = StudioCommitGate.read { periodTableDao.boundTableCount(id) }

    suspend fun effectivePeriodTable(tableId: Long): com.imsx3d.classy.data.entity.PeriodTableEntity? = StudioCommitGate.read {
        val table = tableDao.getById(tableId) ?: return@read null
        val boundId = table.periodTableId ?: return@read null
        periodTableDao.getById(boundId)
    }

    fun observeEffectivePeriodTable(tableId: Long): Flow<com.imsx3d.classy.data.entity.PeriodTableEntity?> =
        StudioCommitGate.observe { tableDao.observeById(tableId)
            .flatMapLatest { table ->
                val boundId: Long? = table?.periodTableId
                if (boundId == null) {
                    kotlinx.coroutines.flow.flowOf<com.imsx3d.classy.data.entity.PeriodTableEntity?>(null)
                } else {
                    periodTableDao.observeById(boundId)
                }
            }

        }

    suspend fun insertPeriodTable(table: com.imsx3d.classy.data.entity.PeriodTableEntity): Long = atomicEdit() {
        val now = System.currentTimeMillis()
        val withStamp = if (table.createdAt == 0L) table.copy(createdAt = now, updatedAt = now) else table
        return@atomicEdit periodTableDao.insert(withStamp)
    }

    suspend fun copyPeriodTable(sourceId: Long): Long = atomicEdit() {
        val src = periodTableDao.getById(sourceId) ?: return@atomicEdit -1L
        val copy = src.copy(
            id = 0,
            name = src.name,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        return@atomicEdit periodTableDao.insert(copy)
    }

    suspend fun copyPeriodTableAs(sourceId: Long, newName: String): Long = atomicEdit() {
        val src = periodTableDao.getById(sourceId) ?: return@atomicEdit -1L
        val copy = src.copy(
            id = 0,
            name = newName,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        return@atomicEdit periodTableDao.insert(copy)
    }

    suspend fun bindPeriodTable(timeTableId: Long, periodTableId: Long?): Unit = atomicEdit() {
        val table = tableDao.getById(timeTableId) ?: return@atomicEdit
        if (periodTableId != null && periodTableDao.getById(periodTableId) == null) return@atomicEdit
        if (table.periodTableId == periodTableId) return@atomicEdit
        db.withTransaction {
            val next = when {
                table.periodTableId == null && periodTableId != null ->
                    TimeTableEntity.snapshotForBind(table, periodTableId)
                table.periodTableId != null && periodTableId == null ->
                    TimeTableEntity.restoredForUnbind(table)
                else -> table.copy(periodTableId = periodTableId)
            }
            tableDao.update(next)
        }
        onDataChanged()
    }

    suspend fun updatePeriodTable(table: com.imsx3d.classy.data.entity.PeriodTableEntity): Unit = atomicEdit() {
        periodTableDao.update(table.copy(updatedAt = System.currentTimeMillis()))
        onDataChanged()
    }

    suspend fun savePeriodTable(
        table: com.imsx3d.classy.data.entity.PeriodTableEntity
    ): Int = atomicEdit() {
        if (periodTableDao.getById(table.id) == null) return@atomicEdit 0
        val boundCount = periodTableDao.boundTableCount(table.id)
        periodTableDao.update(table.copy(updatedAt = System.currentTimeMillis()))
        onDataChanged()
        return@atomicEdit boundCount
    }

    suspend fun deletePeriodTable(id: Long): Boolean = atomicEdit() {
        if (periodTableDao.boundTableCount(id) > 0) return@atomicEdit false
        periodTableDao.deleteById(id)
        onDataChanged()
        return@atomicEdit true
    }

    suspend fun tableCount(): Int = StudioCommitGate.read { tableDao.count() }

    suspend fun findCreatedCourseTable(creationGroupId: String): Long? =
        StudioCommitGate.read { courseDao.findTableByGroupId(creationGroupId) }

    suspend fun saveCourseDrafts(
        selectedTableId: Long?,
        drafts: List<CourseEntity>,
        editingGroupId: String?,
        newTable: TimeTableEntity,
        creationGroupId: String? = null,
        updateTimeJson: (String) -> String
    ): Long = atomicEdit {
        if (editingGroupId == null && creationGroupId != null) {
            require(creationGroupId.isNotBlank())
            courseDao.findTableByGroupId(creationGroupId)?.let { return@atomicEdit it }
        }
        val tableId = selectedTableId ?: insertTable(newTable)
        val table = requireNotNull(getTable(tableId)) { "课表已不存在，请返回重新选择" }
        val groupId = editingGroupId ?: creationGroupId ?: java.util.UUID.randomUUID().toString()
        val fixed = drafts.map { it.copy(tableId = tableId, groupId = groupId) }
        val updatedJson = updateTimeJson(table.timeJson)
        if (editingGroupId != null) {
            val existing = getCourses(tableId).filter { it.groupId == editingGroupId }
            val source = com.imsx3d.classy.util.CourseColorUtil.groupSourceColorHex(existing)
            val reconciled = fixed.map { row ->
                if (row.colorMode == com.imsx3d.classy.data.entity.CourseColorMode.GROUP && source.isNotBlank())
                    row.copy(color = source) else row
            }
            applyDiff(tableId, com.imsx3d.classy.data.diff.RowKeyDiffer.diff(reconciled, existing))
        } else {
            insertCourses(fixed)
        }
        if (updatedJson != table.timeJson) updateTable(table.copy(timeJson = updatedJson))
        tableId
    }


    fun observeCourses(tableId: Long): Flow<List<CourseEntity>> =
        StudioCommitGate.observe { courseDao.observeByTable(tableId) }

    fun observeCoursesByDay(tableId: Long, day: Int): Flow<List<CourseEntity>> =
        StudioCommitGate.observe { courseDao.observeByTableAndDay(tableId, day) }

    suspend fun getCoursesByDayOnce(tableId: Long, day: Int): List<CourseEntity> =
        StudioCommitGate.read { courseDao.getByTableAndDayOnce(tableId, day) }

    suspend fun getCourses(tableId: Long): List<CourseEntity> = StudioCommitGate.read { courseDao.getByTable(tableId) }

    suspend fun getAllCourses(): List<CourseEntity> = StudioCommitGate.read { courseDao.getAll() }

    suspend fun getCourse(id: Long): CourseEntity? = StudioCommitGate.read { courseDao.getById(id) }

    suspend fun insertCourse(course: CourseEntity): Long = atomicEdit() {
        val id = courseDao.insert(course)
        onDataChanged()
        return@atomicEdit id
    }

    suspend fun insertCourses(courses: List<CourseEntity>): List<Long> = atomicEdit() {
        val withGroupIds = assignGroupIds(courses)
        val ids = courseDao.insertAll(withGroupIds)
        onDataChanged()
        return@atomicEdit ids
    }

    suspend fun insertCoursesKeepingGroups(courses: List<CourseEntity>): List<Long> = atomicEdit() {
        val ids = courseDao.insertAll(courses)
        onDataChanged()
        return@atomicEdit ids
    }

    suspend fun replaceCoursesKeepingGroups(tableId: Long, courses: List<CourseEntity>): Unit = atomicEdit() {
        courseDao.replaceAll(tableId, courses)
        onDataChanged()
        pruneDefaultTopPrefs()
    }

    suspend fun updateCourse(course: CourseEntity): Unit = atomicEdit() {
        courseDao.update(course)
        onDataChanged()
    }

    suspend fun moveCourseMeeting(
        expected: CourseEntity,
        sourceWeek: Int,
        targetWeek: Int,
        target: com.imsx3d.classy.util.GridSelection,
        scope: com.imsx3d.classy.util.CourseMoveScope,
        expectedTable: TimeTableEntity,
        expectedTransfers: List<com.imsx3d.classy.util.HolidayTransferEntry>,
        allowConflicts: Boolean = false
    ): Unit = atomicEdit {
        val current = requireNotNull(courseDao.getById(expected.id)) { "课程已删除，请返回课表" }
        require(current == expected) { "课程已发生变化，请重新拖动" }
        val table = requireNotNull(tableDao.getById(current.tableId)) { "课表已删除" }
        val hydrated = table.hydratedWith(table.periodTableId?.let { periodTableDao.getById(it) })
        require(hydrated.timeJson == expectedTable.timeJson && table.startDate == expectedTable.startDate &&
            table.maxWeek == expectedTable.maxWeek &&
            AppPrefs.getHolidayTransfers(SleepyApp.get(), table.id) == expectedTransfers) {
            "课表时间设置已变化，请重新拖动"
        }
        val plan = com.imsx3d.classy.util.CourseMovePlanner.details(current, sourceWeek, targetWeek,
            target, scope, table.maxWeek, hydrated.timeJson)
        val planned = plan.rows
        if (targetWeek == sourceWeek && plan.moved.all {
                it.day == current.day && it.startNode == current.startNode && it.step == current.step &&
                    it.startTime == current.startTime && it.endTime == current.endTime
            }) return@atomicEdit
        val stored = courseDao.getByTable(table.id).filter { it.id != current.id } + plan.retained
        val conflicts = com.imsx3d.classy.util.ConflictDetailReporter.draftConflictDetails(plan.moved, stored,
            arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日"), hydrated.timeJson)
        if (conflicts.isNotEmpty() && !allowConflicts) throw CourseMoveConflictException(
            conflicts.map { "${it.dayText} ${it.nodeRangeText} 节 · ${it.weekText} · ${it.existingName}" }.distinct())
        courseDao.update(planned.first())
        if (planned.size > 1) courseDao.insertAll(planned.drop(1))
    }

    suspend fun getGroupCourses(tableId: Long, groupId: String): List<CourseEntity> =
        StudioCommitGate.read { courseDao.getByGroupId(tableId, groupId) }

    suspend fun updateCourseGroup(tableId: Long, groupId: String, newCourses: List<CourseEntity>): Unit = atomicEdit() {
        if (groupId.isBlank()) {
            courseDao.insertAll(newCourses)
            onDataChanged()
            return@atomicEdit
        }
        courseDao.replaceGroup(tableId, groupId, newCourses)
        onDataChanged()
    }

    suspend fun deleteCourseFromEditor(course: CourseEntity) {
        if (course.groupId.isBlank()) deleteCourse(course.id)
        else deleteCourseGroup(course.tableId, course.groupId)
    }

    suspend fun deleteCourseWeek(
        expected: CourseEntity, week: Int,
        expectedTable: TimeTableEntity? = null,
        expectedTransfers: List<com.imsx3d.classy.util.HolidayTransferEntry>? = null,
    ): UndoSnapshot? = editWithUndoReceipt {
        if (expectedTable != null) {
            val table = requireNotNull(tableDao.getById(expected.tableId))
            val effective = table.hydratedWith(table.periodTableId?.let { periodTableDao.getById(it) })
            require(effective == expectedTable &&
                AppPrefs.getHolidayTransfers(SleepyApp.get(), table.id) == expectedTransfers) {
                "课表或调休已变化，请重新打开详情"
            }
        }
        val current = requireNotNull(courseDao.getById(expected.id)) { "课程已删除，请返回课表" }
        require(current == expected) { "课程已发生变化，请重新打开详情" }
        require(current.inWeek(week)) { "该周没有这次课程，请重新打开详情" }
        val retained = com.imsx3d.classy.util.splitCourseWeeks(current, week)
        if (retained.isEmpty()) courseDao.deleteById(current.id)
        else {
            courseDao.update(retained.first())
            if (retained.size > 1) courseDao.insertAll(retained.drop(1))
        }
        reclaimUnusedEdgeNodes(current.tableId)
        onDataChanged()
        pruneDefaultTopPrefs()
    }

    suspend fun deleteCourse(id: Long): Unit = atomicEdit() {
        val course = courseDao.getById(id) ?: return@atomicEdit
        courseDao.deleteById(id)
        reclaimUnusedEdgeNodes(course.tableId)
        onDataChanged()
        pruneDefaultTopPrefs()
    }

    suspend fun deleteCourseGroup(tableId: Long, groupId: String): Unit = atomicEdit() {
        if (groupId.isBlank()) return@atomicEdit
        courseDao.deleteByGroupId(tableId, groupId)
        reclaimUnusedEdgeNodes(tableId)
        onDataChanged()
        pruneDefaultTopPrefs()
    }

    private suspend fun reclaimUnusedEdgeNodes(tableId: Long) {
        val table = tableDao.getById(tableId) ?: return
        val remaining = courseDao.getByTable(tableId)
        val used = mutableSetOf<Int>()
        remaining.forEach { c ->
            val effStart = if (c.ownTime) {
                com.imsx3d.classy.util.TimeTableUtils.timeToNode(
                    c.startTime, c.endTime, table.timeJson
                )?.first ?: c.startNode
            } else c.startNode
            val end = (effStart + c.step - 1).coerceAtLeast(effStart)
            for (n in effStart..end) used.add(n)
            val storedEnd = c.startNode + c.step - 1
            for (n in c.startNode..storedEnd) used.add(n)
        }
        val reclaimed = com.imsx3d.classy.util.TimeTableUtils.reclaimUnusedEdgeNodes(
            table.timeJson, used
        )
        if (reclaimed != table.timeJson) {
            tableDao.update(table.copy(timeJson = reclaimed))
        }
    }

    suspend fun applyDiff(tableId: Long, diff: DiffResult): Unit = atomicEdit() {
        if (diff.toDelete.isNotEmpty()) courseDao.deleteByIds(diff.toDelete)
        if (diff.toUpdate.isNotEmpty()) courseDao.updateAll(diff.toUpdate)
        if (diff.toInsert.isNotEmpty()) courseDao.insertAll(diff.toInsert)
        if (diff.toDelete.isNotEmpty()) reclaimUnusedEdgeNodes(tableId)
        onDataChanged()
    }

    suspend fun setGroupSourceColor(tableId: Long, groupId: String, hex: String): Unit = atomicEdit() {
        require(groupId.isNotBlank())
        val group = courseDao.getByGroupId(tableId, groupId)
            .filter { it.colorMode == com.imsx3d.classy.data.entity.CourseColorMode.GROUP }
        check(group.isNotEmpty())
        courseDao.updateAll(group.map { it.copy(color = hex) })
        onDataChanged()
    }

    suspend fun countCourses(tableId: Long): Int = StudioCommitGate.read { courseDao.countByTable(tableId) }

    suspend fun totalCourseCount(): Int = StudioCommitGate.read { courseDao.totalCount() }

    suspend fun prepareJwRefresh(tableId: Long, incoming: List<CourseEntity>, school: com.imsx3d.classy.data.jw.JwSchoolInfo)
        = readConsistently {
            val table = checkNotNull(tableDao.getById(tableId)) { "missing" }
            val effective = table.hydratedWith(table.periodTableId?.let { periodTableDao.getById(it) })
            com.imsx3d.classy.data.jw.JwRefresh.plan(table, effective, courseDao.getByTable(tableId), incoming, school)
        }

    suspend fun applyJwRefresh(plan: com.imsx3d.classy.data.jw.JwRefreshPlan,
                              addKeys: Set<String>, removeIds: Set<Long>) = atomicEdit {
        val table = checkNotNull(tableDao.getById(plan.table.id)) { "missing" }
        check(table == plan.table && courseDao.getByTable(table.id) == plan.before &&
            table.hydratedWith(table.periodTableId?.let { periodTableDao.getById(it) }) == plan.effectiveTable) { "stale" }
        check(addKeys.all { key -> plan.additions.any { it.key == key } } &&
            removeIds.all { id -> plan.removals.any { it.course.id == id } }) { "selection" }
        check(plan.coherentSelection(addKeys, removeIds)) { "partial replacement" }
        if (removeIds.isNotEmpty()) courseDao.deleteByIds(removeIds.toList())
        val links = plan.retained.toMutableMap()
        val groups = mutableMapOf<Triple<String, String, String>, String>()
        plan.additions.filter { it.key in addKeys }.forEach { add ->
            val c = add.course
            val group = groups.getOrPut(Triple(c.courseName, c.teacher, c.groupId)) { java.util.UUID.randomUUID().toString() }
            links[add.key] = courseDao.insert(c.copy(id = 0, tableId = table.id, groupId = group))
        }
        val after = courseDao.getByTable(table.id)
        val source = com.imsx3d.classy.data.jw.JwRefresh.encode(plan.school, plan.incoming, links, after,
            com.imsx3d.classy.data.jw.JwRefresh.decode(table.jwSourceJson), inserted = addKeys)
        tableDao.update(table.copy(jwSourceJson = source))
        pruneDefaultTopPrefs()
    }

    suspend fun replaceCourses(tableId: Long, courses: List<CourseEntity>): Unit = atomicEdit() {
        val withGroupIds = assignGroupIds(courses)
        courseDao.replaceAll(tableId, withGroupIds)
        onDataChanged()
        pruneDefaultTopPrefs()
    }

    private suspend fun pruneDefaultTopPrefs() {
        if (coroutineContext[EditContext]?.repository === this) return
        val ctx = SleepyApp.get()
        val stored = AppPrefs.getConflictDefaultTop(ctx)
        if (stored.isEmpty()) return
        val allCourses = courseDao.getAll()
        val timeJson = tableDao.getDefault()?.timeJson
        val pruned = ConflictLayoutEngine.pruneConflictDefaultTop(stored, allCourses, timeJson)
        if (pruned.size != stored.size) {
            AppPrefs.setConflictDefaultTop(ctx, pruned)
        }
    }

    private suspend fun onDataChanged() {
        if (coroutineContext[EditContext]?.repository === this) return
        val app = SleepyApp.get()
        try { pruneDefaultTopPrefs() }
        catch (e: Exception) { android.util.Log.w("ScheduleRepository", "Preference cleanup failed", e) }
        try { WidgetUpdater.notifyDataChanged(app) }
        catch (e: Exception) { android.util.Log.w("ScheduleRepository", "Widget refresh failed", e) }
        app.notificationScheduler.requestReschedule()
    }

    private fun assignGroupIds(courses: List<CourseEntity>): List<CourseEntity> {
        val nameToGroupId = mutableMapOf<String, String>()
        return courses.map { c ->
            val key = c.courseName.trim().replace(Regex("\\s+"), " ").lowercase()
            val gid = nameToGroupId.getOrPut(key) { c.groupId.takeIf { it.isNotBlank() } ?: java.util.UUID.randomUUID().toString() }
            c.copy(groupId = gid)
        }
    }
}
