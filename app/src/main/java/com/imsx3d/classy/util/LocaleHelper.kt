package com.imsx3d.classy.util

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.imsx3d.classy.SleepyApp
import java.util.Locale

object LocaleHelper {

    fun getLocale(langCode: String): Locale =
        if (SupportedLanguages.normalize(langCode) == "en") Locale.ENGLISH
        else Locale.SIMPLIFIED_CHINESE

    fun wrap(ctx: Context, langCode: String): Context {
        val locale = getLocale(langCode)
        Locale.setDefault(locale)

        val config = Configuration(ctx.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        config.setLayoutDirection(locale)

        val wrapped = ctx.createConfigurationContext(config)

        return try {
            val res = wrapped.resources
            val cfg = res.configuration
            cfg.setLocale(locale)
            cfg.setLocales(LocaleList(locale))
            cfg.setLayoutDirection(locale)
            @Suppress("DEPRECATION")
            res.updateConfiguration(cfg, res.displayMetrics)
            wrapped
        } catch (_: Throwable) {
            wrapped
        }
    }

    fun wrapDefault(ctx: Context): Context {
        val lang = try {
            AppPrefs.getLanguage(SleepyApp.get())
        } catch (_: Throwable) {
            "zh-CN"
        }
        return wrap(ctx, lang)
    }
}
