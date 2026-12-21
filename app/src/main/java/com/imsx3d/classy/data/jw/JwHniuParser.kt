package com.imsx3d.classy.data.jw

import org.jsoup.Jsoup

class JwHniuparser(source: String) : JwParser(source) {

    private val delegate = JwOldZfParser(source)

    override fun generateCourseList(): List<JwCourse> = delegate.generateCourseList()

    override fun confidence(): Int = try {
        if (source.lowercase().contains("bordercolordark=\"#ffffff\"")) 100 else 0
    } catch (e: Exception) { 0 }

    override fun matchedFeatures(): List<String> =
        if (source.lowercase().contains("bordercolordark=\"#ffffff\""))
            listOf("bordercolordark=#FFFFFF") else emptyList()
}
