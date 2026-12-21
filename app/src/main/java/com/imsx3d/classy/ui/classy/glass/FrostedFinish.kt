package com.imsx3d.classy.ui.classy.glass

enum class FrostedFinish(val key: String) {
    Clarity("clarity"),
    WhiteFog("white_fog"), Enhanced("enhanced");

    companion object {
        fun fromStored(value: Any?): FrostedFinish = entries.firstOrNull { it.key == value } ?: WhiteFog
    }
}
