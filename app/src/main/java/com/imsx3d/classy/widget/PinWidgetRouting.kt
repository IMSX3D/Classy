package com.imsx3d.classy.widget

object PinWidgetRouting {

    private val typeKeyToClass: Map<String, Class<out android.appwidget.AppWidgetProvider>> =
        buildMap {
            ALL_WIDGET_VARIANTS.forEach { variant ->
                put(variant.receiverClass.simpleName.lowercase(), variant.receiverClass)
                put(
                    variant.receiverClass.simpleName
                        .removeSuffix("Receiver")
                        .removeSuffix("Provider")
                        .removeSuffix("Small")
                        .replace("Widget", "")
                        .lowercase(),
                    variant.receiverClass
                )
            }
        }

    @JvmStatic
    fun resolveClass(type: String?): Class<out android.appwidget.AppWidgetProvider> =
        typeKeyToClass[type?.trim()?.lowercase()] ?: TodayWidgetReceiver::class.java

    internal fun routableTypes(): Set<String> = typeKeyToClass.keys
}
