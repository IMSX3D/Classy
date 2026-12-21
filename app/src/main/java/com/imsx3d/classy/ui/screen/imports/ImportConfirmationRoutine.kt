package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.util.TimeTableUtils

internal fun importConfirmationTimeJson(
    currentJson: String,
    incomingJson: String,
    requiredNodeCount: Int
): String = if (incomingJson.isBlank() && currentJson.isBlank()) {
    TimeTableUtils.mergeMostComplete(
        currentJson = TimeTableUtils.DEFAULT_TIME_JSON,
        incomingJson = "",
        requiredNodeCount = requiredNodeCount
    )
} else {
    TimeTableUtils.mergeMostComplete(currentJson, incomingJson, requiredNodeCount)
}
