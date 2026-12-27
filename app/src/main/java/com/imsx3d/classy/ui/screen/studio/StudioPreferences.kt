package com.imsx3d.classy.ui.screen.studio

import android.content.Context
import android.content.SharedPreferences
import com.imsx3d.classy.data.CustomTheme
import com.imsx3d.classy.data.CustomThemeStore
import com.imsx3d.classy.data.ScheduleBackgroundStore
import com.imsx3d.classy.ui.classy.background.*
import com.imsx3d.classy.ui.classy.glass.*
import com.imsx3d.classy.ui.theme.ThemePresets
import com.imsx3d.classy.util.*
import kotlinx.serialization.encodeToString
import java.util.UUID

internal object StudioPreferences {
    const val BACKGROUND = "studio_background_v1"
    const val CUSTOM_THEME = "studio_custom_theme_v1"
    const val SESSION = "studio_completed_session"
    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences("sleepy_prefs", Context.MODE_PRIVATE)

    fun capture(context: Context): StudioScheme {
        val p = prefs(context)
        val key = AppPrefs.getThemeKey(context)
        val custom = inlineTheme(context, key.removePrefix(ThemePresets.CUSTOM_KEY_PREFIX))
            ?: key.takeIf { it.startsWith(ThemePresets.CUSTOM_KEY_PREFIX) }?.let {
                CustomThemeStore.getById(context, it.removePrefix(ThemePresets.CUSTOM_KEY_PREFIX)) }
        val theme = when {
            !p.contains(AppPrefs.KEY_THEME) -> StudioTheme.implicit()
            key == ThemePresets.KEY_SYSTEM -> StudioTheme("system", null)
            custom != null -> StudioTheme("custom", null, StudioCustomTheme(custom.primary, custom.secondary,
                custom.tertiary, custom.surfaceHue, custom.surfaceChroma))
            else -> StudioTheme(presetKey = key)
        }
        val bg = BackgroundDraft(ScheduleBackgroundPreferences.read(context), ImageBackgroundPreferences.read(context))
        val params = AppPrefs.getCourseColorParams(context)
        val migrated = ClassyMaterialPolicy.migrate(p.getString(AppPrefs.KEY_DOCK_MATERIAL, null),
            p.all[AppPrefs.KEY_LIQUID_GLASS] as? Boolean)
        val choice = ClassyMaterialChoice.fromKey(migrated.key)
        val clarity = migrated.clarityOverride ?: (p.all[AppPrefs.KEY_DOCK_CLARITY] as? Number)?.toFloat()
            ?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
        val finish = AppPrefs.getFrostedFinish(context)
        return StudioScheme(id = "current", name = "当前配置", origin = "current", background = readBackground(context)
            ?: background(bg, activeImage(context)?.name), theme = theme,
            accent = StudioAccent(AppPrefs.getSceneAccentStyle(context).key),
            courseColors = StudioCourseColors(params.preset.name.lowercase(), params.depth, params.richness, params.uniform),
            material = StudioMaterial(when(choice) {
                ClassyMaterialChoice.Auto -> "auto"
                ClassyMaterialChoice.Solid -> "solid"
                else -> "liquid"
            },
                when(choice) { ClassyMaterialChoice.Liquid -> 0f; else -> if(finish == FrostedFinish.Enhanced) 1f else .5f },
                AppPrefs.isReduceTransparency(context), choice.key, clarity, finish.key, AppPrefs.isDockThemeTint(context)))
    }

