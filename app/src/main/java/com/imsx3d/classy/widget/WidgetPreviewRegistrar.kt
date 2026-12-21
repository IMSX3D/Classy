package com.imsx3d.classy.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi

object WidgetPreviewRegistrar {
    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    fun clearLegacyGeneratedPreviews(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        ALL_WIDGET_VARIANTS.forEach { variant ->
            val provider = ComponentName(context, variant.receiverClass)
            try {
                manager.removeWidgetPreview(provider, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
            } catch (error: RuntimeException) {
                Log.w("WidgetPreview", "Unable to clear legacy preview for $provider", error)
            }
        }
    }
}
