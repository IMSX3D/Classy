package com.imsx3d.classy.util

object UpdateNoticeCore {
    fun isVisible(update: UpdateInfo?, dismissedVersion: String?): Boolean =
        update?.isUpdateAvailable == true && update.version.isNotBlank() &&
            update.version != dismissedVersion
}
