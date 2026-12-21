package com.imsx3d.classy.widget

internal object WidgetManagementCore {

    fun buildPlacedItems(
        variants: List<WidgetVariantInfo>,
        idsFor: (WidgetVariantInfo) -> IntArray,
        bindingFor: (Int) -> Long?,
        tableNameFor: (Long) -> String?
    ): List<PlacedWidgetItem> = buildList {
        for (variant in variants) {
            for (id in idsFor(variant)) {
                val tableName = bindingFor(id)?.let(tableNameFor)
                add(PlacedWidgetItem(id, variant, tableName))
            }
        }
    }
}
