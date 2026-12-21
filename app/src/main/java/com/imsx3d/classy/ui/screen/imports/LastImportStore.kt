package com.imsx3d.classy.ui.screen.imports

import android.content.Context
import android.util.AtomicFile
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.repository.ScheduleRepository
import com.imsx3d.classy.data.undo.UndoManager
import com.imsx3d.classy.data.undo.UndoSnapshot
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

internal fun lastImportJson(value: LastImport): String=JSONObject().put("version",1).put("timeJson",value.timeJson)
    .put("nodesPerDay",value.nodesPerDay).put("authoritative",value.authoritativeGroups).put("courses",JSONArray().apply {
        value.courses.forEach {c ->put(JSONObject().apply {
            put("id",c.id);put("tableId",c.tableId);put("groupId",c.groupId);put("courseName",c.courseName)
            put("teacher",c.teacher);put("room",c.room);put("note",c.note);put("alias",c.alias)
            put("day",c.day);put("startNode",c.startNode);put("step",c.step);put("startWeek",c.startWeek);put("endWeek",c.endWeek)
            put("type",c.type);put("color",c.color);put("colorMode",c.colorMode);put("ownTime",c.ownTime)
            put("isIrregularNode",c.isIrregularNode);put("isIrregularTime",c.isIrregularTime)
            put("startTime",c.startTime);put("endTime",c.endTime);put("credit",c.credit);put("level",c.level)
            put("colorRenderVersion",c.colorRenderVersion)
        })}
    }).toString()

internal fun parseLastImport(text: String): LastImport {
    val obj=JSONObject(text);require(obj.getInt("version")==1)
    val rows=obj.getJSONArray("courses")
    return LastImport((0 until rows.length()).map {index ->val c=rows.getJSONObject(index)
        CourseEntity(id=c.optLong("id"),tableId=c.optLong("tableId"),groupId=c.getString("groupId"),courseName=c.getString("courseName"),
            teacher=c.optString("teacher"),room=c.optString("room"),note=c.optString("note"),alias=c.optString("alias"),
            day=c.getInt("day"),startNode=c.getInt("startNode"),step=c.getInt("step"),startWeek=c.getInt("startWeek"),endWeek=c.getInt("endWeek"),
            type=c.optInt("type"),color=c.getString("color"),colorMode=c.optInt("colorMode"),ownTime=c.optBoolean("ownTime"),
            isIrregularNode=c.optBoolean("isIrregularNode"),isIrregularTime=c.optBoolean("isIrregularTime"),
            startTime=c.optString("startTime"),endTime=c.optString("endTime"),credit=c.optDouble("credit",0.0).toFloat(),level=c.optInt("level"),
            colorRenderVersion=c.optString("colorRenderVersion","legacy"))
    },obj.optString("timeJson"),obj.optInt("nodesPerDay"),obj.optBoolean("authoritative"))
}

internal class LastImportStore(private val root: File) {
    companion object {private val locks=ConcurrentHashMap<String,Any>()}
    private val ioLock=locks.getOrPut(root.absoluteFile.normalize().path) {Any()}
    private fun target(id: Long,suffix: String="json"): AtomicFile {require(id>0);root.mkdirs();return AtomicFile(File(root,"$id.$suffix"))}
    private fun exists(file: AtomicFile)=file.baseFile.exists() || File(file.baseFile.path+".bak").exists()
    fun read(id: Long): String?=synchronized(ioLock) {target(id).let {if(exists(it))it.readFully().toString(Charsets.UTF_8) else null}}
    fun write(id: Long,value: String?)=synchronized(ioLock) {
        val file=target(id)
        if(value==null)file.delete() else atomicWrite(file,value)
    }
    private fun atomicWrite(file: AtomicFile,value: String) {
        val stream=file.startWrite()
        try {stream.write(value.toByteArray());file.finishWrite(stream)} catch(e: Exception) {file.failWrite(stream);throw e}
    }
    fun prepare(id: Long,after: String?,fingerprint: String)=synchronized(ioLock) {atomicWrite(target(id,"pending"),
        JSONObject().put("after",after ?: JSONObject.NULL).put("fingerprint",fingerprint).toString())}
    fun discardPending(id: Long)=synchronized(ioLock) {target(id,"pending").delete()}
    fun pendingIds(): List<Long> = synchronized(ioLock) {root.listFiles().orEmpty().mapNotNull {
        val name=it.name.removeSuffix(".bak").removeSuffix(".new")
        if(name.endsWith(".pending"))name.removeSuffix(".pending").toLongOrNull() else null
    }.distinct()}
    fun recover(id: Long,actualFingerprint: String)=synchronized(ioLock) {
        val pending=target(id,"pending")
        if(!exists(pending)) {pending.delete();return@synchronized}
        val payload=JSONObject(pending.readFully().toString(Charsets.UTF_8))
        if(payload.getString("fingerprint")==actualFingerprint)write(id,if(payload.isNull("after"))null else payload.getString("after"))
        pending.delete()
    }
    fun cleanOrphans(existing: Set<Long>)=synchronized(ioLock) {
        root.listFiles().orEmpty().forEach {file ->
            val id=file.name.substringBefore('.').toLongOrNull()
            if(id!=null && id !in existing && file.name.matches(Regex("\\d+\\.(json|pending)(\\.(bak|new))?")))file.delete()
        }
    }
}

