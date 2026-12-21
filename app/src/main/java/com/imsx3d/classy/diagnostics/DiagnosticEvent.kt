package com.imsx3d.classy.diagnostics

enum class DiagnosticField { RESULT, REASON, COUNT, FAILED_COUNT, DURATION_MS, STEP, CODE, VERSION,
    SDK, TIME_MS, ACTUAL_TIME_MS, KIND, SETTING, VALUE, EXCEPTION, STACK, PAGE, SESSION, PROTOCOL, SOURCE, SCHOOL, FORMAT }

enum class DiagnosticEvent(val module: String, val level: String, vararg val fields: DiagnosticField) {
    START("app", "info", DiagnosticField.VERSION, DiagnosticField.SDK),
    EXIT("app", "info", DiagnosticField.REASON, DiagnosticField.TIME_MS),
    CRASH("app", "error", DiagnosticField.EXCEPTION, DiagnosticField.STACK, DiagnosticField.PAGE),
    IMPORT("import", "info", DiagnosticField.STEP, DiagnosticField.RESULT, DiagnosticField.COUNT, DiagnosticField.FAILED_COUNT, DiagnosticField.DURATION_MS, DiagnosticField.CODE, DiagnosticField.SESSION, DiagnosticField.PROTOCOL, DiagnosticField.SCHOOL, DiagnosticField.FORMAT),
    REMINDER("reminder", "info", DiagnosticField.KIND, DiagnosticField.RESULT, DiagnosticField.TIME_MS, DiagnosticField.ACTUAL_TIME_MS, DiagnosticField.REASON),
    WIDGET("widget", "info", DiagnosticField.KIND, DiagnosticField.RESULT, DiagnosticField.COUNT, DiagnosticField.TIME_MS),
    DISPLAY("display", "info", DiagnosticField.KIND, DiagnosticField.REASON, DiagnosticField.SDK),
    DATA("data", "info", DiagnosticField.STEP, DiagnosticField.RESULT, DiagnosticField.COUNT, DiagnosticField.VERSION),
    UPDATE("update", "info", DiagnosticField.STEP, DiagnosticField.RESULT, DiagnosticField.CODE, DiagnosticField.SOURCE),
    SETTING("settings", "info", DiagnosticField.SETTING, DiagnosticField.VALUE);
}

