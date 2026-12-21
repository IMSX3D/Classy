// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

class JwQzBrParser(source: String) : JwQzParser(source) {

    override fun parseCourseName(infoStr: String): String {
        return infoStr.substringBefore("<br>").trim()
    }

    override fun matchedFeatures(): List<String> =
        super.matchedFeatures() + listOf("br-not-font")
}
