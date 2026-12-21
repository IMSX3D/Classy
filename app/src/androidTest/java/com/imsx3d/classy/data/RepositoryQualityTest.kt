package com.imsx3d.classy.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.data.parser.ScheduleParser
import com.imsx3d.classy.data.parser.SleepyNativeExporter
import com.imsx3d.classy.data.repository.ScheduleRepository
import com.imsx3d.classy.data.undo.UndoManager
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.HolidayTransferEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RepositoryQualityTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: ScheduleRepository
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private var originalTransfers = emptyList<HolidayTransferEntry>()
    private val table = TimeTableEntity(name = "Quality test", startDate = "2026-09-07")
    private fun course(tableId: Long = 0) = CourseEntity(
        tableId = tableId, groupId = "g", courseName = "Test", day = 1, startNode = 1,
        step = 2, startWeek = 1, endWeek = 20, color = "#123456"
    )

    @Before fun setup() {
        originalTransfers = AppPrefs.getHolidayTransfers(context, 1)
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repo = ScheduleRepository(db)
        UndoManager.clear()
    }

    @After fun cleanup() {
        AppPrefs.setHolidayTransfers(context, 1, originalTransfers)
        db.close()
        UndoManager.clear()
    }

    @Test fun exportedFileRestoresIntoFreshDatabaseAndRepeatedImportCannotReplaceLocalRows() = runBlocking {
        val routine = """[{"node":1,"start":"07:10","end":"07:55"},{"node":2,"start":"08:05","end":"08:50"}]"""
        val file = SleepyNativeExporter.exportFile(table.name, table.startDate, 20, 2, routine,
            listOf(course().copy(room = "A101", type = 1)))
        val parsed = ScheduleParser.parse(file, 0).getOrThrow()
        val draft = TimeTableEntity(name = parsed.tableName, startDate = parsed.startDate, timeJson = parsed.timeJson)
        val first = repo.importAsNewTable(draft, parsed.courses, parsed.groupIdsAuthoritative)
        val restored = repo.getCourses(first).single()
        assertEquals(2, repo.getDefaultTable()?.nodesPerDay)
        assertEquals("A101", restored.room)
        assertTrue(restored.inWeek(3))
        assertFalse(restored.inWeek(2))
        val edited = restored.copy(room = "Local")
        repo.updateCourse(edited)
        val second = repo.importAsNewTable(draft.copy(id = first), listOf(restored), true)
        assertNotEquals(first, second)
        assertEquals(listOf(edited), repo.getCourses(first))
        assertEquals("A101", repo.getCourses(second).single().room)
        assertTrue(repo.restoreLastSnapshot())
        assertEquals(first, repo.getDefaultTable()?.id)
        assertNull(repo.getTable(second))
        assertEquals(listOf(edited), repo.getCourses(first))
    }

    @Test fun firstCourseAndSlotSaveUndoRedoAsOneAction() = runBlocking {
        val json = """[{"node":1,"start":"07:00","end":"08:00"}]"""
        val id = repo.saveCourseDrafts(null, listOf(course()), null, table) { json }
        assertTrue(id > 0)
        assertEquals(id, repo.getCourses(id).single().tableId)
        assertEquals(json, repo.getTable(id)?.timeJson)
        assertTrue(repo.restoreLastSnapshot())
        assertTrue(repo.getAllTables().isEmpty())
        assertTrue(repo.getAllCourses().isEmpty())
        assertTrue(repo.redoLastUndo())
        assertEquals(json, repo.getTable(id)?.timeJson)
        assertEquals(1, repo.getCourses(id).size)
    }

    @Test fun fkFailureRollsBackTableAndKeepsPreviousUndo() = runBlocking {
        repo.insertTable(table)
        val before = UndoManager.peek()
        try {
            repo.atomicEdit {
                repo.insertTable(table.copy(name = "Must roll back"))
                repo.insertCourse(course(9999))
            }
            fail("Expected FK rejection")
        } catch (_: android.database.sqlite.SQLiteConstraintException) { }
        assertEquals(1, repo.tableCount())
        assertEquals(before, UndoManager.peek())
        assertTrue(repo.getAllCourses().isEmpty())
    }

    @Test fun cancelledCompoundEditLeavesNoPartialTable() = runBlocking {
        try {
            repo.atomicEdit {
                repo.insertTable(table)
                throw CancellationException("Fault injection")
            }
        } catch (_: CancellationException) { }
        assertEquals(0, repo.tableCount())
        assertFalse(UndoManager.hasSnapshot)
    }

    @Test fun editCourseAndSlotRevertTogetherOnExistingTable() = runBlocking {
        val id = repo.insertTable(table)
        val oldId = repo.insertCourse(course(id))
        val oldCourse = requireNotNull(repo.getCourse(oldId))
        val before = requireNotNull(repo.getTable(id))
        repo.saveCourseDrafts(id, listOf(oldCourse.copy(room = "New room")), "g", table) { "[]" }
        assertEquals("New room", repo.getCourses(id).single().room)
        assertTrue(repo.restoreLastSnapshot())
        assertEquals(before.timeJson, repo.getTable(id)?.timeJson)
        assertEquals(oldCourse, repo.getCourses(id).single())
    }

    @Test fun deleteTableUndoRedoRestoresAndRemovesTransfers() = runBlocking {
        val id = repo.insertTable(table)
        val transfers = listOf(HolidayTransferEntry(LocalDate.parse("2026-10-01"), LocalDate.parse("2026-10-11"), "h"))
        AppPrefs.setHolidayTransfers(context, id, transfers)
        repo.deleteTable(id)
        assertTrue(AppPrefs.getHolidayTransfers(context, id).isEmpty())
        assertTrue(repo.restoreLastSnapshot())
        assertEquals(transfers, AppPrefs.getHolidayTransfers(context, id))
        assertTrue(repo.redoLastUndo())
        assertTrue(AppPrefs.getHolidayTransfers(context, id).isEmpty())
    }
}