    fun background(draft: BackgroundDraft, localRef: String?): StudioBackground {
        val s = draft.settings; val l = draft.image.look
        return StudioBackground(if (s.mode == BackgroundMode.Image) s.mode.key else BackgroundMode.None.key, StudioBackgroundParams(s.meshKey, s.style.style.key, s.style.vivid,
            s.style.seed, s.customMesh?.toJson(), localRef,
            listOf(l.visibility,l.blur,l.saturation,l.horizontal,l.vertical,l.zoom,l.brightness,l.contrast,l.vignette,l.tintHue,l.tint,l.veil),
            draft.image.blurModel.key))
    }
    fun backgroundDraft(value: StudioBackground): BackgroundDraft {
        val p = value.params; val l = p.imageLook
        return BackgroundDraft(ScheduleBackgroundSettings(if (value.mode == BackgroundMode.Image.key) BackgroundMode.Image else BackgroundMode.None, p.mesh,
            StyleLook(BackgroundStyle.entries.firstOrNull { it.key == p.style } ?: BackgroundStyle.Memphis, p.vivid, p.composition),
            com.imsx3d.classy.ui.classy.mesh.MeshSpec.fromJson(p.customMesh)),
            ImageBackgroundSettings(BackgroundLook(l[0],l[1],l[2],l[3],l[4],l[5],l[6],l[7],l[8],l[9],l[10],l[11]),
                ImageBlurModel.entries.firstOrNull { it.key == p.blurModel } ?: ImageBlurModel.Radius), DraftImageSource(p.localRef))
    }
    fun readBackground(context: Context): StudioBackground? = prefs(context).getString(BACKGROUND, null)?.let {
        StudioJson.format.decodeFromString<StudioBackground>(it).withoutDecorativeMode()
    }
    fun activeImage(context: Context): java.io.File? {
        val active = readBackground(context)
        return if (active == null) ScheduleBackgroundStore.resolveImage(context, ScheduleBackgroundStore.file(context).name)
            else ScheduleBackgroundStore.resolveImage(context, active.params.localRef)
    }
    fun saveBackground(context: Context, draft: BackgroundDraft) = synchronized(ScheduleBackgroundStore.updateLock) {
        ScheduleBackgroundStore.recover(context)
        val previous = readBackground(context) ?: return@synchronized
        prefs(context).edit().putString(BACKGROUND,
            StudioJson.format.encodeToString(background(draft, previous.params.localRef))).apply()
    }
    fun courseParams(value: StudioCourseColors): CourseColorParams {
        require(value.preset != "scene") { "Scene course colors are not available yet" }
        return CourseColorParams(CourseColorPreset.entries.first { it.name.equals(value.preset, true) }, value.depth, value.richness, value.uniform)
    }
    fun materialChoice(value: StudioMaterial): ClassyMaterialChoice = value.legacyChoice?.let(ClassyMaterialChoice::fromKey)
        ?: when (value.mode) {
            "auto" -> ClassyMaterialChoice.Auto
            "solid" -> ClassyMaterialChoice.Solid
            "liquid" -> ClassyMaterialChoice.Liquid
            else -> if (value.glass < .25f) ClassyMaterialChoice.Liquid else ClassyMaterialChoice.Frosted
        }
    fun materialFinish(value: StudioMaterial) = value.legacyFinish?.let(FrostedFinish::fromStored)
        ?: if(value.glass >= .75f) FrostedFinish.Enhanced else FrostedFinish.WhiteFog
    private fun storedClarity(value: StudioMaterial) = value.legacyClarity
        ?: (1f - value.glass).takeIf { value.legacyChoice == null && value.mode == "glass" }

    fun materialClarity(value: StudioMaterial) = storedClarity(value)
        ?: if (materialChoice(value) == ClassyMaterialChoice.Liquid) ClassyMaterialChoice.DEFAULT_LIQUID_CLARITY
        else ClassyGlassTokens.DEFAULT_CLARITY

    fun selectMaterialMode(value: StudioMaterial, mode: String): StudioMaterial {
        val choice = when (mode) {
            "auto" -> ClassyMaterialChoice.Auto
            "solid" -> ClassyMaterialChoice.Solid
            "liquid" -> ClassyMaterialChoice.Liquid
            else -> error("Unknown material mode")
        }
        return value.copy(mode = mode, legacyChoice = choice.key, legacyClarity = storedClarity(value))
    }

