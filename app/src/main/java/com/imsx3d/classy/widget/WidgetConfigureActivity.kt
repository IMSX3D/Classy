package com.imsx3d.classy.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.ui.screen.widget.WidgetEditScreen
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.LocaleHelper

class WidgetConfigureActivity : ComponentActivity() {
    private var showsEditor = false
    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapDefault(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        Log.i(TAG, "onCreate appWidgetId=$appWidgetId")
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            Log.w(TAG, "no EXTRA_APPWIDGET_ID — canceling")
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }

        val existingBinding = WidgetBindingStore.get(this, appWidgetId)
        if (WidgetConfigureCore.isFirstAdd(existingBinding)) {
            WidgetBindingStore.put(this, appWidgetId, WidgetConfigureCore.FIRST_ADD_BINDING)
            Log.i(TAG, "first-add: wrote sentinel binding for $appWidgetId, finishing OK in 600ms")
            window.decorView.postDelayed({
                if (!isFinishing) finishWithResult(Activity.RESULT_OK)
            }, 600L)
            return
        }

        showsEditor = true
        com.imsx3d.classy.ui.nav.TaskActivityTransitions.install(this)
        Log.i(TAG, "re-edit: existing binding=$existingBinding, showing edit screen")
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finishWithResult(Activity.RESULT_OK)
            }
        })

        val themeKey = AppPrefs.getThemeKey(this)
        setContent {
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val dark = AppPrefs.isDarkMode(this@WidgetConfigureActivity, systemDark)
            SleepyThemeProvider(darkTheme = dark, themeKey = themeKey) {
                val editorCanvas = rememberDefaultUiPalette(forScheduleDisplay = true)?.surfaces?.base
                DisposableEffect(editorCanvas) {
                    val originalBackground = window.decorView.background
                    if (editorCanvas != null) {
                        window.setBackgroundDrawable(ColorDrawable(editorCanvas.toArgb()))
                    }
                    onDispose {
                        if (editorCanvas != null && !isFinishing && !isChangingConfigurations) {
                            window.setBackgroundDrawable(originalBackground)
                        }
                    }
                }
                WidgetEditScreen(
                    widgetId = appWidgetId,
                    onBack = { finishWithResult(Activity.RESULT_OK) }
                )
            }
        }
    }

    override fun finish() {
        super.finish()
        if (showsEditor) com.imsx3d.classy.ui.nav.TaskActivityTransitions.afterFinish(this)
    }

    private fun finishWithResult(resultCode: Int) {
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(resultCode, result)
        finish()
    }

    private companion object {
        const val TAG = "SleepyWidgetCfg"
    }
}