object DiagnosticRegistry {
    private val catalogNumbers = setOf(1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70,71,72,73,74,75,76,77,78,79,80,81,82,83,84,85,86,87,88,89,90,91,92,93,94,95,96,97,98,99,100,101,102,103,104,105,106,107,108,109,110,111,112,113,114,115,116,117,118,119,120,121,122,123,124,125,126,127,128,129,130,131,132,133,134,135,136,137,138,139,140,141,142,143,144,145,146,147,148,149,150,151,152,153,154,155,156,157,158,159,160,161,162,163,164,165,166,167,168,169,170,171,172,173,174,175,176,177,178,179,180,181,182,183,184,185,186,187,188,189,190,191,192,193,194,195,196,197,198,199,200,201,202,203,204,205,206,207,208,209,210,211,212,213,214,215,216,217,218,219,220,221,222,223,224,225,226,227,228,229,230,231,232,233,234,235,236,237,238,239,240,241,242,243,244,245,246,247,248,249,250,251,252,253,254,255,256,257,258,259,260,261,262,263,264,265,266,267,268,269,270,271,272,273,274,275,276,277,278,279,280,281,282,283,284,285,286,287,288,289,290,291,292,293,294,295,296,297,298,299,300,301,302,303,304,305,306,307,308,309,310,311,312,313,314,315,316,317,318,319,320,321,322,323,324,325,326,327,328,329,330,331,332,333,334,335,336,337,338,339,340,341,342,343,344,345,346,347,348,349,350)
    private val protocols = setOf(
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_CELL_GRID,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_GXZYXYSY,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_HELP,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_ZF,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_ZF_1,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_ZF_NEW,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_URP,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_URP_NEW,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ_OLD,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ_CRAZY,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ_BR,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ_WITH_NODE,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_CF,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_CF_NEW,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_PKU,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_BNUZ,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_LOGIN,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_MAINTAIN,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_WISEDU,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_KINGO_NEW,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_JZ,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_SOUTH_SOFT,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_CHAOXING_LEGACY,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_SHUWEI,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_SUDA_POST,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_CUMTB,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_XJU_POST,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_CQU,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_HNUST,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_HNIU,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ_IEAS,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ_APP,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_UCAS,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_BJTU,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_YETHAN,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_EAMS5,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_SEU,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_ZJU,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_USTC,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_SCU,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_NEU,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_CHAOXING,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_BOYA_PP,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_WHUT,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_CLASSIC_EAMS,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_KUST,
        com.imsx3d.classy.data.jw.JwProtocol.TYPE_NUIT
    ) + "unknown"
    private val symbols = setOf("start", "finish", "success", "failure", "cancel", "parse", "capture", "login", "export", "check", "download", "install", "migration", "undo", "redo", "integrity", "scheduled", "delivered", "blocked", "permission", "channel", "before_class", "today", "tomorrow", "added", "deleted", "refresh", "boundary", "solid", "frosted", "liquid", "auto", "unsupported", "power_saver", "reduced_transparency", "high_contrast", "none", "unknown", "enabled", "disabled", "github", "mirror", "exact_alarm", "live_card")
    val settingKeys = setOf("dark_mode", "theme_mode", "theme_key", "haptics_enabled", "reminder_master", "before_class_enabled", "before_class_banner", "before_class_fluid", "daily_reminder", "today_reminder", "tomorrow_reminder", "reduce_transparency", "dock_material", "high_refresh_rate", "update_check_enabled", "grid_adaptive_height", "course_color_style", "semester_start", "semester_weeks")
    private val settingValues = symbols + setOf("system", "dark", "light", "classic", "midnight", "slate", "fill", "bar", "glass", "white_fog", "true", "false")

    fun accept(event: DiagnosticEvent, values: Map<DiagnosticField, Any>): Map<String, Any> {
        require(values.keys.all { it in event.fields }) { "Unregistered diagnostic field" }
        return values.mapKeys { it.key.name.lowercase() }.mapValues { (key, value) ->
            val field = DiagnosticField.valueOf(key.uppercase())
            val valid = when (field) {
                DiagnosticField.COUNT, DiagnosticField.FAILED_COUNT, DiagnosticField.DURATION_MS, DiagnosticField.CODE,
                DiagnosticField.VERSION, DiagnosticField.SDK, DiagnosticField.TIME_MS, DiagnosticField.ACTUAL_TIME_MS, DiagnosticField.SESSION -> value is Int || value is Long
                DiagnosticField.SCHOOL -> value == "custom" || value in catalogNumbers
                DiagnosticField.FORMAT -> value in setOf("native", "wakeup_share", "json", "ics", "html", "csv", "text", "empty")
                DiagnosticField.PROTOCOL -> value in protocols
                DiagnosticField.SETTING -> value in settingKeys
                DiagnosticField.VALUE -> value is Boolean || value is Int || value is Float && value.isFinite() || value in settingValues
                DiagnosticField.PAGE -> value in setOf("main", "import", "diagnostics", "about", "other")
                DiagnosticField.EXCEPTION -> value is String && value.length <= 180 && runCatching { Throwable::class.java.isAssignableFrom(Class.forName(value, false, javaClass.classLoader)) }.getOrDefault(false)
                DiagnosticField.STACK -> value is String && value.length <= 6000 && (value.isEmpty() || value.lines().all { it.matches(Regex("com\\.imsx3d\\.classy\\.[A-Za-z0-9_$.]+#[A-Za-z0-9_$<>-]+:-?[0-9]{1,6}")) })
                DiagnosticField.REASON -> value is Int || value in symbols
                else -> value in symbols
            }
            require(valid) { "Unsupported diagnostic value" }
            value
        }
    }
}
