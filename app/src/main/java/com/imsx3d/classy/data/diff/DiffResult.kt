package com.imsx3d.classy.data.diff

import com.imsx3d.classy.data.entity.CourseEntity

data class DiffResult(
    val toInsert: List<CourseEntity>,
    val toUpdate: List<CourseEntity>,
    val toDelete: List<Long>
)
