package com.imsx3d.classy.util

enum class NavigationPosition(val key: String) {
    Start("start"), End("end");

    companion object {
        fun fromKey(key: String?): NavigationPosition = entries.firstOrNull { it.key == key } ?: Start
    }
}
