package com.imsx3d.classy.ui.classy.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.imsx3d.classy.data.ScheduleBackgroundStore
import com.imsx3d.classy.ui.classy.background.BackgroundMode
import com.imsx3d.classy.ui.classy.background.ScheduleBackgroundPreferences

enum class ClassyMaterialChoice(val key: String, val manual: ClassyMaterial?) {
    Auto("auto", null),
    Solid("solid", ClassyMaterial.Solid),
    Frosted("frosted", ClassyMaterial.Frosted),
    Liquid("liquid", ClassyMaterial.Liquid);

    companion object {
        const val DEFAULT_LIQUID_CLARITY = 0.5f

        fun fromKey(key: String?): ClassyMaterialChoice = entries.firstOrNull { it.key == key } ?: Auto
    }

    fun requested(hasBackground: Boolean): ClassyMaterial = manual
        ?: if (hasBackground) ClassyMaterial.Frosted else ClassyMaterial.Solid

    fun finish(stored: FrostedFinish): FrostedFinish = if (this == Auto) FrostedFinish.WhiteFog else stored

}

@Composable
internal fun rememberHasScheduleBackground(): Boolean {
    val context = LocalContext.current
    val revision by ScheduleBackgroundStore.revision.collectAsState()
    return remember(context, revision) {
        val mode = ScheduleBackgroundPreferences.read(context).mode
        mode != BackgroundMode.None && (mode != BackgroundMode.Image ||
            com.imsx3d.classy.ui.screen.studio.StudioPreferences.activeImage(context) != null)
    }
}
