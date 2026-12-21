package com.imsx3d.classy.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class CustomTheme(
    val id: String,
    val name: String,
    val primary: String,
    val secondary: String,
    val tertiary: String,
    val surfaceHue: Double,
    val surfaceChroma: Double,
    val createdAt: Long
)

object CustomThemeCore {

    const val KEY_THEMES = "custom_themes"

    const val PREFS_NAME = "custom_themes"

    const val DEFAULT_SURFACE_HUE = 265.0

    const val DEFAULT_SURFACE_CHROMA = 8.0

    fun newId(): String = UUID.randomUUID().toString()

    fun toJson(themes: List<CustomTheme>): String {
        val arr = JSONArray()
        themes.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("name", t.name)
                    .put("primary", t.primary)
                    .put("secondary", t.secondary)
                    .put("tertiary", t.tertiary)
                    .put("surfaceHue", t.surfaceHue)
                    .put("surfaceChroma", t.surfaceChroma)
                    .put("createdAt", t.createdAt)
            )
        }
        return arr.toString()
    }

    fun parse(json: String): List<CustomTheme> {
        return try {
            val arr = JSONArray(json)
            val out = mutableListOf<CustomTheme>()
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val id = row.optString("id", "")
                if (id.isBlank()) continue
                out.add(
                    CustomTheme(
                        id = id,
                        name = row.optString("name", ""),
                        primary = row.optString("primary", "#6750A4"),
                        secondary = row.optString("secondary", "#625B71"),
                        tertiary = row.optString("tertiary", "#7D5260"),
                        surfaceHue = row.optDouble("surfaceHue", DEFAULT_SURFACE_HUE),
                        surfaceChroma = row.optDouble("surfaceChroma", DEFAULT_SURFACE_CHROMA),
                        createdAt = row.optLong("createdAt", 0L)
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun upsert(list: MutableList<CustomTheme>, theme: CustomTheme) {
        val idx = list.indexOfFirst { it.id == theme.id }
        if (idx >= 0) list[idx] = theme else list.add(theme)
    }

    fun delete(list: MutableList<CustomTheme>, id: String): Boolean =
        list.removeAll { it.id == id }

    fun getById(list: List<CustomTheme>, id: String): CustomTheme? =
        list.firstOrNull { it.id == id }
}

object CustomThemeStore {

    private fun loadAll(ctx: Context): MutableList<CustomTheme> {
        val json = ctx.getSharedPreferences(CustomThemeCore.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(CustomThemeCore.KEY_THEMES, null) ?: return mutableListOf()
        return CustomThemeCore.parse(json).toMutableList()
    }

    private fun saveAll(ctx: Context, themes: List<CustomTheme>) {
        ctx.getSharedPreferences(CustomThemeCore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putString(CustomThemeCore.KEY_THEMES, CustomThemeCore.toJson(themes)) }
    }

    fun changes(ctx: Context): Flow<String> = callbackFlow {
        val prefs = ctx.getSharedPreferences(CustomThemeCore.PREFS_NAME, Context.MODE_PRIVATE)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == CustomThemeCore.KEY_THEMES) {
                trySend(sp.getString(CustomThemeCore.KEY_THEMES, null).orEmpty())
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(prefs.getString(CustomThemeCore.KEY_THEMES, null).orEmpty())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    fun getAll(ctx: Context): List<CustomTheme> = loadAll(ctx)

    fun getById(ctx: Context, id: String): CustomTheme? =
        CustomThemeCore.getById(loadAll(ctx), id)

    fun save(ctx: Context, theme: CustomTheme) {
        val list = loadAll(ctx)
        CustomThemeCore.upsert(list, theme)
        saveAll(ctx, list)
    }

    fun delete(ctx: Context, id: String): Boolean {
        val list = loadAll(ctx)
        val removed = CustomThemeCore.delete(list, id)
        if (removed) saveAll(ctx, list)
        return removed
    }
}
