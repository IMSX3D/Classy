package com.imsx3d.classy.ui.theme

class AppearanceSchemeStore(private val readRaw: () -> String?, private val writeRaw: (String) -> Unit) {
    fun read(): Result<AppearanceScheme>? = readRaw()?.let(AppearanceSchemeCodec::decode)
    fun save(scheme: AppearanceScheme) { writeRaw(AppearanceSchemeCodec.encode(scheme)) }
    fun import(document: String): Result<AppearanceScheme> = AppearanceSchemeCodec.decode(document).onSuccess {
        writeRaw(document)
    }

    companion object {
        const val KEY = "appearance_scheme_v1"
        fun from(context: android.content.Context): AppearanceSchemeStore {
            val prefs = context.applicationContext.getSharedPreferences("sleepy_prefs",android.content.Context.MODE_PRIVATE)
            return AppearanceSchemeStore({ prefs.getString(KEY,null) }, { raw ->
                prefs.edit().putString(KEY,raw).apply()
            })
        }
    }
}
