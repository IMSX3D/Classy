package com.imsx3d.classy.ui.screen.mine

import com.imsx3d.classy.ui.classy.ClassySpace
import com.imsx3d.classy.ui.component.LocalNavExtraBottomPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyGroup
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.classy.ClassyRow
import com.imsx3d.classy.ui.classy.ClassyRowIconTreatment
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassyText
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.theme.DefaultUiPalette
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.mineGroupPalette
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.DateUtils

@Composable
fun MineScreen(
    onOpenTables: () -> Unit,
    onOpenCourses: () -> Unit,
    onOpenCurrentWeek: () -> Unit,
    onOpenPeriodTables: () -> Unit = {},
    onImport: () -> Unit = {},
    onExport: () -> Unit = {},
    onOpenDrafts: () -> Unit = {},
    canRefresh: Boolean = false,
    onRefresh: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenReminder: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    updateNoticeVisible: Boolean = false,
) {
    val showCrashNotice = com.imsx3d.classy.diagnostics.diagnosticCrashNoticeVisible()
    val defaultPalette = LocalDefaultUiPalette.current
    val groupPalette = mineGroupPalette()
    ClassyScrollingPage(
        onBack = null,
        containerColor = defaultPalette?.surfaces?.base ?: ClassyTheme.colors.page,
        bottomPadding = maxOf(ClassySpace.page, LocalNavExtraBottomPadding.current),
        title = stringResource(R.string.tab_mine),
        subtitle = if (defaultPalette == null) stringResource(R.string.mine_subtitle) else null,
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)) {
                if (showCrashNotice) com.imsx3d.classy.diagnostics.DiagnosticCrashNoticeSlot()
                MineGroup(stringResource(R.string.mine_schedule_data), groupPalette) {
                    ClassyRow(stringResource(R.string.all_tables), icon = Icons.Outlined.CalendarMonth,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, onClick = onOpenTables)
                    ClassyRow(stringResource(R.string.course_list_title), icon = Icons.Outlined.Class,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, showDivider = true, onClick = onOpenCourses)
                    ClassyRow(stringResource(R.string.mine_period_tables), icon = Icons.Outlined.Schedule,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, showDivider = true, onClick = onOpenPeriodTables)
                    ClassyRow(stringResource(R.string.nav_import_new), icon = Icons.Outlined.FileUpload,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, showDivider = true, onClick = onImport)
                    if (canRefresh) ClassyRow(stringResource(R.string.schedule_refresh_school), icon = Icons.Outlined.Refresh,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, showDivider = true, onClick = onRefresh)
                    ClassyRow(stringResource(R.string.manage_export), icon = Icons.Outlined.Share,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, showDivider = true, onClick = onExport)
                    ClassyRow(stringResource(R.string.import_drafts), icon = Icons.Outlined.Inventory2,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, showDivider = true, onClick = onOpenDrafts)
                }

                MineGroup(stringResource(R.string.mine_group_personal), groupPalette) {
                    ClassyRow(stringResource(R.string.mine_appearance), icon = Icons.Outlined.Palette,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, onClick = onOpenAppearance)
                    ClassyRow(stringResource(R.string.appearance_section_widget), icon = Icons.Outlined.Widgets,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, showDivider = true, onClick = onOpenWidgets)
                    ClassyRow(stringResource(R.string.reminder_title), icon = Icons.Outlined.Notifications,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, showDivider = true, onClick = onOpenReminder)
                }

                MineGroup(stringResource(R.string.mine_general), groupPalette) {
                    ClassyRow(stringResource(R.string.settings_home_title), icon = Icons.Outlined.Tune,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, onClick = onOpenSettings)
                    ClassyRow(stringResource(R.string.guide_title), icon = Icons.AutoMirrored.Outlined.MenuBook,
                        iconTreatment = ClassyRowIconTreatment.Unbacked, showDivider = true, onClick = onOpenGuide)
                    ClassyRow(
                        stringResource(R.string.about_title), icon = Icons.Outlined.Info, showDivider = true, onClick = onOpenAbout,
                        badge = updateNoticeVisible, badgeDescription = stringResource(R.string.mine_update_available),
                        iconTreatment = ClassyRowIconTreatment.Unbacked
                    )
                }
            }
        }
    }
}

@Composable
private fun MineGroup(title: String, palette: DefaultUiPalette?, content: @Composable ColumnScope.() -> Unit) {
    ClassyGroup(
        title = title,
        cardColor = palette?.surfaces?.card ?: ClassyTheme.colors.card,
        cardOutline = palette?.groupOutline,
        rowDividerColor = palette?.divider,
        content = content,
    )
}
