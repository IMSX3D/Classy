package com.imsx3d.classy.ui.classy.glass

enum class ClassyMaterial(val key: String) {
    Solid("solid"),
    Frosted("frosted"),
    Liquid("liquid");

    val samples: Boolean get() = this != Solid

    val refracts: Boolean get() = this == Liquid

    companion object {
        fun fromKey(key: String?): ClassyMaterial? = entries.firstOrNull { it.key == key }
    }
}

enum class GlassThickness { Small, Medium, Large }

object ClassyMaterialPolicy {
    const val SDK_BLUR = 31
    const val SDK_REFRACTION = 33

    @Suppress("UNUSED_PARAMETER")
    fun defaultFor(sdk: Int): ClassyMaterial = ClassyMaterial.Solid

    fun resolve(
        requested: ClassyMaterial,
        sdk: Int,
        hardwareAccelerated: Boolean,
        powerSave: Boolean,
        reduceTransparency: Boolean = false
    ): ClassyMaterial {
        if (requested == ClassyMaterial.Solid || !hardwareAccelerated || powerSave || reduceTransparency) return ClassyMaterial.Solid
        return when {
            requested.refracts && sdk >= SDK_REFRACTION -> requested
            sdk >= SDK_BLUR -> ClassyMaterial.Frosted
            else -> ClassyMaterial.Solid
        }
    }

    data class Migration(val key: String?, val clarityOverride: Float? = null)
    fun migrate(storedKey: String?, legacyLiquid: Boolean?): Migration = when {
        storedKey == "auto" -> Migration("auto")
        storedKey == "clear" -> Migration(ClassyMaterial.Liquid.key, 1f)
        storedKey == "tinted" -> Migration(ClassyMaterial.Frosted.key)
        ClassyMaterial.fromKey(storedKey) != null -> Migration(storedKey)
        legacyLiquid == true -> Migration(ClassyMaterial.Liquid.key)
        legacyLiquid == false -> Migration(ClassyMaterial.Solid.key)
        else -> Migration(null)
    }
}
