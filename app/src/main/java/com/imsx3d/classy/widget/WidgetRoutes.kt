package com.imsx3d.classy.widget

import android.content.Context
import android.content.Intent
import com.imsx3d.classy.MainActivity

internal object WidgetRoutes {

    fun tapRequestCode(widgetId: Int): Int = widgetId

    const val TAP_FLAGS: Int =
        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP

    fun tapIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = TAP_FLAGS
            putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_SCHEDULE)
        }
}