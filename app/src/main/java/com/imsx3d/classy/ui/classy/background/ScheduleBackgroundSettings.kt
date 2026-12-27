package com.imsx3d.classy.ui.classy.background

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.imsx3d.classy.data.ScheduleBackgroundStore
import com.imsx3d.classy.ui.classy.mesh.MeshSpec
import com.imsx3d.classy.ui.classy.mesh.MeshPresets

internal enum class BackgroundMode(val key: String) { None("none"), Mesh("mesh"), Image("image"), Style("style") }

internal data class ScheduleBackgroundSettings(
    val mode: BackgroundMode = BackgroundMode.None,
    val meshKey: String = "theme",
    val style: StyleLook = StyleLook(),
    val customMesh: MeshSpec? = null,
) {
    fun bounded() = copy(meshKey = meshKey.takeIf { it in MeshKeys } ?: MeshKeys.first(), style = style.bounded(), customMesh=customMesh?.sanitized())
    fun mesh() = customMesh ?: MeshPresets.all[MeshKeys.indexOf(meshKey).coerceAtLeast(0)]
    companion object {
        val MeshKeys = listOf("theme", "sea_salt", "sunset", "lavender", "aurora", "cream", "mist", "nocturne", "dune")
    }
}

internal object ScheduleBackgroundPreferences {
    const val FILE = "schedule_background_mode"
    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    fun read(context: Context) = com.imsx3d.classy.ui.screen.studio.StudioPreferences.readBackground(context)
        ?.let { com.imsx3d.classy.ui.screen.studio.StudioPreferences.backgroundDraft(it).settings }
        ?: read(prefs(context), ScheduleBackgroundStore.file(context).exists())
    internal fun read(prefs: SharedPreferences, hasImage: Boolean): ScheduleBackgroundSettings {
        val values = prefs.all
        val fallback = if (hasImage) BackgroundMode.Image else BackgroundMode.None
        val storedMode = BackgroundMode.entries.firstOrNull { it.key == values["mode"] }
        val mode = when (storedMode) {
            BackgroundMode.None -> BackgroundMode.None
            BackgroundMode.Image -> BackgroundMode.Image
            BackgroundMode.Mesh, BackgroundMode.Style -> BackgroundMode.None
            null -> fallback
        }
        return ScheduleBackgroundSettings(
            mode,
            values["mesh"] as? String ?: "theme",
            StyleLook(BackgroundStyle.entries.firstOrNull { it.key == values["style"] } ?: BackgroundStyle.Memphis,
                values["vivid"] as? Float ?: .6f, values["composition"] as? Int ?: 1),
            MeshSpec.fromJson(values["custom_mesh"] as? String)).bounded()
    }
    fun save(context: Context, value: ScheduleBackgroundSettings) = synchronized(ScheduleBackgroundStore.updateLock) {
        ScheduleBackgroundStore.recover(context)
        if (com.imsx3d.classy.ui.screen.studio.StudioPreferences.readBackground(context) != null)
            com.imsx3d.classy.ui.screen.studio.StudioPreferences.saveBackground(context,
                BackgroundDraft(value, ImageBackgroundPreferences.read(context)))
        else write(prefs(context), value)
        ScheduleBackgroundStore.revision.value++
        Unit
    }
    internal fun write(prefs: SharedPreferences, value: ScheduleBackgroundSettings) {
        val v = value.bounded()
        prefs.edit {
            putString("mode", v.mode.key); putString("mesh", v.meshKey)
            putString("style", v.style.style.key); putFloat("vivid", v.style.vivid); putInt("composition", v.style.seed)
            if(v.customMesh==null) remove("custom_mesh") else putString("custom_mesh",v.customMesh.toJson())
        }
    }
}
