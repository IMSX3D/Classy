package com.imsx3d.classy.ui.classy.background

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.imsx3d.classy.data.BackgroundAdjustments
import com.imsx3d.classy.data.BackgroundImportPlan
import com.imsx3d.classy.data.BackgroundImportPreferences
import com.imsx3d.classy.data.ScheduleBackgroundStore
import com.imsx3d.classy.ui.screen.studio.StudioJson
import com.imsx3d.classy.ui.screen.studio.StudioPreferences
import kotlinx.serialization.encodeToString

internal enum class ImageBlurModel(val key: String) {
    LegacyBlend("legacy_blend"), Radius("radius")
}

internal data class ImageBackgroundSettings(
    val look: BackgroundLook = BackgroundLook(),
    val blurModel: ImageBlurModel = ImageBlurModel.Radius,
) {
    fun withBlur(value: Float) = copy(look = look.copy(blur = value).bounded(), blurModel = ImageBlurModel.Radius)
    fun forNewImage() = copy(blurModel = ImageBlurModel.Radius)
}

internal object ImageBackgroundPreferences {
    const val FILE = "schedule_image_look"
    private const val MODEL = "blur_model"
    private const val VERSION = "version"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun read(context: Context): ImageBackgroundSettings =
        com.imsx3d.classy.ui.screen.studio.StudioPreferences.readBackground(context)
            ?.let { com.imsx3d.classy.ui.screen.studio.StudioPreferences.backgroundDraft(it).image }
            ?: read(prefs(context), BackgroundAdjustments.read(context), ScheduleBackgroundStore.file(context).exists())

    internal fun read(prefs: SharedPreferences, old: BackgroundAdjustments, hasImage: Boolean): ImageBackgroundSettings {
        if (!prefs.contains(VERSION)) return ImageBackgroundSettings(BackgroundLook.from(old),
            if (hasImage) ImageBlurModel.LegacyBlend else ImageBlurModel.Radius)
        val values = prefs.all
        fun number(key: String, fallback: Float) = (values[key] as? Float) ?: fallback
        val defaults = BackgroundLook.from(old)
        val look = BackgroundLook(
            number("visibility", defaults.visibility), number("blur", defaults.blur), number("saturation", defaults.saturation),
            number("horizontal", defaults.horizontal), number("vertical", defaults.vertical),
            number("zoom", 1f), number("brightness", 0f), number("contrast", 1f), number("vignette", 0f),
            number("tint_hue", 30f), number("tint", 0f), number("veil", 0f)).bounded()
        val model = ImageBlurModel.entries.firstOrNull { it.key == values[MODEL] }
            ?: if (hasImage) ImageBlurModel.LegacyBlend else ImageBlurModel.Radius
        return ImageBackgroundSettings(look, model)
    }

    fun save(context: Context, value: ImageBackgroundSettings) = synchronized(ScheduleBackgroundStore.updateLock) {
        ScheduleBackgroundStore.recover(context)
        if (StudioPreferences.readBackground(context) != null)
            StudioPreferences.saveBackground(context, BackgroundDraft(ScheduleBackgroundPreferences.read(context), value))
        else write(prefs(context), value)
        ScheduleBackgroundStore.revision.value++
        Unit
    }

    fun prepareImport(context: Context, localRef: String): BackgroundImportPlan {
        val active = StudioPreferences.readBackground(context)
        if (active != null) {
            require(ImageBlurModel.entries.any { it.key == active.params.blurModel }) { "Unknown active blur model" }
            val imported = active.copy(params = active.params.copy(localRef = localRef, blurModel = ImageBlurModel.Radius.key))
            return BackgroundImportPlan(BackgroundImportPreferences.Active,
                mapOf(StudioPreferences.BACKGROUND to StudioJson.format.encodeToString(imported)))
        }
        val prefs = prefs(context)
        val existing = prefs.all
        require(!existing.containsKey(VERSION) || existing[VERSION] == 1) { "Unknown image settings version" }
        require(!existing.containsKey(MODEL) || ImageBlurModel.entries.any { it.key == existing[MODEL] }) { "Unknown image blur model" }
        val current = read(prefs, BackgroundAdjustments.read(context), ScheduleBackgroundStore.file(context).isFile)
        return BackgroundImportPlan(BackgroundImportPreferences.Legacy, values(current.forNewImage()))
    }

    internal val importKeys get() = values(ImageBackgroundSettings()).keys

    internal fun write(prefs: SharedPreferences, value: ImageBackgroundSettings) {
        prefs.edit {
            for ((key, setting) in values(value)) when (setting) {
                is Int -> putInt(key, setting)
                is String -> putString(key, setting)
                is Float -> putFloat(key, setting)
            }
        }
    }

    private fun values(value: ImageBackgroundSettings): Map<String, Any> = with(value.look.bounded()) {
        mapOf(VERSION to 1, MODEL to value.blurModel.key, "visibility" to visibility, "blur" to blur,
            "saturation" to saturation, "horizontal" to horizontal, "vertical" to vertical, "zoom" to zoom,
            "brightness" to brightness, "contrast" to contrast, "vignette" to vignette, "tint_hue" to tintHue,
            "tint" to tint, "veil" to veil)
    }
}
