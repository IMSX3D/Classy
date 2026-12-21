package com.imsx3d.classy.data.diff

import com.imsx3d.classy.data.entity.CourseEntity

object RowKeyDiffer {

    fun diff(drafts: List<CourseEntity>, server: List<CourseEntity>): DiffResult {
        val inserts = mutableListOf<CourseEntity>()
        val updates = mutableListOf<CourseEntity>()
        val deletes = mutableListOf<Long>()

        val serverByGroup = server.groupBy { it.groupId }
        val draftByGroup = drafts.groupBy { it.groupId }

        val allGroups = serverByGroup.keys + draftByGroup.keys

        for (gid in allGroups) {
            if (gid.isBlank()) {
                val s = serverByGroup[gid].orEmpty()
                val d = draftByGroup[gid].orEmpty()
                inserts += d.map { it.copy(id = 0) }
                deletes += s.map { it.id }
                continue
            }

            val s = serverByGroup[gid].orEmpty()
            val d = draftByGroup[gid].orEmpty()

            val sKeyToCourse: Map<RowKey, CourseEntity> =
                s.associateBy(RowKey::of)
            val dKeyToCourse: Map<RowKey, CourseEntity> =
                d.associateBy(RowKey::of)

            for ((key, draftCourse) in dKeyToCourse) {
                val serverCourse = sKeyToCourse[key]
                if (serverCourse == null) {
                    inserts += draftCourse.copy(id = 0)
                } else if (fieldsDiffer(serverCourse, draftCourse)) {
                    updates += draftCourse.copy(id = serverCourse.id)
                }
            }
            for ((key, serverCourse) in sKeyToCourse) {
                if (key !in dKeyToCourse) {
                    deletes += serverCourse.id
                }
            }
        }

        return DiffResult(
            toInsert = inserts,
            toUpdate = updates,
            toDelete = deletes
        )
    }

    private fun fieldsDiffer(a: CourseEntity, b: CourseEntity): Boolean {
        if (a.courseName != b.courseName) return true
        if (a.alias != b.alias) return true
        if (a.note != b.note) return true
        if (a.color != b.color) return true
        if (a.colorMode != b.colorMode) return true
        if (a.colorRenderVersion != b.colorRenderVersion) return true
        if (a.ownTime != b.ownTime) return true
        if (a.startTime != b.startTime) return true
        if (a.endTime != b.endTime) return true
        if (a.credit != b.credit) return true
        if (a.level != b.level) return true
        if (a.tableId != b.tableId) return true
        return false
    }

    @Suppress("unused")
    private fun aliasInDiffAnchor() = Unit
}