private fun tableFingerprint(table: com.imsx3d.classy.data.entity.TimeTableEntity?,period: com.imsx3d.classy.data.entity.PeriodTableEntity?,courses: List<CourseEntity>): String {
    val text=table.toString()+"\n"+period.toString()+"\n"+courses.sortedBy {it.id}.joinToString("\n")
    return MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") {"%02x".format(it)}
}
private fun snapshotTableFingerprint(snapshot: UndoSnapshot,id: Long): String {
    val table=snapshot.tables.firstOrNull {it.id==id}
    return tableFingerprint(table,snapshot.periodTables.firstOrNull {it.id==table?.periodTableId},snapshot.courses.filter {it.tableId==id})
}
internal suspend fun importTableFingerprint(repo: ScheduleRepository,id: Long): String = repo.readConsistently {
    val table=repo.getTable(id)
    val period=table?.periodTableId?.let {repo.getAllPeriodTables().firstOrNull {p->p.id==it}}
    tableFingerprint(table,period,repo.getCourses(id))
}

fun startLastImportTracking(context: Context,repository: ScheduleRepository) {LastImportCoordinator.start(context.applicationContext,repository)}

suspend fun undoWithLastImportBaseline(context: Context,repository: ScheduleRepository): Boolean =
    LastImportCoordinator.restore(context.applicationContext,repository,false)
suspend fun redoWithLastImportBaseline(context: Context,repository: ScheduleRepository): Boolean =
    LastImportCoordinator.restore(context.applicationContext,repository,true)

