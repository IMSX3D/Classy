package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.TimeTableUtils
import java.time.LocalTime
import java.util.Locale
import java.util.UUID

internal data class LastImport(val courses: List<CourseEntity>,val timeJson: String="",val nodesPerDay: Int=0,
    val authoritativeGroups: Boolean=false)
internal enum class ReimportKind { Changed, Added, Missing, Unchanged }
internal data class ReimportEntry(val key: String,val kind: ReimportKind,val current: List<CourseEntity>,
    val incoming: List<CourseEntity>,val userEdited: Boolean,val takeIncoming: Boolean) {
    val name get()=(current.firstOrNull() ?: incoming.first()).courseName
}
internal data class ReimportDiff(val entries: List<ReimportEntry>,val currentTime: String,val incomingTime: String,
    val routineChanged: Boolean,val takeRoutine: Boolean,val firstUpdate: Boolean) {
    val identical get()=entries.all {it.kind==ReimportKind.Unchanged} && !routineChanged
    fun selected(choices: Map<String,Boolean>): List<CourseEntity> = entries.flatMap {entry ->
        if(choices[entry.key] ?: entry.takeIncoming) entry.incoming else entry.current
    }
    fun hasChanges(choices: Map<String,Boolean>,schoolRoutine: Boolean): Boolean =
        (routineChanged && schoolRoutine && routineKey(reimportRoutine(this,selectedReimportRows(this,choices,1),true))!=routineKey(currentTime)) || entries.any {entry ->
            !sameReimportCourses(entry.current,if(choices[entry.key] ?: entry.takeIncoming)entry.incoming else entry.current)
        }
}

internal fun normalizedReimportName(name: String): String = name.lowercase(Locale.ROOT)
    .replace(Regex("[（(]\\s*(?:[a-z]?\\d+[a-z0-9\\- /]*|[^()（）]*班[^()（）]*)\\s*[）)]"),"")
    .replace(Regex("[\\s\\u3000]+"),"")

private data class ImportGroup(val key: String,val rows: List<CourseEntity>) {
    val name get()=normalizedReimportName(rows.first().courseName)
    val teachers get()=rows.map {it.teacher.trim().lowercase(Locale.ROOT)}.distinct().sorted()
}
private fun groups(rows: List<CourseEntity>,authority: Boolean): List<ImportGroup> = rows.groupBy {
    val identity=if(authority && it.groupId.isNotBlank())it.groupId else
        normalizedReimportName(it.courseName)+"|"+it.teacher.trim().lowercase(Locale.ROOT)
    normalizedReimportName(it.courseName)+"|"+identity
}.map {(key,value)->ImportGroup(key,value)}

private fun pairGroups(left: List<ImportGroup>,right: List<ImportGroup>): Map<Int,Int> {
    val result=mutableMapOf<Int,Int>()
    left.indices.groupBy {left[it].name}.forEach {(name,l) ->
        val r=right.indices.filter {right[it].name==name}
        if(l.size==1 && r.size==1)result[l.single()]=r.single()
        else l.groupBy {left[it].teachers}.forEach {(teacher,candidates) ->
            val matches=r.filter {right[it].teachers==teacher}
            if(candidates.size==1 && matches.size==1)result[candidates.single()]=matches.single()
        }
    }
    return result
}

private fun comparable(row: CourseEntity,timeJson: String?): CourseEntity {
    val base=row.copy(id=0,tableId=0,groupId="",courseName=normalizedReimportName(row.courseName),teacher=row.teacher.trim(),room=row.room.trim())
    if(row.ownTime || row.isIrregularTime)return base.copy(startNode=0,step=0,ownTime=true,isIrregularTime=true)
    if(timeJson!=null) {
        val slot=TimeTableUtils.parseTimeSlotRows(timeJson).firstOrNull {it.node==row.startNode}
        if(slot?.edgeClass!=null)return base.copy(startNode=if(slot.edgeClass==TimeTableUtils.EdgeClass.Before)0 else 1,step=1,
            isIrregularNode=true,startTime=slot.start,endTime=slot.end)
    }
    return base.copy(startTime="",endTime="")
}
internal fun sameReimportCourses(a: List<CourseEntity>,b: List<CourseEntity>,aTime: String?=null,bTime: String?=null): Boolean =
    a.map {comparable(it,aTime)}.groupingBy {it}.eachCount()==b.map {comparable(it,bTime)}.groupingBy {it}.eachCount()

