package com.imsx3d.classy.ui.classy

import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.imsx3d.classy.ui.classy.background.BackgroundContrast
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.hct.Hct
import kotlin.math.abs

enum class SceneAccentStyle(val key: String) {
    Theme("theme"), Ink("ink"), Mixed("mixed");
    companion object {
        fun fromKey(key: String?): SceneAccentStyle? = entries.firstOrNull { it.key == key }
    }
}

internal enum class AccentRole { Time, Selection }
internal data class AccentReading(val color: Color, val minimum: Float, val fallback: Boolean) {
    fun passes(required: Float) = minimum >= required
}

internal class SceneAccent(val style: SceneAccentStyle, val theme: Color, val dark: Boolean) {
    private val seed = Hct.fromInt(theme.toArgb())
    private val ink = if (dark) Color.White else Color.Black
    private val tones = (0..100).sortedBy { abs(it - seed.tone) }.mapNotNull { tone ->
        val argb = Hct.from(seed.hue, seed.chroma, tone.toDouble()).toInt()
        val actual = Hct.fromInt(argb)
        val delta = abs(actual.hue - seed.hue).let { minOf(it, 360.0 - it) }
        argb.takeIf { actual.chroma >= 2.0 && delta <= 2.5 }
    }
    private data class Request(val role: AccentRole, val surfaces: List<Int>, val required: Float)
    private val cache = mutableMapOf<Request, AccentReading>()

    fun color(role: AccentRole, surfaces: List<Color>, required: Float = 4.5f, name: String = ""): AccentReading {
        val backgrounds = surfaces.map { it.toArgb() }.ifEmpty { listOf(if (dark) 0xFF121212.toInt() else -1) }
        val result = cache.getOrPut(Request(role, backgrounds, required)) {
            fun ratio(argb: Int) = backgrounds.minOf { BackgroundContrast.ratio(argb, it) }
            val useTheme = style == SceneAccentStyle.Theme ||
                (style == SceneAccentStyle.Mixed && role == AccentRole.Time)
            if (!useTheme) AccentReading(ink, ratio(ink.toArgb()), false)
            else {
                val themed = (listOf(theme.toArgb()) + tones).firstOrNull { ratio(it) >= required }
                if (themed != null) AccentReading(Color(themed), ratio(themed), false)
                else {
                    val fallback = listOf(ink, if (dark) Color.Black else Color.White).maxBy { ratio(it.toArgb()) }
                    AccentReading(fallback, ratio(fallback.toArgb()), true)
                }
            }
        }
        if (com.imsx3d.classy.BuildConfig.DEBUG && name.isNotEmpty()) {
            com.imsx3d.classy.diagnostics.SceneAccentDiagnostics.paints[name] = mapOf(
                "role" to role.name, "color" to result.color.toArgb(), "minimum" to result.minimum,
                "required" to required, "fallback" to result.fallback, "surfaces" to backgrounds,
                "hue" to Hct.fromInt(result.color.toArgb()).hue, "chroma" to Hct.fromInt(result.color.toArgb()).chroma, "seedHue" to seed.hue)
        }
        return result
    }
}

internal val LocalSceneAccent = staticCompositionLocalOf<SceneAccent?> { null }
internal val LocalSceneAccentReview = staticCompositionLocalOf<SceneAccentStyle?> { null }

@Composable
internal fun rememberSceneAccent(): SceneAccent {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("sleepy_prefs", 0) }
    var stored by remember(prefs) { mutableStateOf(AppPrefs.getSceneAccentStyle(context)) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == AppPrefs.KEY_SCENE_ACCENT) stored = AppPrefs.getSceneAccentStyle(context)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val choice = LocalSceneAccentReview.current ?: stored
    val primary = ClassyTheme.colors.accent
    val dark = com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val scene = remember(choice, primary, dark) { SceneAccent(choice, primary, dark) }
    SideEffect { if(com.imsx3d.classy.BuildConfig.DEBUG)
        com.imsx3d.classy.diagnostics.SceneAccentDiagnostics.style = choice.key }
    return scene
}

@Composable
internal fun SceneAccentProvider(content: @Composable () -> Unit) {
    val scene = rememberSceneAccent()
    CompositionLocalProvider(LocalSceneAccent provides scene, content = content)
}

@Composable
internal fun sceneSelectionOverlay(glass: com.imsx3d.classy.ui.classy.glass.ClassyGlassState?): Color? {
    if (LocalSceneAccent.current == null) return null
    val dark = glass?.dark ?: com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val alpha = if (glass?.material?.samples == true) glass.motion.dropletRestTint
        else if (dark) .20f else .14f
    if (glass?.material == com.imsx3d.classy.ui.classy.glass.ClassyMaterial.Liquid)
        return (if(dark) Color.White else Color.Black).copy(alpha=alpha)
    return com.imsx3d.classy.ui.theme.lightMarkerOverlay(alpha)
}
