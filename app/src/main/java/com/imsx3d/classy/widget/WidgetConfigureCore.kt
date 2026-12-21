package com.imsx3d.classy.widget

internal object WidgetConfigureCore {

    const val FIRST_ADD_BINDING: Long = 0L

    fun isFirstAdd(existingBinding: Long?): Boolean = existingBinding == null
}
