package com.imsx3d.classy.ui.theme

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AppearanceScheme(
    val schemaVersion: Int,
    val key: String,
    val background: Background,
    val material: Material,
    val accentStyle: AccentStyle,
    val todayHeader: TodayHeader,
    val courseColors: CourseColors,
    val themeColor: ThemeColor,
) {
    init {
        require(schemaVersion == SCHEMA_VERSION) { "Unsupported appearance schema version" }
        require(key.isNotBlank()) { "Appearance scheme key must not be blank" }
    }

    @Serializable
    sealed interface Background {
        @Serializable @SerialName("none") data object None : Background
        @Serializable @SerialName("mesh") data class Mesh(val key: String) : Background {
            init { require(key.isNotBlank()) { "Mesh reference must not be blank" } }
        }
        @Serializable @SerialName("style") data class Style(val key: String) : Background {
            init { require(key.isNotBlank()) { "Style reference must not be blank" } }
        }
        @Serializable @SerialName("image") data class Image(val localRef: String) : Background {
            init { require(localRef.isNotBlank()) { "Image reference must not be blank" } }
        }
    }

    @Serializable
    enum class Material {
        @SerialName("auto") Auto,
        @SerialName("solid") Solid,
        @SerialName("frosted") Frosted,
        @SerialName("liquid") Liquid,
    }

    @Serializable
    enum class AccentStyle {
        @SerialName("theme") Theme,
        @SerialName("ink") Ink,
        @SerialName("mixed") Mixed,
    }

    @Serializable
    enum class TodayHeader {
        @SerialName("E") NeutralWithBar,
    }

    @Serializable
    data class CourseColors(val preset: CoursePreset)

    @Serializable
    enum class CoursePreset {
        @SerialName("soft") Soft,
        @SerialName("vivid") Vivid,
        @SerialName("mono") Mono,
        @SerialName("theme") Theme,
        @SerialName("scene") Scene,
    }

    @Serializable
    sealed interface ThemeColor {
        fun legacyKey(): String

        @Serializable @SerialName("builtin") data class Builtin(val key: String) : ThemeColor {
            init {
                require(key.isNotBlank()) { "Palette reference must not be blank" }
                require(key != ThemePresets.KEY_SYSTEM && !key.startsWith(ThemePresets.CUSTOM_KEY_PREFIX)) {
                    "System and custom references must use their own kind"
                }
            }
            override fun legacyKey(): String = key
        }

        @Serializable @SerialName("system") data object System : ThemeColor {
            override fun legacyKey(): String = ThemePresets.KEY_SYSTEM
        }

        @Serializable @SerialName("custom") data class Custom(val id: String) : ThemeColor {
            init { require(id.isNotBlank()) { "Custom palette id must not be blank" } }
            override fun legacyKey(): String = ThemePresets.CUSTOM_KEY_PREFIX + id
        }

        companion object {
            fun fromLegacyKey(key: String): ThemeColor = when {
                key == ThemePresets.KEY_SYSTEM -> System
                key.startsWith(ThemePresets.CUSTOM_KEY_PREFIX) -> Custom(key.removePrefix(ThemePresets.CUSTOM_KEY_PREFIX))
                else -> Builtin(key)
            }
        }
    }

    companion object {
        const val SCHEMA_VERSION = 1
        const val CLASSIC_KEY = "classic"

        val Classic = AppearanceScheme(
            schemaVersion = SCHEMA_VERSION,
            key = CLASSIC_KEY,
            background = Background.None,
            material = Material.Auto,
            accentStyle = AccentStyle.Mixed,
            todayHeader = TodayHeader.NeutralWithBar,
            courseColors = CourseColors(CoursePreset.Soft),
            themeColor = ThemeColor.Builtin(CLASSIC_KEY),
        )
    }
}
