package com.imsx3d.classy.util

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted

object UpdateNotifier {
    private val startupCheck = StartupCheck()

    private val _updateAvailable = MutableStateFlow<UpdateInfo?>(null)
    val updateAvailable: StateFlow<UpdateInfo?> = _updateAvailable.asStateFlow()

    private val _dismissedVersion = MutableStateFlow("")
    private val noticeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val noticeVisible: StateFlow<Boolean> = combine(_updateAvailable, _dismissedVersion) { update, dismissed ->
        UpdateNoticeCore.isVisible(update, dismissed)
    }.stateIn(noticeScope, SharingStarted.Eagerly, false)

    fun loadDismissedVersion(context: Context) {
        _dismissedVersion.value = AppPrefs.getUpdateNoticeDismissedVersion(context)
    }

    fun dismiss(version: String, context: Context) {
        if (version.isBlank()) return
        AppPrefs.setUpdateNoticeDismissedVersion(context, version)
        _dismissedVersion.value = version
    }

    fun showMockUpdate() {
        _updateAvailable.value = UpdateInfo(
            version = "1.0.58",
            changelog = "## Mock update\\n\\n- 新版本提醒预览\\n- 课程表显示优化",
            downloadUrl = "https://example.invalid/mock.apk",
            isUpdateAvailable = true
        )
    }

    fun maybeCheckOnStart(context: Context, scope: CoroutineScope) {
        if (!AppIdentity.hasReleaseUpdates) return
        if (!AppPrefs.isUpdateCheckEnabled(context)) return
        val appContext = context.applicationContext
        startupCheck.start(scope, { UpdateManager.fetchUpdateInfo(appContext) }) { info ->
            _updateAvailable.value = info.takeIf { it.isUpdateAvailable }
        }
    }

    fun clearCache() {
        startupCheck.reset { _updateAvailable.value = null }
    }
}