internal object LastImportCoordinator {
    private val lock=Mutex()
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var observer: Job?=null
    private data class History(val tableId: Long,val before: String?,val after: String,val beforeFingerprint: String,
        val afterFingerprint: String,val anchor: UndoSnapshot,var undone: Boolean=false,var redo: UndoSnapshot?=null)
    private var history: History?=null
    private fun store(context: Context)=LastImportStore(File(context.filesDir,"last-import"))
    fun start(context: Context,repo: ScheduleRepository) {
        if(observer?.isActive==true)return
        observer=scope.launch {
            try {lock.withLock {withContext(Dispatchers.IO) {
                val files=store(context)
                files.pendingIds().forEach {files.recover(it,importTableFingerprint(repo,it))}
                files.cleanOrphans(repo.getAllTables().map {it.id}.toSet())
            }}} catch(e: CancellationException) {throw e}
            catch(e: Exception) {android.util.Log.w("LastImport","Startup cleanup deferred",e)}
            snapshotFlow {UndoManager.peek() to UndoManager.peekRedo()}.collect {
                try {reconcile(context,repo)} catch(e: CancellationException) {throw e}
                catch(e: Exception) {android.util.Log.w("LastImport","Baseline sync deferred",e)}
            }
        }
    }
    private suspend fun reconcileLocked(context: Context,repo: ScheduleRepository) {
        val item=history ?: return
        val undo=UndoManager.peek();val redo=UndoManager.peekRedo()
        if(!item.undone && undo===item.anchor)return
        if(item.undone && redo!=null && redo===item.redo)return
        val actual=importTableFingerprint(repo,item.tableId)
        if(UndoManager.peek()!==undo || UndoManager.peekRedo()!==redo)return
        if(undo==null && redo!=null && actual==item.beforeFingerprint && snapshotTableFingerprint(redo,item.tableId)==item.afterFingerprint) {
            withContext(Dispatchers.IO) {store(context).write(item.tableId,item.before)}
            item.undone=true;item.redo=redo
        } else if(redo==null && undo!=null && actual==item.afterFingerprint && snapshotTableFingerprint(undo,item.tableId)==item.beforeFingerprint) {
            withContext(Dispatchers.IO) {store(context).write(item.tableId,item.after)}
            item.undone=false
            history=item.copy(anchor=undo)
        } else if(undo!=null || redo!=null)history=null
    }
    suspend fun reconcile(context: Context,repo: ScheduleRepository)=lock.withLock {reconcileLocked(context,repo)}
    suspend fun restore(context: Context,repo: ScheduleRepository,redo: Boolean): Boolean=lock.withLock {
        reconcileLocked(context,repo)
        val item=history?.takeIf {
            if(redo)it.undone && UndoManager.peekRedo()===it.redo else !it.undone && UndoManager.peek()===it.anchor
        }
        val files=store(context)
        if(item!=null)withContext(Dispatchers.IO) {
            files.prepare(item.tableId,if(redo)item.after else item.before,if(redo)item.afterFingerprint else item.beforeFingerprint)
        }
        var completed=false
        var restored=false
        try {
            restored=if(redo)repo.redoLastUndo() else repo.restoreLastSnapshot()
            completed=true
            restored
        } finally {
            withContext(NonCancellable) {
                if(item!=null)try {withContext(Dispatchers.IO) {
                    val fingerprint=if(completed && restored) {
                        if(redo)item.afterFingerprint else item.beforeFingerprint
                    } else importTableFingerprint(repo,item.tableId)
                    files.recover(item.tableId,fingerprint)
                }} catch(e: Exception) {android.util.Log.w("LastImport","History baseline promotion deferred",e)}
                try {reconcileLocked(context,repo)}
                catch(e: Exception) {android.util.Log.w("LastImport","History sync will retry on the next read",e)}
            }
        }
    }
    suspend fun read(context: Context,repo: ScheduleRepository,id: Long): LastImport?=lock.withLock {
        reconcileLocked(context,repo)
        withContext(Dispatchers.IO) {
            val files=store(context);files.recover(id,importTableFingerprint(repo,id))
            files.read(id)?.let(::parseLastImport)
        }
    }
    suspend fun commit(context: Context,repo: ScheduleRepository,targetId: Long?,incoming: LastImport,write: suspend () -> Long): Long=lock.withLock {
        reconcileLocked(context,repo)
        val files=store(context);val text=lastImportJson(incoming)
        val oldUndo=UndoManager.peek()
        var id=targetId ?: 0L;var before: String?=null;var beforeFingerprint="";var afterFingerprint="";var prepared=false
        try {
            repo.atomicEdit {
                beforeFingerprint=if(targetId!=null)importTableFingerprint(repo,targetId) else importTableFingerprint(repo,Long.MAX_VALUE)
                id=write()
                before=withContext(Dispatchers.IO) {files.read(id)}
                afterFingerprint=importTableFingerprint(repo,id)
                withContext(Dispatchers.IO) {files.prepare(id,text,afterFingerprint)}
                prepared=true
            }
        } catch(e: Throwable) {
            if(prepared)withContext(NonCancellable+Dispatchers.IO) {files.discardPending(id)}
            throw e
        }
        withContext(NonCancellable) {
            try {withContext(Dispatchers.IO) {files.recover(id,afterFingerprint)}}
            catch(e: Exception) {android.util.Log.w("LastImport","Baseline promotion deferred",e)}
            val anchor=UndoManager.peek()
            if(anchor!=null && anchor!==oldUndo)history=History(id,before,text,beforeFingerprint,afterFingerprint,anchor)
            else history?.takeIf {!it.undone && it.anchor===anchor && it.tableId==id}?.let {history=it.copy(after=text,afterFingerprint=afterFingerprint)}
        }
        id
    }
}
