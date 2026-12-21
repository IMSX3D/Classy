package com.imsx3d.classy.widget

import android.appwidget.AppWidgetProvider
import com.imsx3d.classy.R

data class WidgetVariantInfo(
    val receiverClass: Class<out AppWidgetProvider>,
    val displayNameRes: Int,
    val previewLayoutRes: Int
)

val ALL_WIDGET_VARIANTS: List<WidgetVariantInfo> = listOf(
    WidgetVariantInfo(TodaySmallWidgetReceiver::class.java, R.string.widget_today_small_label,
        R.layout.widget_preview_today_small),
    WidgetVariantInfo(TodayWidgetReceiver::class.java,  R.string.widget_today_label,
        R.layout.widget_preview_today),
    WidgetVariantInfo(TwoDayWidgetReceiver::class.java, R.string.widget_twoday_label,
        R.layout.widget_preview_twoday)
)
