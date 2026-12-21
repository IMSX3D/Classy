package com.imsx3d.classy.ui.screen.mine

import com.imsx3d.classy.ui.component.SettingsResetFeedback
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.ui.semantics.Role
import com.imsx3d.classy.ui.classy.ClassyAnchoredMenu
import com.imsx3d.classy.ui.component.WhatsNewDialog
import com.imsx3d.classy.util.UpdateChannel
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.imsx3d.classy.BuildConfig
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.GlasenseSnackbarHost
import com.imsx3d.classy.ui.component.SettingsSection
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.component.SettingsSwitchRow
import com.imsx3d.classy.util.AppIdentity
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.UpdateInfo
import com.imsx3d.classy.util.UpdateManager
import com.imsx3d.classy.util.UpdateNotifier
import com.imsx3d.classy.ui.theme.noRippleClickable
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import com.imsx3d.classy.ui.component.GlasenseIconButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenLicense: () -> Unit = {},
    updateNoticeVisible: Boolean = false
) {
    var letterRevealed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var letterOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var letterOpenRequest by remember { mutableStateOf(0) }
    val aboutListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestVersionFormat = stringResource(R.string.about_update_latest)
    var uiState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var checkJob by remember { mutableStateOf<Job?>(null) }
    var showNotes by remember { mutableStateOf(false) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val updateAvailable by UpdateNotifier.updateAvailable.collectAsState()
    val updateBanner = updateAvailable.takeIf { updateNoticeVisible }

    LaunchedEffect(letterOpenRequest) {
        if (letterOpenRequest > 0) {
            androidx.compose.runtime.withFrameNanos { }
            aboutListState.animateScrollToItem(if (updateBanner == null) 1 else 2)
        }
    }

    fun openUrl(url: String) {
        if (url.isBlank()) return
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    fun checkUpdate() {
        if (!AppIdentity.hasReleaseUpdates || uiState is UpdateUiState.Checking ||
            uiState is UpdateUiState.Downloading || uiState is UpdateUiState.Installing) return
        uiState = UpdateUiState.Checking
        checkJob = scope.launch {
            runCatching { UpdateManager.fetchUpdateInfo(context) }
                .onSuccess { info ->
                    if (info.isUpdateAvailable) {
                        uiState = UpdateUiState.UpdateAvailable(
                            info.version, info.changelog, info.downloadUrl
                        )
                    } else {
                        uiState = UpdateUiState.NoUpdate(BuildConfig.VERSION_NAME)
                    }
                }
                .onFailure {
                    if (it is CancellationException) throw it
                    uiState = UpdateUiState.Failed(stage = UpdateFailureStage.Check)
                }
        }
    }

    fun startDownload(version: String, changelog: String, url: String) {
        if (!com.imsx3d.classy.util.isValidDownloadUrl(url)) {
            uiState = UpdateUiState.UpdateAvailable(version, changelog, "")
            return
        }
        val info = UpdateInfo(version, changelog, url, true)
        uiState = UpdateUiState.Downloading(0, version)
        downloadJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var stage = UpdateFailureStage.Download
            runCatching {
                val file = UpdateManager.downloadApk(context, info) { progress ->
                    uiState = UpdateUiState.Downloading(progress, version)
                }
                stage = UpdateFailureStage.Installer
                UpdateManager.install(context, file)
            }.onSuccess {
                uiState = UpdateUiState.Installing
            }.onFailure { e ->
                if (e is CancellationException) {
                    uiState = UpdateUiState.UpdateAvailable(version, changelog, url)
                    throw e
                } else {
                    if (e is UpdateManager.InvalidUpdateApk) stage = UpdateFailureStage.Verification
                    uiState = UpdateUiState.Failed(stage, version, changelog, url)
                }
            }
        }
    }

    LaunchedEffect(uiState) {
        val current = uiState
        if (current is UpdateUiState.NoUpdate) {
            snackbarHostState.showSnackbar(latestVersionFormat.format(current.version))
            uiState = UpdateUiState.Idle
        }
    }

    ClassyScrollingPage(
        listState = aboutListState,
        title = stringResource(R.string.about_title),
        onBack = onBack,
        groupedSpacing = true,
        defaultAppearanceContent = true,
        snackbarHost = { GlasenseSnackbarHost(hostState = snackbarHostState) },
    ) {
        if (updateBanner != null) {
            item(key = "about-update-banner") {
                UpdateBanner(
                    version = updateBanner.version,
                    onClick = { checkUpdate() },
                    onDismiss = { UpdateNotifier.dismiss(updateBanner.version, context) }
                )
            }
        }

        item(key = "about-brand") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                com.imsx3d.classy.ui.component.ClassyBrandCard(onOpenLetter = {
                    letterRevealed = true
                    letterOpen = true
                    letterOpenRequest++
                })
                Text(
                    stringResource(R.string.about_summary),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = stringResource(
                        R.string.about_version_line, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }

        if (letterRevealed) {
            item(key = "developer-letter") {
                com.imsx3d.classy.ui.component.DeveloperLetter(letterOpen) { letterOpen = !letterOpen }
            }
        }

        item(key = "about-developer") {
            SettingsSection(stringResource(R.string.about_section_developer)) {
                SettingsGroupCard {
                SettingsGroupRow(
                    title = AppIdentity.AUTHOR_NAME,
                    subtitle = stringResource(R.string.about_dev_tagline),
                    onClick = { openUrl(AppIdentity.AUTHOR_URL) },
                    trailing = { RowChevron() }
                )
                }
            }
        }

        item(key = "about-project") {
            SettingsSection(stringResource(R.string.about_section_project)) {
                SettingsGroupCard {
                SettingsGroupRow(
                    title = stringResource(R.string.about_repo),
                    subtitle = if (AppIdentity.hasRepo) {
                        AppIdentity.REPO_URL.removePrefix("https://") + "\n" +
                            stringResource(R.string.about_star_invitation)
                    } else {
                        stringResource(R.string.about_repo_pending_detail)
                    },
                    onClick = if (AppIdentity.hasRepo) {
                        { openUrl(AppIdentity.REPO_URL) }
                    } else {
                        null
                    },
                    trailing = {
                        if (AppIdentity.hasRepo) {
                            RowChevron()
                        } else {
                            Text(
                                text = stringResource(R.string.about_repo_pending),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.outline
                            )
                        }
                    }
                )
                SettingsRowDivider()
                SettingsGroupRow(
                    title = stringResource(R.string.about_license_title),
                    subtitle = stringResource(R.string.about_license_row_detail),
                    onClick = onOpenLicense,
                    trailing = { RowChevron() }
                )

                }
            }
        }

        item(key = "about-support") {
            SettingsSection(stringResource(R.string.diag_help)) {
                SettingsGroupCard {
                SettingsGroupRow(title = stringResource(R.string.diag_title), subtitle = stringResource(R.string.diag_export_detail), onClick = {
                    com.imsx3d.classy.diagnostics.DiagnosticsActivity.open(context)
                }, trailing = { RowChevron() })
                SettingsRowDivider()
                SettingsGroupRow(title = stringResource(R.string.diag_group), subtitle = stringResource(R.string.diag_group_detail, AppIdentity.FEEDBACK_QQ_GROUP),
                    onClick = {
                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                            .setPrimaryClip(ClipData.newPlainText("QQ", AppIdentity.FEEDBACK_QQ_GROUP))
                        Toast.makeText(context, R.string.diag_group_copied, Toast.LENGTH_SHORT).show()
                    }, trailing = { Text(stringResource(R.string.diag_copy), style = MaterialTheme.typography.labelLarge, color = colors.primary) })
                if (AppIdentity.hasRepo) {
                    SettingsRowDivider()
                    SettingsGroupRow(title = stringResource(R.string.diag_issue),
                        subtitle = stringResource(R.string.diag_issue_detail),
                        onClick = { openUrl(AppIdentity.newIssueUrl()) }, trailing = { RowChevron() })
                    SettingsRowDivider()
                    SettingsGroupRow(title = stringResource(R.string.diag_private_report),
                        subtitle = stringResource(R.string.diag_private_report_detail),
                        onClick = { openUrl(AppIdentity.REPO_URL + "/security/advisories/new") },
                        trailing = { RowChevron() })
                }
                }
            }
        }

        if (AppIdentity.hasReleaseUpdates) {
            item(key = "about-updates") {
                AboutUpdateSettingsGroup(onChannelChanged = {
                    checkJob?.cancel()
                    uiState = UpdateUiState.Idle
                }, onReadNotes = { showNotes = true }, onCheckUpdate = ::checkUpdate)
            }
        }

        item(key = "about-credits") {
            SettingsSection(stringResource(R.string.about_section_credits)) {
                SettingsGroupCard {
                    SettingsGroupRow(
                        title = "Sleepy",
                        subtitle = stringResource(R.string.about_sleepy_subtitle),
                        onClick = { openUrl(AppIdentity.SLEEPY_URL) },
                        trailing = { RowChevron() }
                    )
                    SettingsRowDivider()
                    SettingsGroupRow(
                        title = "Nevoit",
                        subtitle = stringResource(R.string.about_nevoit_subtitle),
                        onClick = { openUrl(AppIdentity.NEVOIT_URL) },
                        trailing = { RowChevron() }
                    )
                    SettingsRowDivider()
                    SettingsGroupRow(
                        title = "Kyant0",
                        subtitle = stringResource(R.string.about_kyant_subtitle),
                        onClick = { openUrl(AppIdentity.KYANT_URL) },
                        trailing = { RowChevron() }
                    )
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Footnote(stringResource(R.string.about_sleepy_footnote))
                    Footnote(stringResource(R.string.about_credits_footnote))
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.about_maintenance_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurface
                )
                Footnote(stringResource(R.string.about_update_notice))
            }
        }
    }

    if (showNotes) WhatsNewDialog(onManualClose = { showNotes = false })
    UpdateChangelogDialog(
        state = uiState,
        onDismiss = {
            checkJob?.cancel()
            if (uiState !is UpdateUiState.NoUpdate) uiState = UpdateUiState.Idle
        },
        onDownload = { version, changelog, url -> startDownload(version, changelog, url) },
        onCancelDownload = { downloadJob?.cancel() },
        onRetry = { version, changelog, url ->
            val failed = uiState as? UpdateUiState.Failed
            if (failed?.stage == UpdateFailureStage.Check) checkUpdate()
            else startDownload(version, changelog, url)
        }
    )
}

@Composable
internal fun AboutUpdateSettingsGroup(
    onChannelChanged: () -> Unit = {}, onReadNotes: () -> Unit = {}, onCheckUpdate: () -> Unit
) {
    val context = LocalContext.current
    var channel by remember { mutableStateOf(AppPrefs.updateChannel(context)) }
    var expanded by remember { mutableStateOf(false) }
    var updateCheckEnabled by remember { mutableStateOf(AppPrefs.isUpdateCheckEnabled(context)) }
    SettingsSection(stringResource(R.string.about_section_update)) {
        SettingsGroupCard {
            SettingsGroupRow(title = stringResource(R.string.about_update),
                subtitle = stringResource(R.string.about_update_detail),
                onClick = onCheckUpdate, trailing = { RowChevron() })
            SettingsRowDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.about_update_check),
                subtitle = stringResource(R.string.about_update_check_detail),
                checked = updateCheckEnabled,
                onCheckedChange = { value ->
                    updateCheckEnabled = value
                    AppPrefs.setUpdateCheckEnabled(context, value)
                    if (!value) UpdateNotifier.clearCache()
                },
            )
            SettingsRowDivider()
            SettingsGroupRow(title = stringResource(R.string.update_channel), onClick = { expanded = true }, trailing = {
                Box {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(channelLabel(channel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Icon(Icons.Outlined.ExpandMore, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.outline)
                    }
                    ClassyAnchoredMenu(expanded, { expanded = false }, Modifier.width(164.dp)) {
                        UpdateChannel.entries.forEach { option ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(channel == option, role = Role.RadioButton) {
                                    expanded = false
                                    if (channel != option) {
                                        AppPrefs.setUpdateChannel(context, option)
                                        channel = option
                                        onChannelChanged()
                                    }
                                }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(channelLabel(option), Modifier.weight(1f))
                                if (channel == option) Icon(Icons.Outlined.Check, null, Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            })
            SettingsRowDivider()
            SettingsGroupRow(title = stringResource(R.string.update_read_notes), onClick = onReadNotes,
                trailing = { RowChevron() })
            com.imsx3d.classy.ui.component.SettingsResetRow {
                if (SettingsResetFeedback.preferences(context, com.imsx3d.classy.util.PreferenceGroup.Updates) {
                    AppPrefs.resetGroup(context, com.imsx3d.classy.util.PreferenceGroup.Updates)
                }) {
                    updateCheckEnabled = AppPrefs.isUpdateCheckEnabled(context)
                    channel = AppPrefs.updateChannel(context)
                    UpdateNotifier.clearCache()
                    onChannelChanged()
                }
            }
        }
    }
}

@Composable
private fun channelLabel(channel: UpdateChannel) = stringResource(when (channel) {
    UpdateChannel.Stable -> R.string.update_stable
    UpdateChannel.Preview -> R.string.update_preview
})

@Composable
private fun RowChevron() {
    Icon(
        imageVector = Icons.Outlined.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.outline,
        modifier = Modifier.size(20.dp)
    )
}

@Composable
private fun Footnote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Start,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun UpdateBanner(
    version: String,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsGroupCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                SettingsGroupRow(
                    title = stringResource(R.string.about_update_available, "v$version"),
                    onClick = onClick,
                    trailing = { RowChevron() }
                )
            }
            GlasenseIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.about_update_dismiss),
                onClick = onDismiss,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