private fun routineKey(json: String)=TimeTableUtils.parseTimeSlotRows(json).sortedBy {it.node}
internal fun calculateReimportDiff(previous: LastImport?,current: List<CourseEntity>,incoming: LastImport,currentTime: String): ReimportDiff {
    val now=groups(current,true);val next=groups(incoming.courses,incoming.authoritativeGroups)
    val old=groups(previous?.courses.orEmpty(),previous?.authoritativeGroups ?: false)
    val matched=pairGroups(now,next);val nowOld=pairGroups(now,old);val nextOld=pairGroups(next,old)
    val usedNext=matched.values.toSet();val entries=mutableListOf<ReimportEntry>()
    now.forEachIndexed {index,group ->
        val school=matched[index]?.let {next[it]}
        val baseline=nowOld[index]?.let {old[it].rows}
        val edited = if (baseline == null) previous != null
            else !sameReimportCourses(group.rows, baseline, currentTime, previous?.timeJson)
        val kind=when {
            school==null ->ReimportKind.Missing
            sameReimportCourses(group.rows,school.rows,currentTime,incoming.timeJson) ->ReimportKind.Unchanged
            baseline!=null && sameReimportCourses(baseline,school.rows,previous?.timeJson,incoming.timeJson) ->ReimportKind.Unchanged
            else ->ReimportKind.Changed
        }
        entries+=ReimportEntry("current:$index",kind,group.rows,school?.rows.orEmpty(),edited,
            kind==ReimportKind.Changed && !edited)
    }
    next.forEachIndexed {index,group ->if(index !in usedNext) {
        val baselineIndex=nextOld[index]?.takeIf {it !in nowOld.values}
        val baseline=baselineIndex?.let {old[it].rows}
        val kind=if(baseline==null)ReimportKind.Added else if(sameReimportCourses(baseline,group.rows,previous?.timeJson,incoming.timeJson))ReimportKind.Unchanged else ReimportKind.Changed
        entries+=ReimportEntry("incoming:$index",kind,emptyList(),group.rows,baseline!=null,baseline==null)
    }}
    val changed=incoming.timeJson.isNotBlank() && routineKey(currentTime)!=routineKey(incoming.timeJson)
    val routineEdited=previous?.timeJson?.takeIf {it.isNotBlank()}?.let {routineKey(it)!=routineKey(currentTime)} ?: false
    val result=ReimportDiff(entries.sortedWith(compareBy<ReimportEntry> {if(it.kind==ReimportKind.Changed && it.userEdited)0 else 1}),
        currentTime,incoming.timeJson,changed,changed && !routineEdited,previous==null)
    if(changed && routineKey(projectReimport(result,selectedReimportRows(result,emptyMap(),1),true).timeJson)==routineKey(currentTime))
        return result.copy(routineChanged=false,takeRoutine=false)
    return result
}

internal fun selectedReimportRows(diff: ReimportDiff,choices: Map<String,Boolean>,tableId: Long): List<CourseEntity> {
    val reserved=diff.entries.flatMap {it.current}.map {it.groupId}.toMutableSet()
    return diff.entries.flatMap {entry ->
        if(!(choices[entry.key] ?: entry.takeIncoming))entry.current
        else {
            var group=entry.current.firstOrNull()?.groupId ?: entry.incoming.firstOrNull()?.groupId.orEmpty()
            if(group.isBlank() || (entry.current.isEmpty() && group in reserved)) {
                group=UUID.nameUUIDFromBytes("reimport:$tableId:${entry.key}".toByteArray()).toString()
            }
            reserved+=group
            entry.incoming.map {it.copy(id=0,tableId=tableId,groupId=group)}
        }
    }
}