    fun selectClarity(value: StudioMaterial, clarity: Float): StudioMaterial = value.copy(
        mode = "liquid",
        legacyChoice = ClassyMaterialChoice.Liquid.key,
        legacyClarity = clarity.coerceIn(0f, 1f),
    )
    private fun customId(value: StudioCustomTheme) = "studio-" + UUID.nameUUIDFromBytes(
        StudioJson.format.encodeToString(value).toByteArray(Charsets.UTF_8))
    fun themeKey(value: StudioTheme): String = when(value.source) {
        "implicit" -> ThemePresets.DEFAULT_KEY
        "system" -> ThemePresets.KEY_SYSTEM
        "custom" -> ThemePresets.CUSTOM_KEY_PREFIX + customId(requireNotNull(value.custom))
        else -> requireNotNull(value.presetKey)
    }
    fun storedThemeKey(value: StudioTheme): String? = themeKey(value).takeUnless { value.source == "implicit" }
    fun inlineTheme(context: Context, id: String): CustomTheme? {
        if (!id.startsWith("studio-")) return null
        val v = prefs(context).getString(CUSTOM_THEME,null)?.let { StudioJson.format.decodeFromString<StudioCustomTheme>(it) } ?: return null
        return if (customId(v) == id) CustomTheme(id, "", v.primary,v.secondary,v.tertiary,v.surfaceHue,v.surfaceChroma,0) else null
    }
    fun write(context: Context, draft: StudioDraft, notify: Boolean = true) = synchronized(ScheduleBackgroundStore.updateLock) {
        ScheduleBackgroundStore.recover(context)
        val v = draft.value
        courseParams(v.courseColors)
        if (v.background.mode == "image") {
            require(ScheduleBackgroundStore.resolveImage(context, v.background.params.localRef) != null) { "Background image is missing" }
        }
        val before = activeValues(draft.baseline, draft.sessionId)
        val values = activeValues(v, draft.sessionId).filter { (key, value) -> key == SESSION || before[key] != value }
        commitStudioValues(prefs(context), values)
        if (notify) publish()
        Unit
    }
    fun activeValues(v: StudioScheme, sessionId: String): Map<String, Any?> {
        val course = courseParams(v.courseColors)
        return mapOf(
            AppPrefs.KEY_THEME to storedThemeKey(v.theme),
            CUSTOM_THEME to v.theme.custom?.let { StudioJson.format.encodeToString(it) },
            AppPrefs.KEY_SCENE_ACCENT to v.accent.style,
            AppPrefs.KEY_COURSE_COLOR_PRESET to course.preset.name,
            AppPrefs.KEY_COURSE_COLOR_DEPTH to course.depth,
            AppPrefs.KEY_COURSE_COLOR_RICHNESS to course.richness,
            AppPrefs.KEY_COURSE_COLOR_UNIFORM to course.uniform,
            AppPrefs.KEY_DOCK_MATERIAL to materialChoice(v.material).key,
            AppPrefs.KEY_LIQUID_GLASS to null,
            AppPrefs.KEY_DOCK_CLARITY to storedClarity(v.material),
            AppPrefs.KEY_FROSTED_FINISH to materialFinish(v.material).key,
            AppPrefs.KEY_DOCK_THEME_TINT to (v.material.legacyTint ?: false),
            AppPrefs.KEY_REDUCE_TRANSPARENCY to v.material.reduceTransparency,
            BACKGROUND to StudioJson.format.encodeToString(v.background),
            SESSION to sessionId,
        )
    }
    fun publish() {
        AppPrefs.appearanceCommitted()
        ScheduleBackgroundStore.revision.value++
        Unit
    }
}

internal fun commitStudioValues(prefs: SharedPreferences, values: Map<String, Any?>) {
    val before = prefs.all
    fun commit(entries: Map<String, Any?>): Boolean {
        val editor = prefs.edit()
        for ((key, value) in entries) when (value) {
            null -> editor.remove(key)
            is String -> editor.putString(key, value)
            is Float -> editor.putFloat(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
            else -> error("Unsupported studio preference type")
        }
        return editor.commit()
    }
    val rollback = {
        check(commit(values.mapValues { (key, _) -> before[key] })) { "Appearance rollback failed" }
    }
    try {
        check(commit(values)) { "Appearance commit failed" }
    } catch (failure: Exception) {
        runCatching(rollback).exceptionOrNull()?.let(failure::addSuppressed)
        throw failure
    }
}
