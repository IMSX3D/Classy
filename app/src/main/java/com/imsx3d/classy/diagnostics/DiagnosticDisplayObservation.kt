package com.imsx3d.classy.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.imsx3d.classy.ui.classy.glass.ClassyGlassState

@Composable
fun DiagnosticDisplayObservation(glass: ClassyGlassState) {
    val context=androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(glass.requested,glass.material) {
        val power=context.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode
        val reduced=com.imsx3d.classy.util.AppPrefs.isReduceTransparency(context)
        Diagnostics.record(DiagnosticEvent.DISPLAY, DiagnosticField.KIND to glass.material.name.lowercase(),
            DiagnosticField.REASON to when { glass.material==glass.requested -> "none"
                reduced -> "reduced_transparency"; power -> "power_saver"; else -> "unsupported" },
            DiagnosticField.SDK to android.os.Build.VERSION.SDK_INT)
    }
}