internal data class ReimportProjection(val courses: List<CourseEntity>,val timeJson: String)
internal fun projectReimport(diff: ReimportDiff,rows: List<CourseEntity>,takeSchool: Boolean): ReimportProjection {
    if(!diff.routineChanged || !takeSchool)return ReimportProjection(rows,diff.currentTime)
    val old=TimeTableUtils.parseTimeSlotRows(diff.currentTime)
    val school=TimeTableUtils.parseTimeSlotRows(diff.incomingTime)
    fun edge(c: CourseEntity)=c.isIrregularNode || (if(c.id!=0L)old else school).any {it.node==c.startNode && it.edgeClass!=null}
    val json=TimeTableUtils.mergeMostComplete(
        TimeTableUtils.buildTimeJsonFromRows(old.filter {it.edgeClass==null}),
        TimeTableUtils.buildTimeJsonFromRows(school.filter {it.edgeClass==null}),
        rows.filterNot(::edge).maxOfOrNull {it.startNode+it.step-1} ?: 0)
    val combined=TimeTableUtils.parseTimeSlotRows(json).toMutableList()
    val mappings=mutableMapOf<Pair<Boolean,Int>,Int>()
    fun install(slot: TimeTableUtils.TimeSlotRow,local: Boolean) {
        val equal=combined.firstOrNull {it.edgeClass==slot.edgeClass && it.start==slot.start && it.end==slot.end}
        var node=equal?.node ?: slot.node
        if(equal==null) {
            if(combined.any {it.node==node})node=if(slot.edgeClass==TimeTableUtils.EdgeClass.Before)
                minOf(0,combined.minOf {it.node})-1 else combined.maxOf {it.node}+1
            combined+=slot.copy(node=node)
        }
        mappings[local to slot.node]=node
    }
    school.filter {it.edgeClass!=null}.forEach {install(it,false)}
    val usedOld=rows.filter {it.id!=0L && edge(it)}.map {it.startNode}.toSet()
    old.filter {it.edgeClass!=null && it.node in usedOld}.forEach {install(it,true)}
    val mapped=rows.map {c ->if(!edge(c))c else mappings[(c.id!=0L) to c.startNode]?.let {c.copy(startNode=it)} ?: c}
    return ReimportProjection(mapped,TimeTableUtils.buildTimeJsonFromRows(combined.sortedBy {it.node}))
}
internal fun reimportRoutine(diff: ReimportDiff,rows: List<CourseEntity>,takeSchool: Boolean): String=projectReimport(diff,rows,takeSchool).timeJson

internal fun reimportConflictCount(rows: List<CourseEntity>,timeJson: String): Int {
    fun overlaps(a: CourseEntity,b: CourseEntity): Boolean {
        if(a.day!=b.day || a.groupId==b.groupId)return false
        val lo=maxOf(a.startWeek,b.startWeek);val hi=minOf(a.endWeek,b.endWeek)
        if(lo>hi || (lo..minOf(hi,lo+1)).none {a.inWeek(it)&&b.inWeek(it)})return false
        fun clock(c: CourseEntity)=TimeTableUtils.effectiveCourseTime(c.ownTime||c.isIrregularTime,c.startTime,c.endTime,c.startNode,c.step,timeJson)
            ?.let {(start,end)->runCatching {LocalTime.parse(start) to LocalTime.parse(end)}.getOrNull()}
        val ac=clock(a);val bc=clock(b)
        return if(ac!=null && bc!=null)ac.first<bc.second && bc.first<ac.second
        else a.startNode<=b.startNode+b.step-1 && b.startNode<=a.startNode+a.step-1
    }
    return rows.indices.sumOf {a ->(a+1 until rows.size).count {b ->overlaps(rows[a],rows[b])}}
}
