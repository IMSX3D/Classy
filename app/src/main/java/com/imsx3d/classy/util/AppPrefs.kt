package com.imsx3d.classy.util

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.core.content.edit
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

object AppPrefs {
    private const val FILE = "sleepy_prefs"

    private val _changeBus = MutableSharedFlow<String>(
        replay = 1,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val changeBus: Flow<String> = _changeBus.asSharedFlow()
    private val displayRevision = androidx.compose.runtime.mutableIntStateOf(0)

    fun prepareForUi() {
        displayRevision.intValue
    }

    @Synchronized
    private fun notifyChanged(key: String) {
        displayRevision.intValue++
        _changeBus.tryEmit(key)
    }
    private inline fun <T> displayValue(read: () -> T): T {
        displayRevision.intValue
        return read()
    }
    internal fun appearanceCommitted() = notifyChanged("__appearance__")

    const val KEY_DARK = "dark_mode"
    const val KEY_HAPTICS = "haptics_enabled"
    const val KEY_REMINDER = "reminder_master"
    const val KEY_DAILY_ENABLED = "daily_reminder"
    const val KEY_DAILY_TIME = "daily_reminder_time"
    const val KEY_TOMORROW_REMINDER_ENABLED = "tomorrow_reminder"
    const val KEY_TOMORROW_REMINDER_TIME = "tomorrow_reminder_time"
    const val KEY_TODAY_REMINDER_ENABLED = "today_reminder"
    const val DEFAULT_TODAY_REMINDER_ENABLED = true
    const val DEFAULT_TOMORROW_REMINDER_ENABLED = true
    const val DEFAULT_TOMORROW_REMINDER_TIME = "22:00"
    private const val DEFAULT_DAILY_REMINDER_TIME = "07:00"
    private const val DEFAULT_BEFORE_CLASS_MINUTES = 5
    private const val DEFAULT_BEFORE_CLASS_FLUID_PRIMARY = "room"
    private const val DEFAULT_BEFORE_CLASS_FLUID_FIELDS = "name,time,room,teacher"
    const val KEY_BEFORE_CLASS_ENABLED = "before_class_enabled"
    internal const val KEY_AFTER_START_MINUTES = "after_start_minutes"
    internal val afterStartOptions = listOf(0, 5, 10, 15, 30, 60)
    const val KEY_BEFORE_CLASS_MINUTES = "before_class_minutes"
    const val KEY_BEFORE_CLASS_BANNER = "before_class_banner"
    const val KEY_BEFORE_CLASS_FLUID = "before_class_fluid"
    const val KEY_BEFORE_CLASS_FLUID_FIELDS = "before_class_fluid_fields"
    const val KEY_BEFORE_CLASS_FLUID_PRIMARY = "before_class_fluid_primary"
    const val KEY_THEME = "theme_key"
    const val KEY_LANG = "language"
    const val KEY_DISPLAY_MODE = "display_mode"
    const val KEY_GRID_SUB_INFO = "grid_sub_info"
    const val KEY_CONFLICT_STYLE = "conflict_style"
    const val KEY_CONFLICT_TOP_INSET = "conflict_top_inset"
    val CONFLICT_TOP_INSET_RANGE = 4f..20f
    const val CONFLICT_TOP_INSET_DEFAULT = 7f
    const val KEY_CONFLICT_STACK_INSET = "conflict_stack_inset"
    const val KEY_CONFLICT_RAIL_INSET = "conflict_rail_inset"
    const val KEY_CONFLICT_FOLD_SIZE = "conflict_fold_size"
    val CONFLICT_FOLD_SIZE_RANGE = 8f..28f
    const val CONFLICT_FOLD_SIZE_DEFAULT = 16f
    const val KEY_START_VIEW = "start_view"
    const val KEY_SHOW_DATE = "show_date"
    const val KEY_VISIBLE_DAYS = "visible_days"
    const val KEY_SATURDAY_VISIBILITY = "saturday_visibility"
    const val KEY_SUNDAY_VISIBILITY = "sunday_visibility"
    const val KEY_WEEKEND_MIGRATED = "weekend_visibility_migrated"
    const val KEY_VERT_PUNCT_REPLACE = "vert_punct_replace"
    const val KEY_WIDGET_COLORLESS = "widget_colorless"
    const val KEY_COURSE_COLORLESS = "course_colorless"
    const val KEY_COURSE_COLOR_STYLE = "course_color_style"
    const val COURSE_STYLE_BAR = "bar"
    const val COURSE_STYLE_FILL = "fill"
    const val KEY_WIDGET_SEPARATOR = "widget_separator"
    const val KEY_GRID_SCALE = "grid_scale"
    const val KEY_GRID_AUTO_HIDE_EMPTY_EVENING = "grid_auto_hide_empty_evening"
    const val KEY_GRID_ADAPTIVE_HEIGHT = "grid_adaptive_height"
    const val KEY_GRID_EVENING_START = "grid_evening_start"
    const val KEY_GRID_ROW_SCALE = "grid_row_scale"
    const val KEY_GRID_PINCH_ZOOM = "grid_pinch_zoom"
    const val KEY_GRID_ADAPTIVE_ROW_SCALE = "grid_adaptive_row_scale"
    const val KEY_NEAREST_BUSY_DAY = "nearest_busy_day"
    const val DEFAULT_NEAREST_BUSY_DAY = false
    const val KEY_WEEK_SCALE = "week_scale"
    const val KEY_GRID_CORNER_RATIO = "grid_corner_ratio"
    const val KEY_WEEK_TWO_COLUMN = "week_two_column"
    const val KEY_WEEK_TWO_COLUMN_MODE = "week_two_column_mode"
    const val KEY_WEEK_HIDE_EMPTY_DAYS = "week_hide_empty_days"
    const val KEY_WEEK_USE_ALIAS = "week_use_alias"
    const val KEY_GRID_USE_ALIAS = "grid_use_alias"
    const val KEY_WIDGET_USE_ALIAS = "widget_use_alias"
    const val KEY_UPDATE_CHANNEL = "update_channel"
    const val KEY_UPDATE_CHECK_ENABLED = "update_check_enabled"
    const val KEY_UPDATE_NOTICE_DISMISSED_VERSION = "update_notice_dismissed_version"
    const val KEY_HIGH_REFRESH = "high_refresh_rate"
    const val KEY_NAV_POSITION = "navigation_position"
    const val KEY_NAV_SHOW_ADD_BUTTON = "navigation_show_add_button"
    const val KEY_LIQUID_GLASS = "liquid_glass"
    const val KEY_DOCK_MATERIAL = "dock_material"
    const val KEY_REDUCE_TRANSPARENCY = "reduce_transparency"
    const val KEY_DOCK_THEME_TINT = "dock_theme_tint"
    const val KEY_DOCK_CLARITY = "dock_clarity"
    const val KEY_FROSTED_FINISH = "frosted_finish"
    const val KEY_THEME_MODE = "theme_mode"
    const val THEME_MODE_LIGHT = "light"
    const val THEME_MODE_DARK = "dark"
    const val THEME_MODE_SYSTEM = "system"

    fun isCourseTitleCentered(ctx: Context, widget: Boolean = false): Boolean =
        displayValue {
            sp(ctx).getBoolean(if (widget) "widget_title_centered" else "grid_title_centered", true)
        }

    fun setCourseTitleCentered(ctx: Context, centered: Boolean, widget: Boolean = false) {
        val key = if (widget) "widget_title_centered" else "grid_title_centered"
        sp(ctx).edit().putBoolean(key, centered).apply()
        notifyChanged(key)
    }

    const val KEY_HOLIDAY_GREY_HOLIDAY = "holiday_grey_holiday"
    const val KEY_HOLIDAY_GREY_WEEKEND = "holiday_grey_weekend"
    const val KEY_HOLIDAY_STYLE = "holiday_style"
    const val KEY_HOLIDAY_IGNORE_WORKDAY = "holiday_ignore_workday"
    const val KEY_HOLIDAY_OVERRIDES = "holiday_overrides"
    const val KEY_CONFLICT_DEFAULT_TOP = "conflict_default_top"

    private var diagnosticObserver: SharedPreferences.OnSharedPreferenceChangeListener? = null
    fun installDiagnosticObserver(context: Context) {
        if (diagnosticObserver != null) return
        val preferences = sp(context)
        diagnosticObserver = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key != null && key in com.imsx3d.classy.diagnostics.DiagnosticRegistry.settingKeys) {
                val value = prefs.all[key] ?: return@OnSharedPreferenceChangeListener
                com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.SETTING,
                    com.imsx3d.classy.diagnostics.DiagnosticField.SETTING to key,
                    com.imsx3d.classy.diagnostics.DiagnosticField.VALUE to value)
            }
        }
        preferences.registerOnSharedPreferenceChangeListener(diagnosticObserver)
    }

    private fun sp(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun resetSettings(ctx: Context) {
        ctx.getSharedPreferences("classy_haptics", 0).edit().remove("enabled").apply()
        val keepPrefixes = listOf("holiday_transfer_")
        val prefs = sp(ctx)
        val keep = prefs.all.filterKeys { key -> keepPrefixes.any { key.startsWith(it) } }
        val editor = prefs.edit().clear()
        keep.forEach { (k, v) ->
            when (v) {
                is String -> editor.putString(k, v)
                is Boolean -> editor.putBoolean(k, v)
                is Int -> editor.putInt(k, v)
                is Long -> editor.putLong(k, v)
                is Float -> editor.putFloat(k, v)
                is Set<*> -> editor.putStringSet(k, v.filterIsInstance<String>().toSet())
            }
        }
        editor.apply()
        notifyChanged("__reset__")
    }

    private val groupedKeys by lazy { PreferenceGroup.entries.flatMap { it.keys }.toSet() }

    internal fun hasExtraResetValues(ctx: Context): Boolean =
        sp(ctx).all.keys.any { it !in groupedKeys && !it.startsWith("holiday_transfer_") }

    internal fun resetKeysCleared(ctx: Context, group: PreferenceGroup?): Boolean {
        val prefs = sp(ctx)
        val cleared = if (group == null) prefs.all.keys.all { it.startsWith("holiday_transfer_") }
            else group.keys.none { prefs.contains(it) }
        return cleared && ((group != null && group != PreferenceGroup.General) ||
            !ctx.getSharedPreferences("classy_haptics", 0).contains("enabled"))
    }

    fun resetGroup(ctx: Context, group: PreferenceGroup) {
        if (group == PreferenceGroup.General) {
            ctx.getSharedPreferences("classy_haptics", 0).edit().remove("enabled").apply()
        }
        sp(ctx).edit { group.keys.forEach { remove(it) } }
        notifyChanged("__reset_group__")
    }

    fun isHapticsEnabled(ctx: Context): Boolean = readHapticsPreference(
        sp(ctx), ctx.getSharedPreferences("classy_haptics", 0))

    fun setHapticsEnabled(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean(KEY_HAPTICS, enabled).apply()
        ctx.getSharedPreferences("classy_haptics", 0).edit().remove("enabled").apply()
        notifyChanged(KEY_HAPTICS)
    }

    fun isDarkMode(ctx: Context, isSystemDark: Boolean = false): Boolean {
        if (!sp(ctx).contains(KEY_THEME_MODE)) {
            val legacy = sp(ctx).all[KEY_DARK] as? Boolean
            if (legacy != null) return legacy
        }
        return when (getThemeMode(ctx)) {
            THEME_MODE_DARK -> true
            THEME_MODE_LIGHT -> false
            else -> isSystemDark
        }
    }



    fun getThemeMode(ctx: Context): String =
        sp(ctx).getString(KEY_THEME_MODE, THEME_MODE_LIGHT) ?: THEME_MODE_LIGHT

    fun setThemeMode(ctx: Context, mode: String) {
        require(mode == THEME_MODE_LIGHT || mode == THEME_MODE_DARK || mode == THEME_MODE_SYSTEM)
        sp(ctx).edit().putString(KEY_THEME_MODE, mode).apply()
    }



    internal fun readThemeKey(prefs: SharedPreferences): String {
        if (!prefs.contains(KEY_THEME)) return com.imsx3d.classy.ui.theme.ThemePresets.DEFAULT_KEY
        return prefs.all[KEY_THEME] as? String ?: com.imsx3d.classy.ui.theme.ThemePresets.DEFAULT_KEY
    }

    fun getThemeKey(ctx: Context): String = readThemeKey(sp(ctx))

    internal fun storedThemeKey(ctx: Context): String? = sp(ctx).all[KEY_THEME] as? String

    internal fun storedThemeKeyFlow(ctx: Context): Flow<String?> = callbackFlow {
        val prefs = sp(ctx)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == KEY_THEME) trySend(storedThemeKey(ctx))
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(storedThemeKey(ctx))
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    fun setThemeKey(ctx: Context, key: String) {
        sp(ctx).edit().putString(KEY_THEME, key).apply()
    }

    fun themeKeyFlow(ctx: Context): Flow<String> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sp, k ->
            if (k == KEY_THEME) {
                trySend(readThemeKey(sp))
            }
        }
        val sp = sp(ctx)
        sp.registerOnSharedPreferenceChangeListener(listener)
        trySend(getThemeKey(ctx))
        awaitClose { sp.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()


    fun isReminderEnabled(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_REMINDER, false)

    fun setReminderEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_REMINDER, v).apply()
    }

    fun isDailyReminderEnabled(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_DAILY_ENABLED, false)

    fun setDailyReminderEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_DAILY_ENABLED, v).apply()
    }

    fun getDailyReminderTime(ctx: Context): String =
        sp(ctx).getString(KEY_DAILY_TIME, DEFAULT_DAILY_REMINDER_TIME) ?: DEFAULT_DAILY_REMINDER_TIME

    fun setDailyReminderTime(ctx: Context, time: String) {
        sp(ctx).edit().putString(KEY_DAILY_TIME, time).apply()
    }

    fun isTodayReminderEnabled(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_TODAY_REMINDER_ENABLED, DEFAULT_TODAY_REMINDER_ENABLED)

    fun setTodayReminderEnabled(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean(KEY_TODAY_REMINDER_ENABLED, enabled).apply()
    }

    fun isTomorrowReminderEnabled(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_TOMORROW_REMINDER_ENABLED, DEFAULT_TOMORROW_REMINDER_ENABLED)

    fun setTomorrowReminderEnabled(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean(KEY_TOMORROW_REMINDER_ENABLED, enabled).apply()
    }

    fun getTomorrowReminderTime(ctx: Context): String =
        sp(ctx).getString(KEY_TOMORROW_REMINDER_TIME, DEFAULT_TOMORROW_REMINDER_TIME)
            ?: DEFAULT_TOMORROW_REMINDER_TIME

    fun setTomorrowReminderTime(ctx: Context, time: String) {
        sp(ctx).edit().putString(KEY_TOMORROW_REMINDER_TIME, time).apply()
    }

    @Synchronized
    internal fun beforeClassReminderPolicy(ctx: Context): BeforeClassReminderPolicy {
        val prefs = sp(ctx)
        val enabled = prefs.getBoolean(KEY_BEFORE_CLASS_ENABLED, true)
        val banner = prefs.getBoolean(KEY_BEFORE_CLASS_BANNER, true)
        val fluid = prefs.getBoolean(KEY_BEFORE_CLASS_FLUID, true)
        val policy = BeforeClassReminderPolicy.resolve(enabled, banner, fluid)
        if (!banner && !fluid) {
            prefs.edit().putBoolean(KEY_BEFORE_CLASS_ENABLED, false)
                .putBoolean(KEY_BEFORE_CLASS_BANNER, true).apply()
        }
        return policy
    }

    fun isBeforeClassEnabled(ctx: Context): Boolean = beforeClassReminderPolicy(ctx).enabled

    @Synchronized
    fun setBeforeClassEnabled(ctx: Context, v: Boolean) {
        beforeClassReminderPolicy(ctx)
        sp(ctx).edit().putBoolean(KEY_BEFORE_CLASS_ENABLED, v).apply()
    }

    internal fun getAfterStartMinutes(ctx: Context): Int =
        sp(ctx).getInt(KEY_AFTER_START_MINUTES, 0).takeIf { it in afterStartOptions } ?: 0

    internal fun setAfterStartMinutes(ctx: Context, minutes: Int) {
        require(minutes in afterStartOptions)
        sp(ctx).edit().putInt(KEY_AFTER_START_MINUTES, minutes).apply()
    }

    fun getBeforeClassMinutes(ctx: Context): Int =
        sp(ctx).getInt(KEY_BEFORE_CLASS_MINUTES, DEFAULT_BEFORE_CLASS_MINUTES)

    fun setBeforeClassMinutes(ctx: Context, minutes: Int) {
        sp(ctx).edit().putInt(KEY_BEFORE_CLASS_MINUTES, minutes).apply()
    }

    fun isBeforeClassBannerEnabled(ctx: Context): Boolean = beforeClassReminderPolicy(ctx).banner

    @Synchronized
    fun setBeforeClassBannerEnabled(ctx: Context, v: Boolean) {
        if (!beforeClassReminderPolicy(ctx).canSetBanner(v)) return
        sp(ctx).edit().putBoolean(KEY_BEFORE_CLASS_BANNER, v).apply()
    }

    fun isBeforeClassFluidEnabled(ctx: Context): Boolean = beforeClassReminderPolicy(ctx).fluid

    @Synchronized
    fun setBeforeClassFluidEnabled(ctx: Context, v: Boolean) {
        if (!beforeClassReminderPolicy(ctx).canSetFluid(v)) return
        sp(ctx).edit().putBoolean(KEY_BEFORE_CLASS_FLUID, v).apply()
    }

    fun getBeforeClassFluidFields(ctx: Context): Set<String> =
        (sp(ctx).getString(KEY_BEFORE_CLASS_FLUID_FIELDS, DEFAULT_BEFORE_CLASS_FLUID_FIELDS)
            ?: DEFAULT_BEFORE_CLASS_FLUID_FIELDS).split(",").filter { it.isNotBlank() }.toSet()


    fun getBeforeClassFluidPrimary(ctx: Context): String =
        sp(ctx).getString(KEY_BEFORE_CLASS_FLUID_PRIMARY, DEFAULT_BEFORE_CLASS_FLUID_PRIMARY)
            ?: DEFAULT_BEFORE_CLASS_FLUID_PRIMARY

    fun setBeforeClassFluidPrimary(ctx: Context, value: String) {
        require(value == "name" || value == "time" || value == "room")
        sp(ctx).edit().putString(KEY_BEFORE_CLASS_FLUID_PRIMARY, value).apply()
    }

    internal fun hasNonDefaultReminderSettings(ctx: Context): Boolean {
        val beforeClass = beforeClassReminderPolicy(ctx)
        return isReminderEnabled(ctx) || isDailyReminderEnabled(ctx) ||
            getDailyReminderTime(ctx) != DEFAULT_DAILY_REMINDER_TIME ||
            isTodayReminderEnabled(ctx) != DEFAULT_TODAY_REMINDER_ENABLED ||
            isTomorrowReminderEnabled(ctx) != DEFAULT_TOMORROW_REMINDER_ENABLED ||
            getTomorrowReminderTime(ctx) != DEFAULT_TOMORROW_REMINDER_TIME ||
            !beforeClass.enabled || !beforeClass.banner || !beforeClass.fluid ||
            getBeforeClassMinutes(ctx) != DEFAULT_BEFORE_CLASS_MINUTES || getAfterStartMinutes(ctx) != 0 ||
            getBeforeClassFluidPrimary(ctx) != DEFAULT_BEFORE_CLASS_FLUID_PRIMARY ||
            getBeforeClassFluidFields(ctx) != DEFAULT_BEFORE_CLASS_FLUID_FIELDS.split(",").toSet()
    }


    fun getLanguage(ctx: Context): String =
        SupportedLanguages.normalize(sp(ctx).getString(KEY_LANG, "zh-CN"))

    fun setLanguage(ctx: Context, lang: String) {
        sp(ctx).edit().putString(KEY_LANG, SupportedLanguages.normalize(lang)).apply()
    }


    fun getDisplayMode(ctx: Context): String =
        sp(ctx).getString(KEY_DISPLAY_MODE, "time") ?: "time"

    fun setDisplayMode(ctx: Context, mode: String) {
        sp(ctx).edit().putString(KEY_DISPLAY_MODE, mode).apply()
        notifyChanged(KEY_DISPLAY_MODE)
    }


    fun isHighRefresh(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_HIGH_REFRESH, true)

    fun setHighRefresh(ctx: Context, value: Boolean) {
        sp(ctx).edit().putBoolean(KEY_HIGH_REFRESH, value).apply()
    }

    fun getNavigationPosition(ctx: Context): NavigationPosition = displayValue {
        NavigationPosition.fromKey(sp(ctx).all[KEY_NAV_POSITION] as? String)
    }

    fun setNavigationPosition(ctx: Context, position: NavigationPosition) {
        sp(ctx).edit { putString(KEY_NAV_POSITION, position.key) }
        notifyChanged(KEY_NAV_POSITION)
    }

    fun isShowNavigationAddButton(ctx: Context): Boolean = displayValue {
        sp(ctx).all[KEY_NAV_SHOW_ADD_BUTTON] as? Boolean ?: false
    }

    fun setShowNavigationAddButton(ctx: Context, show: Boolean) {
        sp(ctx).edit { putBoolean(KEY_NAV_SHOW_ADD_BUTTON, show) }
        notifyChanged(KEY_NAV_SHOW_ADD_BUTTON)
    }

    fun getDockMaterial(ctx: Context): com.imsx3d.classy.ui.classy.glass.ClassyMaterial {
        val prefs = sp(ctx)
        val stored = prefs.getString(KEY_DOCK_MATERIAL, null)
        val legacy = if (prefs.contains(KEY_LIQUID_GLASS)) prefs.getBoolean(KEY_LIQUID_GLASS, false) else null
        val migrated = com.imsx3d.classy.ui.classy.glass.ClassyMaterialPolicy.migrate(stored, legacy)
        if (legacy != null || (migrated.key != null && migrated.key != stored)) {
            prefs.edit().remove(KEY_LIQUID_GLASS).apply {
                if (migrated.key != null) putString(KEY_DOCK_MATERIAL, migrated.key) else remove(KEY_DOCK_MATERIAL)
                migrated.clarityOverride?.let { putFloat(KEY_DOCK_CLARITY, it) }
            }.apply()
        }
        return com.imsx3d.classy.ui.classy.glass.ClassyMaterial.fromKey(migrated.key)
            ?: com.imsx3d.classy.ui.classy.glass.ClassyMaterialPolicy.defaultFor(android.os.Build.VERSION.SDK_INT)
    }

    fun setDockMaterial(ctx: Context, value: com.imsx3d.classy.ui.classy.glass.ClassyMaterial) {
        sp(ctx).edit().putString(KEY_DOCK_MATERIAL, value.key).remove(KEY_LIQUID_GLASS).apply()
    }

    const val KEY_SCENE_ACCENT = "scene_accent"

    fun getSceneAccentStyle(ctx: Context): com.imsx3d.classy.ui.classy.SceneAccentStyle =
        com.imsx3d.classy.ui.classy.SceneAccentStyle.fromKey(sp(ctx).all[KEY_SCENE_ACCENT] as? String)
            ?: com.imsx3d.classy.ui.classy.SceneAccentStyle.Mixed

    fun setSceneAccentStyle(ctx: Context, style: com.imsx3d.classy.ui.classy.SceneAccentStyle) {
        sp(ctx).edit { putString(KEY_SCENE_ACCENT, style.key) }
    }

    fun getDockMaterialChoice(ctx: Context): com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice {
        getDockMaterial(ctx)
        return com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice.fromKey(sp(ctx).getString(KEY_DOCK_MATERIAL, null))
    }

    fun setDockMaterialChoice(ctx: Context, choice: com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice) {
        sp(ctx).edit { putString(KEY_DOCK_MATERIAL, choice.key); remove(KEY_LIQUID_GLASS) }
    }

    fun isReduceTransparency(ctx: Context): Boolean = reduceTransparencyValue(sp(ctx).all[KEY_REDUCE_TRANSPARENCY])

    internal fun reduceTransparencyValue(stored: Any?): Boolean = stored as? Boolean ?: false

    fun setReduceTransparency(ctx: Context, enabled: Boolean) {
        sp(ctx).edit { putBoolean(KEY_REDUCE_TRANSPARENCY, enabled) }
        notifyChanged(KEY_REDUCE_TRANSPARENCY)
    }

    fun reduceTransparencyFlow(ctx: Context): Flow<Boolean> = callbackFlow {
        val prefs = sp(ctx)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == KEY_REDUCE_TRANSPARENCY) trySend(isReduceTransparency(ctx))
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(isReduceTransparency(ctx))
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    fun getFrostedFinish(ctx: Context): com.imsx3d.classy.ui.classy.glass.FrostedFinish =
        com.imsx3d.classy.ui.classy.glass.FrostedFinish.fromStored(sp(ctx).all[KEY_FROSTED_FINISH])

    fun setFrostedFinish(ctx: Context, value: com.imsx3d.classy.ui.classy.glass.FrostedFinish) {
        sp(ctx).edit { putString(KEY_FROSTED_FINISH, value.key) }
    }

    fun frostedFinishFlow(ctx: Context): Flow<com.imsx3d.classy.ui.classy.glass.FrostedFinish> = callbackFlow {
        val prefs = sp(ctx)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_FROSTED_FINISH) trySend(getFrostedFinish(ctx))
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(getFrostedFinish(ctx))
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    fun isDockThemeTint(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_DOCK_THEME_TINT, false)

    fun setDockThemeTint(ctx: Context, value: Boolean) {
        sp(ctx).edit().putBoolean(KEY_DOCK_THEME_TINT, value).apply()
    }

    fun getDockClarity(ctx: Context): Float {
        getDockMaterial(ctx)
        val choice = com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice.fromKey(
            sp(ctx).getString(KEY_DOCK_MATERIAL, null)
        )
        val fallback = if (choice == com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice.Liquid)
            com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice.DEFAULT_LIQUID_CLARITY
        else com.imsx3d.classy.ui.classy.glass.ClassyGlassTokens.DEFAULT_CLARITY
        val v = sp(ctx).getFloat(KEY_DOCK_CLARITY, fallback)
        return if (v.isFinite()) v.coerceIn(0f, 1f) else fallback
    }

    fun setDockClarity(ctx: Context, value: Float) {
        sp(ctx).edit().putFloat(KEY_DOCK_CLARITY, value.coerceIn(0f, 1f)).apply()
    }

    fun getUpdateNoticeDismissedVersion(ctx: Context): String =
        sp(ctx).getString(KEY_UPDATE_NOTICE_DISMISSED_VERSION, "").orEmpty()

    fun setUpdateNoticeDismissedVersion(ctx: Context, version: String) {
        sp(ctx).edit().putString(KEY_UPDATE_NOTICE_DISMISSED_VERSION, version).apply()
    }


    fun getGridSubInfo(ctx: Context): String =
        displayValue {
            sp(ctx).getString(KEY_GRID_SUB_INFO, "room") ?: "room"
        }

    fun setGridSubInfo(ctx: Context, value: String) {
        require(GridCourseInfo.entries.any { it.key == value })
        sp(ctx).edit().putString(KEY_GRID_SUB_INFO, value).apply()
        notifyChanged(KEY_GRID_SUB_INFO)
    }


    fun getConflictStyle(ctx: Context): String =
        "rail"

    fun setConflictStyle(ctx: Context, value: String) {
        require(value == "stack" || value == "fold" || value == "rail")
        sp(ctx).edit().putString(KEY_CONFLICT_STYLE, value).apply()
    }


    fun getConflictStackInset(ctx: Context): Float {
        val sp = sp(ctx)
        if (!sp.contains(KEY_CONFLICT_STACK_INSET)) {
            sp.edit()
                .putFloat(KEY_CONFLICT_STACK_INSET, sp.getFloat(KEY_CONFLICT_TOP_INSET, CONFLICT_TOP_INSET_DEFAULT))
                .apply()
        }
        return sp.getFloat(KEY_CONFLICT_STACK_INSET, CONFLICT_TOP_INSET_DEFAULT)
    }

    fun setConflictStackInset(ctx: Context, value: Float) {
        require(value in CONFLICT_TOP_INSET_RANGE)
        sp(ctx).edit().putFloat(KEY_CONFLICT_STACK_INSET, value).apply()
    }

    fun getConflictRailInset(ctx: Context): Float {
        val sp = sp(ctx)
        if (!sp.contains(KEY_CONFLICT_RAIL_INSET)) {
            sp.edit()
                .putFloat(KEY_CONFLICT_RAIL_INSET, sp.getFloat(KEY_CONFLICT_TOP_INSET, CONFLICT_TOP_INSET_DEFAULT))
                .apply()
        }
        return sp.getFloat(KEY_CONFLICT_RAIL_INSET, CONFLICT_TOP_INSET_DEFAULT)
    }

    fun setConflictRailInset(ctx: Context, value: Float) {
        require(value in CONFLICT_TOP_INSET_RANGE)
        sp(ctx).edit().putFloat(KEY_CONFLICT_RAIL_INSET, value).apply()
    }


    fun getConflictFoldSize(ctx: Context): Float =
        sp(ctx).getFloat(KEY_CONFLICT_FOLD_SIZE, CONFLICT_FOLD_SIZE_DEFAULT)

    fun setConflictFoldSize(ctx: Context, value: Float) {
        require(value in CONFLICT_FOLD_SIZE_RANGE)
        sp(ctx).edit().putFloat(KEY_CONFLICT_FOLD_SIZE, value).apply()
    }


    fun getConflictDefaultTop(ctx: Context): Map<String, Long> {
        _conflictDefaultTopState.value.let { return it }
    }

    fun setConflictDefaultTop(ctx: Context, map: Map<String, Long>) {
        _conflictDefaultTopState.value = map.toMap()
        sp(ctx).edit().putString(KEY_CONFLICT_DEFAULT_TOP, encodeDefaultTopMap(map)).apply()
        notifyChanged(KEY_CONFLICT_DEFAULT_TOP)
    }

    fun putConflictDefaultTop(ctx: Context, clusterKey: String, layerRepId: Long?) {
        val current = getConflictDefaultTop(ctx).toMutableMap()
        if (layerRepId == null) current.remove(clusterKey) else current[clusterKey] = layerRepId
        setConflictDefaultTop(ctx, current)
    }

    fun primeConflictDefaultTop(ctx: Context) {
        val disk = decodeDefaultTopMap(sp(ctx).getString(KEY_CONFLICT_DEFAULT_TOP, "{}") ?: "{}")
        if (_conflictDefaultTopState.value != disk) _conflictDefaultTopState.value = disk
    }

    private val _conflictDefaultTopState = MutableStateFlow<Map<String, Long>>(emptyMap())
    val conflictDefaultTopState: StateFlow<Map<String, Long>> = _conflictDefaultTopState.asStateFlow()

    fun conflictDefaultTopFlow(ctx: Context): Flow<Map<String, Long>> {
        primeConflictDefaultTop(ctx)
        return conflictDefaultTopState
    }

    private fun encodeDefaultTopMap(map: Map<String, Long>): String {
        val obj = org.json.JSONObject()
        for ((k, v) in map) obj.put(k, v)
        return obj.toString()
    }

    private fun decodeDefaultTopMap(json: String): Map<String, Long> {
        if (json.isBlank()) return emptyMap()
        return try {
            val obj = org.json.JSONObject(json)
            val out = mutableMapOf<String, Long>()
            val it = obj.keys()
            while (it.hasNext()) {
                val k = it.next()
                out[k] = obj.optLong(k, Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE } ?: continue
            }
            out
        } catch (_: Exception) { emptyMap() }
    }


    fun getStartView(ctx: Context): String =
        sp(ctx).getString(KEY_START_VIEW, "cards") ?: "cards"

    fun setStartView(ctx: Context, value: String) {
        require(value == "full" || value == "cards")
        sp(ctx).edit().putString(KEY_START_VIEW, value).apply()
    }


    fun isShowDate(ctx: Context): Boolean =
        displayValue { sp(ctx).getBoolean(KEY_SHOW_DATE, true) }

    fun setShowDate(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_SHOW_DATE, v).apply()
        notifyChanged(KEY_SHOW_DATE)
    }


    fun getVisibleDays(ctx: Context): Set<Int> {
        displayRevision.intValue
        return getVisibleDays(ctx, setOf(6, 7))
    }

    fun getVisibleDays(ctx: Context, scheduledDays: Set<Int>): Set<Int> {
        val modes = getWeekendVisibility(ctx)
        val raw = sp(ctx).getString(KEY_VISIBLE_DAYS, "1,2,3,4,5") ?: "1,2,3,4,5"
        return WeekendDisplayPolicy.resolve(raw.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet(), modes, scheduledDays)
    }

    fun getWeekendVisibility(ctx: Context): Map<Int, WeekendVisibility> = readWeekendVisibility(sp(ctx))

    fun setWeekendVisibility(ctx: Context, day: Int, mode: WeekendVisibility) {
        require(day in 6..7)
        getWeekendVisibility(ctx)
        val key = if (day == 6) KEY_SATURDAY_VISIBILITY else KEY_SUNDAY_VISIBILITY
        sp(ctx).edit { putString(key, mode.key) }
        notifyChanged(key)
    }

    fun setVisibleDays(ctx: Context, days: Set<Int>) {
        sp(ctx).edit {
            putString(KEY_VISIBLE_DAYS, days.sorted().joinToString(","))
            putString(KEY_SATURDAY_VISIBILITY, if (6 in days) "always" else "hidden")
            putString(KEY_SUNDAY_VISIBILITY, if (7 in days) "always" else "hidden")
            putBoolean(KEY_WEEKEND_MIGRATED, true)
        }
        notifyChanged(KEY_VISIBLE_DAYS)
    }

    fun setVisibleWeekdays(ctx: Context, days: Set<Int>) {
        getWeekendVisibility(ctx)
        sp(ctx).edit { putString(KEY_VISIBLE_DAYS, days.filter { it in 1..5 }.sorted().joinToString(",")) }
        notifyChanged(KEY_VISIBLE_DAYS)
    }


    fun isVertPunctReplace(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_VERT_PUNCT_REPLACE, false)

    fun setVertPunctReplace(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_VERT_PUNCT_REPLACE, v).apply()
    }

    fun isWidgetShowTableName(ctx: Context): Boolean =
        sp(ctx).getBoolean("widget_show_table_name", false)

    fun setWidgetShowTableName(ctx: Context, value: Boolean) {
        sp(ctx).edit().putBoolean("widget_show_table_name", value).apply()
    }


    fun isWidgetColorless(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_WIDGET_COLORLESS, false)

    fun setWidgetColorless(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_WIDGET_COLORLESS, v).apply()
    }


    fun isCourseColorless(ctx: Context): Boolean =
        displayValue {
            sp(ctx).getBoolean(KEY_COURSE_COLORLESS, false)
        }

    fun getCourseColorStyle(ctx: Context): String =
        displayValue {
            getCourseAppearance(ctx).style
        }

    fun getCourseAppearance(ctx: Context): CourseAppearance = displayValue { CourseAppearance.fromLegacy(
        sp(ctx).getString(KEY_COURSE_COLOR_STYLE, COURSE_STYLE_FILL),
        sp(ctx).getBoolean(KEY_COURSE_COLORLESS, false)
    ) }

    const val KEY_COURSE_CONTRAST = "course_contrast"

    private fun courseContrast(value: Float) = if (value.isFinite()) value.coerceIn(-1f, 1f) else 0f

    fun getCourseContrast(ctx: Context): Float = displayValue {
        courseContrast(try { sp(ctx).getFloat(KEY_COURSE_CONTRAST, 0f) } catch (_: ClassCastException) { 0f })
    }

    fun setCourseContrast(ctx: Context, value: Float) {
        val contrast = courseContrast(value)
        sp(ctx).edit {
            if (contrast == 0f) remove(KEY_COURSE_CONTRAST) else putFloat(KEY_COURSE_CONTRAST, contrast)
        }
        notifyChanged(KEY_COURSE_CONTRAST)
    }

    const val KEY_COURSE_COLOR_PRESET = "course_color_preset"
    const val KEY_COURSE_COLOR_DEPTH = "course_color_depth"
    const val KEY_COURSE_COLOR_RICHNESS = "course_color_richness"
    const val KEY_COURSE_COLOR_UNIFORM = "course_color_uniform"
    const val KEY_CUSTOM_FONT_SIZE = "custom_font_size"
    const val KEY_FONT_SIZE_SCALE = "font_size_scale"

    fun getAppFontSize(ctx: Context): AppFontSize = displayValue {
        val values = sp(ctx).all
        AppFontSize(values[KEY_CUSTOM_FONT_SIZE] as? Boolean ?: false,
            (values[KEY_FONT_SIZE_SCALE] as? Number)?.toFloat() ?: 1f).normalized()
    }

    fun setAppFontSize(ctx: Context, font: AppFontSize) {
        val normalized = font.normalized()
        sp(ctx).edit {
            putBoolean(KEY_CUSTOM_FONT_SIZE, normalized.custom)
            putFloat(KEY_FONT_SIZE_SCALE, normalized.scale)
        }
        notifyChanged(KEY_CUSTOM_FONT_SIZE)
    }

    fun getCourseColorParams(ctx: Context): CourseColorParams = displayValue {
        val values = sp(ctx).all
        CourseColorParams.fromStored(values[KEY_COURSE_COLOR_PRESET] as? String,
            (values[KEY_COURSE_COLOR_DEPTH] as? Number)?.toFloat(),
            (values[KEY_COURSE_COLOR_RICHNESS] as? Number)?.toFloat(),
            values[KEY_COURSE_COLOR_UNIFORM] as? Boolean).forStorage()
    }

    fun setCourseColorParams(ctx: Context, params: CourseColorParams) {
        val p = params.forStorage()
        sp(ctx).edit {
            putString(KEY_COURSE_COLOR_PRESET, p.preset.name)
            putFloat(KEY_COURSE_COLOR_DEPTH, p.depth)
            putFloat(KEY_COURSE_COLOR_RICHNESS, p.richness)
            putBoolean(KEY_COURSE_COLOR_UNIFORM, p.uniform)
        }
        notifyChanged(KEY_COURSE_COLOR_PRESET)
    }

    const val KEY_SHOW_CURRENT_COURSE = "show_current_course_hint"
    const val KEY_COLLAPSE_COMPLETED = "collapse_completed_courses"
    const val KEY_COMPLETED_GRID_MODE = "completed_grid_mode"
    fun isCollapseCompleted(ctx: Context): Boolean = displayValue {
        runCatching { sp(ctx).getBoolean(KEY_COLLAPSE_COMPLETED, true) }.getOrDefault(true)
    }
    fun setCollapseCompleted(ctx: Context, enabled: Boolean) {
        sp(ctx).edit { putBoolean(KEY_COLLAPSE_COMPLETED, enabled) }
        notifyChanged(KEY_COLLAPSE_COMPLETED)
    }
    fun getCompletedGridMode(ctx: Context): CompletedGridMode = displayValue {
        CompletedGridMode.fromKey(runCatching { sp(ctx).getString(KEY_COMPLETED_GRID_MODE, null) }.getOrNull())
    }
    fun setCompletedGridMode(ctx: Context, mode: CompletedGridMode) {
        sp(ctx).edit { putString(KEY_COMPLETED_GRID_MODE, mode.key) }
        notifyChanged(KEY_COMPLETED_GRID_MODE)
    }
    const val KEY_PERIOD_AXIS_STYLE = "period_axis_style"
    const val KEY_COURSE_TIME_MODE = "course_time_mode"
    const val KEY_GRID_DIVIDER_MODE = "grid_divider_mode"
    fun getPeriodAxisStyle(ctx: Context): PeriodAxisStyle = displayValue {
        PeriodAxisStyle.entries.firstOrNull { it.name == sp(ctx).getString(KEY_PERIOD_AXIS_STYLE,null) } ?: PeriodAxisStyle.NumberFirst
    }
    fun setPeriodAxisStyle(ctx: Context, value: PeriodAxisStyle) {
        sp(ctx).edit().putString(KEY_PERIOD_AXIS_STYLE,value.name).apply(); notifyChanged(KEY_PERIOD_AXIS_STYLE)
    }
    fun getCourseTimeMode(ctx: Context): CourseTimeMode = displayValue {
        CourseTimeMode.entries.firstOrNull { it.name == sp(ctx).getString(KEY_COURSE_TIME_MODE,null) } ?: CourseTimeMode.CurrentAndNext
    }
    fun setCourseTimeMode(ctx: Context, value: CourseTimeMode) {
        sp(ctx).edit().putString(KEY_COURSE_TIME_MODE,value.name).apply(); notifyChanged(KEY_COURSE_TIME_MODE)
    }
    fun getGridDividerMode(ctx: Context): GridDividerMode = displayValue {
        GridDividerMode.entries.firstOrNull { it.name == sp(ctx).getString(KEY_GRID_DIVIDER_MODE,null) } ?: GridDividerMode.Sections
    }
    fun setGridDividerMode(ctx: Context, value: GridDividerMode) {
        sp(ctx).edit().putString(KEY_GRID_DIVIDER_MODE,value.name).apply(); notifyChanged(KEY_GRID_DIVIDER_MODE)
    }
    const val DEFAULT_SHOW_CURRENT_COURSE = true
    fun getShowCurrentCourse(ctx: Context): Boolean = displayValue {
        ScheduleMoment.showHint(if (sp(ctx).contains(KEY_SHOW_CURRENT_COURSE))
            sp(ctx).getBoolean(KEY_SHOW_CURRENT_COURSE, DEFAULT_SHOW_CURRENT_COURSE) else null)
    }
    fun setShowCurrentCourse(ctx: Context, value: Boolean) {
        sp(ctx).edit().putBoolean(KEY_SHOW_CURRENT_COURSE, value).apply()
        notifyChanged(KEY_SHOW_CURRENT_COURSE)
    }

    fun setCourseAppearance(ctx: Context, value: CourseAppearance) {
        sp(ctx).edit()
            .putString(KEY_COURSE_COLOR_STYLE, value.style)
            .putBoolean(KEY_COURSE_COLORLESS, value.colorless)
            .apply()
        notifyChanged(KEY_COURSE_COLOR_STYLE)
    }

    fun setCourseColorStyle(ctx: Context, v: String) {
        sp(ctx).edit().putString(
            KEY_COURSE_COLOR_STYLE,
            if (v == COURSE_STYLE_FILL) COURSE_STYLE_FILL else COURSE_STYLE_BAR
        ).apply()
        notifyChanged(KEY_COURSE_COLOR_STYLE)
    }

    fun setCourseColorless(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_COURSE_COLORLESS, v).apply()
    }


    fun isWidgetSeparator(ctx: Context): Boolean =
        true

    fun setWidgetSeparator(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_WIDGET_SEPARATOR, v).apply()
    }


    fun getGridScale(ctx: Context): Float =
        displayValue {
            sp(ctx).getFloat(KEY_GRID_SCALE, 1.0f).coerceIn(0.7f, 1.3f)
        }

    fun setGridScale(ctx: Context, v: Float) {
        sp(ctx).edit().putFloat(KEY_GRID_SCALE, v.coerceIn(0.7f, 1.3f)).apply()
        notifyChanged(KEY_GRID_SCALE)
    }

    fun isGridAutoHideEmptyEvening(ctx: Context): Boolean =
        displayValue {
            sp(ctx).getBoolean(KEY_GRID_AUTO_HIDE_EMPTY_EVENING, true)
        }

    fun setGridAutoHideEmptyEvening(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_GRID_AUTO_HIDE_EMPTY_EVENING, v).apply()
        notifyChanged(KEY_GRID_AUTO_HIDE_EMPTY_EVENING)
    }

    fun isGridAdaptiveHeight(ctx: Context): Boolean =
        displayValue {
            sp(ctx).getBoolean(KEY_GRID_ADAPTIVE_HEIGHT, true)
        }

    fun setGridAdaptiveHeight(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_GRID_ADAPTIVE_HEIGHT, v).apply()
        notifyChanged(KEY_GRID_ADAPTIVE_HEIGHT)
    }

    fun isGridPinchZoom(ctx: Context): Boolean =
        displayValue { sp(ctx).getBoolean(KEY_GRID_PINCH_ZOOM, true) }

    fun setGridPinchZoom(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_GRID_PINCH_ZOOM, v).apply()
        notifyChanged(KEY_GRID_PINCH_ZOOM)
    }

    fun isNearestBusyDay(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_NEAREST_BUSY_DAY, DEFAULT_NEAREST_BUSY_DAY)

    fun setNearestBusyDay(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_NEAREST_BUSY_DAY, v).apply()
        notifyChanged(KEY_NEAREST_BUSY_DAY)
    }

    fun getGridEveningStart(ctx: Context): String =
        displayValue {
            sp(ctx).getString(KEY_GRID_EVENING_START, "18:00") ?: "18:00"
        }

    fun setGridEveningStart(ctx: Context, v: String) {
        sp(ctx).edit().putString(KEY_GRID_EVENING_START, v).apply()
        notifyChanged(KEY_GRID_EVENING_START)
    }

    private fun rowScaleKey(ctx: Context) =
        if (isGridAdaptiveHeight(ctx)) KEY_GRID_ADAPTIVE_ROW_SCALE else KEY_GRID_ROW_SCALE

    fun getGridRowScale(ctx: Context): Float = displayValue {
        sp(ctx).getFloat(rowScaleKey(ctx), 1f).takeIf { it.isFinite() && it > 0f } ?: 1f
    }

    fun setGridRowScale(ctx: Context, v: Float) {
        if (!v.isFinite() || v <= 0f) return
        val key = rowScaleKey(ctx)
        sp(ctx).edit().putFloat(key, v).apply()
        notifyChanged(key)
    }

    fun getWeekScale(ctx: Context): Float =
        displayValue {
            sp(ctx).getFloat(KEY_WEEK_SCALE, 1.0f).coerceIn(0.7f, 1.3f)
        }

    fun setWeekScale(ctx: Context, v: Float) {
        sp(ctx).edit().putFloat(KEY_WEEK_SCALE, v.coerceIn(0.7f, 1.3f)).apply()
        notifyChanged(KEY_WEEK_SCALE)
    }


    fun getGridCornerRatio(ctx: Context): Float =
        displayValue {
            sp(ctx).getFloat(KEY_GRID_CORNER_RATIO, 1.0f).coerceIn(0f, 2f)
        }

    fun setGridCornerRatio(ctx: Context, v: Float) {
        sp(ctx).edit().putFloat(KEY_GRID_CORNER_RATIO, v.coerceIn(0f, 2f)).apply()
        notifyChanged(KEY_GRID_CORNER_RATIO)
    }


    fun isWeekTwoColumn(ctx: Context): Boolean =
        displayValue {
            sp(ctx).getBoolean(KEY_WEEK_TWO_COLUMN, false)
        }

    fun setWeekTwoColumn(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_WEEK_TWO_COLUMN, v).apply()
        notifyChanged(KEY_WEEK_TWO_COLUMN)
    }

    fun getWeekTwoColumnMode(ctx: Context): String =
        displayValue {
            "days"
        }

    fun setWeekTwoColumnMode(ctx: Context, v: String) {
        sp(ctx).edit().putString(KEY_WEEK_TWO_COLUMN_MODE, if (v == "balance") "balance" else "days").apply()
        notifyChanged(KEY_WEEK_TWO_COLUMN_MODE)
    }

    fun isWeekHideEmptyDays(ctx: Context): Boolean =
        displayValue {
            sp(ctx).getBoolean(KEY_WEEK_HIDE_EMPTY_DAYS, false)
        }

    fun setWeekHideEmptyDays(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_WEEK_HIDE_EMPTY_DAYS, v).apply()
        notifyChanged(KEY_WEEK_HIDE_EMPTY_DAYS)
    }


    fun isWeekUseAlias(ctx: Context): Boolean =
        displayValue {
            true
        }

    fun setWeekUseAlias(ctx: Context, v: Boolean) {
        sp(ctx).edit { putBoolean(KEY_WEEK_USE_ALIAS, v) }
        notifyChanged(KEY_WEEK_USE_ALIAS)
    }

    fun isGridUseAlias(ctx: Context): Boolean =
        displayValue {
            true
        }

    fun setGridUseAlias(ctx: Context, v: Boolean) {
        sp(ctx).edit { putBoolean(KEY_GRID_USE_ALIAS, v) }
        notifyChanged(KEY_GRID_USE_ALIAS)
    }

    fun isWidgetUseAlias(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_WIDGET_USE_ALIAS, false)

    fun setWidgetUseAlias(ctx: Context, v: Boolean) {
        sp(ctx).edit { putBoolean(KEY_WIDGET_USE_ALIAS, v) }
        notifyChanged(KEY_WIDGET_USE_ALIAS)
    }


    fun isHolidayGreyHoliday(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_HOLIDAY_GREY_HOLIDAY, true)

    fun setHolidayGreyHoliday(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_HOLIDAY_GREY_HOLIDAY, v).apply()
        notifyChanged(KEY_HOLIDAY_GREY_HOLIDAY)
    }

    fun isHolidayGreyWeekend(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_HOLIDAY_GREY_WEEKEND, false)

    fun setHolidayGreyWeekend(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_HOLIDAY_GREY_WEEKEND, v).apply()
    }

    fun getHolidayStyle(ctx: Context): String =
        displayValue {
            sp(ctx).getString(KEY_HOLIDAY_STYLE, "grey") ?: "grey"
        }

    fun setHolidayStyle(ctx: Context, style: String) {
        require(style == "grey" || style == "strikethrough")
        sp(ctx).edit().putString(KEY_HOLIDAY_STYLE, style).apply()
        notifyChanged(KEY_HOLIDAY_STYLE)
    }

    fun isHolidayIgnoreWorkday(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_HOLIDAY_IGNORE_WORKDAY, true)

    fun setHolidayIgnoreWorkday(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_HOLIDAY_IGNORE_WORKDAY, v).apply()
    }


    fun getHolidayRanges(ctx: Context): List<com.imsx3d.classy.util.HolidayRange> =
        com.imsx3d.classy.util.HolidayRangeOps.decodeOverrides(sp(ctx).getString(KEY_HOLIDAY_OVERRIDES, "[]") ?: "[]")

    fun setHolidayRanges(ctx: Context, ranges: List<com.imsx3d.classy.util.HolidayRange>) {
        sp(ctx).edit().putString(KEY_HOLIDAY_OVERRIDES, com.imsx3d.classy.util.HolidayRangeOps.encodeOverrides(ranges)).apply()
        notifyChanged(KEY_HOLIDAY_OVERRIDES)
    }


    private fun transferKey(tableId: Long) = "holiday_transfer_$tableId"

    fun getHolidayTransfers(ctx: Context, tableId: Long): List<com.imsx3d.classy.util.HolidayTransferEntry> =
        com.imsx3d.classy.util.HolidayRangeOps.HolidayTransferOps.decodeTransfers(
            sp(ctx).getString(transferKey(tableId), "[]") ?: "[]"
        )

    fun setHolidayTransfers(ctx: Context, tableId: Long, transfers: List<com.imsx3d.classy.util.HolidayTransferEntry>) {
        sp(ctx).edit().putString(
            transferKey(tableId),
            com.imsx3d.classy.util.HolidayRangeOps.HolidayTransferOps.encodeTransfers(transfers)
        ).apply()
        notifyChanged(transferKey(tableId))
    }

    fun updateHolidayTransfer(
        ctx: Context,
        tableId: Long,
        sourceDate: java.time.LocalDate,
        targetDate: java.time.LocalDate?,
        segmentId: String
    ) {
        val ops = com.imsx3d.classy.util.HolidayRangeOps.HolidayTransferOps
        val existing = getHolidayTransfers(ctx, tableId)
        val next = if (targetDate == null) {
            existing.filterNot { it.sourceDate == sourceDate }
        } else {
            ops.withTargetExclusivity(existing, com.imsx3d.classy.util.HolidayTransferEntry(sourceDate, targetDate, segmentId))
        }
        setHolidayTransfers(ctx, tableId, next)
    }

    fun clearHolidayTransfers(ctx: Context, tableId: Long) {
        sp(ctx).edit().remove(transferKey(tableId)).apply()
        notifyChanged(transferKey(tableId))
    }


    fun updateChannel(ctx: Context): UpdateChannel {
        val install = ctx.getSharedPreferences("classy_install", Context.MODE_PRIVATE)
        val initial = install.getString(KEY_UPDATE_CHANNEL, null) ?: run {
            val name = UpdateChannel.defaultFor(com.imsx3d.classy.BuildConfig.VERSION_NAME).name
            install.edit().putString(KEY_UPDATE_CHANNEL, name).apply()
            name
        }
        val saved = sp(ctx).getString(KEY_UPDATE_CHANNEL, initial)
        return UpdateChannel.entries.firstOrNull { it.name == saved } ?: UpdateChannel.Stable
    }

    fun setUpdateChannel(ctx: Context, channel: UpdateChannel) {
        sp(ctx).edit().putString(KEY_UPDATE_CHANNEL, channel.name).apply()
        UpdateNotifier.clearCache()
    }

    fun isUpdateCheckEnabled(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_UPDATE_CHECK_ENABLED, true)

    fun setUpdateCheckEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean(KEY_UPDATE_CHECK_ENABLED, v).apply()
    }
}
