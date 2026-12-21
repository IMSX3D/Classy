// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

import com.imsx3d.classy.data.entity.CourseEntity

abstract class JwParser(val source: String) {

    abstract fun generateCourseList(): List<JwCourse>

    open fun confidence(): Int = 0

    open fun matchedFeatures(): List<String> = emptyList()
}
