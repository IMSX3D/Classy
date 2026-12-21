package com.imsx3d.classy.util

enum class CourseAppearance(val style: String, val colorless: Boolean) {
    BAR("bar", false), FILL("fill", false), NEUTRAL("fill", true), GLASS("glass", false), VIVID("vivid", false);

    companion object {
        fun fromLegacy(style: String?, colorless: Boolean): CourseAppearance = when {
            colorless -> NEUTRAL
            style == "bar" -> BAR
            style == "glass" -> GLASS
            style == "vivid" -> VIVID
            else -> FILL
        }
    }
}
