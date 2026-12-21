package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity

object CourseDisplayUtil {

    fun displayName(course: CourseEntity, useAlias: Boolean): String {
        if (!useAlias) return course.courseName
        val trimmed = course.alias.trim()
        return trimmed.ifEmpty { course.courseName }
    }

    fun displayName(course: CourseEntity, useAliasFor: (CourseEntity) -> Boolean): String =
        displayName(course, useAliasFor(course))
}
