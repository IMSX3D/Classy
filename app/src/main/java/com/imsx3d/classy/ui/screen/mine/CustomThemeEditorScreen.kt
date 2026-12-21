package com.imsx3d.classy.ui.screen.mine

import com.imsx3d.classy.ui.classy.ClassyShapes
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.core.graphics.toColorInt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.CustomTheme
import com.imsx3d.classy.ui.component.ColorPickerDialog
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.theme.CustomSchemeDeriver
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import kotlin.random.Random
import com.imsx3d.classy.ui.theme.primaryFilledButtonColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomThemeEditorScreen(
    editing: CustomTheme?,
    nextThemeNumber: Int,
    onBack: () -> Unit,
    onSaved: (CustomTheme) -> Unit,
    onDeleted: (String) -> Unit,
    onDeletionClosed: () -> Unit = {},
    isSelectedTheme: Boolean = false
) {
    val colors = MaterialTheme.colorScheme



    val defaultName = stringResource(R.string.theme_custom_default_name, nextThemeNumber)
    var draft by rememberSaveable(editing?.id, stateSaver = CustomThemeDraftSaver) {
        mutableStateOf(
            editing ?: CustomTheme(
                id = "",
                name = defaultName,
                primary = "#7C4DFF",
                secondary = "#546E7A",
                tertiary = "#EF6C00",
                surfaceHue = 265.0,
                surfaceChroma = 8.0,
                createdAt = System.currentTimeMillis() / 1000
            )
        )
    }

    val initialDraft = rememberSaveable(editing?.id, saver = CustomThemeDraftSaver) { draft }
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    val requestBack = { if (draft != initialDraft) showDiscard = true else onBack() }
    BackHandler { requestBack() }
    if (showDiscard) com.imsx3d.classy.ui.component.DiscardChangesDialog(
        onKeepEditing = { showDiscard = false },
        onDiscard = { showDiscard = false; onBack() }
    )

    var pickingRole by rememberSaveable { mutableStateOf<String?>(null) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var manualExpanded by rememberSaveable { mutableStateOf(false) }

    ClassyScrollingPage(
        title = stringResource(if (editing == null) R.string.theme_new else R.string.theme_custom_edit),
        onBack = requestBack,
        containerColor = colors.background.copy(alpha = 1f),
        verticalSpacing = 12.dp
    ) {
        item {
            TextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it) },
                label = { Text(stringResource(R.string.theme_custom_name_label)) },
                colors = SleepyTheme.fieldColors(),
                shape = SleepyTheme.fieldShape,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Text(
                stringResource(R.string.theme_editor_preview),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurface
            )
            Spacer(Modifier.height(8.dp))
            DraftPreview(draft)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionEntry(
                    icon = { Icon(Icons.Outlined.AutoAwesome, null, tint = colors.primary, modifier = Modifier.size(24.dp)) },
                    title = stringResource(R.string.theme_editor_random),
                    desc = stringResource(R.string.theme_editor_random_desc),
                    onClick = { draft = randomDraft(draft) }
                )
                ActionEntry(
                    icon = { Icon(Icons.Outlined.Palette, null, tint = colors.primary, modifier = Modifier.size(24.dp)) },
                    title = stringResource(R.string.theme_editor_from_seed),
                    desc = stringResource(R.string.theme_editor_from_seed_desc),
                    onClick = { pickingRole = ROLE_SEED_PRIMARY }
                )
                ActionEntry(
                    icon = { Icon(Icons.Outlined.Tune, null, tint = colors.primary, modifier = Modifier.size(24.dp)) },
                    title = stringResource(R.string.theme_editor_manual),
                    desc = stringResource(R.string.theme_editor_manual_desc),
                    onClick = { manualExpanded = !manualExpanded }
                )
            }
        }

        if (manualExpanded) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RoleRow(
                        title = stringResource(R.string.theme_role_primary),
                        desc = stringResource(R.string.theme_role_primary_desc),
                        swatchHex = draft.primary,
                        onClick = { pickingRole = ROLE_PRIMARY }
                    )
                    RoleRow(
                        title = stringResource(R.string.theme_role_secondary),
                        desc = stringResource(R.string.theme_role_secondary_desc),
                        swatchHex = draft.secondary,
                        onClick = { pickingRole = ROLE_SECONDARY }
                    )
                    RoleRow(
                        title = stringResource(R.string.theme_role_tertiary),
                        desc = stringResource(R.string.theme_role_tertiary_desc),
                        swatchHex = draft.tertiary,
                        onClick = { pickingRole = ROLE_TERTIARY }
                    )
                    RoleRow(
                        title = stringResource(R.string.theme_role_surface),
                        desc = stringResource(R.string.theme_role_surface_desc),
                        swatchHex = surfacePreviewHex(draft.surfaceHue, draft.surfaceChroma),
                        onClick = { pickingRole = ROLE_SURFACE }
                    )
                }
            }
        }

        item {
            Button(
                onClick = {
                    val id = draft.id.ifBlank { java.util.UUID.randomUUID().toString() }
                    onSaved(draft.copy(id = id))
                },
                colors = primaryFilledButtonColors(),
                shape = SleepyTheme.Buttons.shape,
                modifier = Modifier.fillMaxWidth().height(SleepyTheme.Buttons.ctaHeight)
            ) {
                Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium)
            }
        }

        if (editing != null) {
            item {
                Button(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.errorContainer,
                        contentColor = colors.onErrorContainer
                    ),
                    shape = SleepyTheme.Buttons.shape,
                    modifier = Modifier.fillMaxWidth().height(SleepyTheme.Buttons.regularHeight)
                ) {
                    Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.delete))
                }
            }
        }
    }

    pickingRole?.let { role ->
        BackHandler { pickingRole = null }
        ColorPickerDialog(
            initialHex = when (role) {
                ROLE_PRIMARY -> draft.primary
                ROLE_SECONDARY -> draft.secondary
                ROLE_TERTIARY -> draft.tertiary
                ROLE_SURFACE -> surfacePreviewHex(draft.surfaceHue, draft.surfaceChroma)
                else -> draft.primary
            },
            onConfirm = { hex ->
                val (hr, gr, br) = Triple(parseHexChannel(hex, 0), parseHexChannel(hex, 2), parseHexChannel(hex, 4))
                val hsv = CustomSchemeDeriver.rgbToHsv(hr, gr, br)
                val seedHue = CustomSchemeDeriver.normalizeHue(hsv.first.toDouble()).toDouble()
                draft = when (role) {
                    ROLE_PRIMARY -> draft.copy(primary = hex)
                    ROLE_SECONDARY -> draft.copy(secondary = hex)
                    ROLE_TERTIARY -> draft.copy(tertiary = hex)
                    ROLE_SURFACE -> draft.copy(
                        surfaceHue = seedHue,
                        surfaceChroma = draft.surfaceChroma.coerceIn(4.0, 12.0)
                    )
                    ROLE_SEED_PRIMARY -> draft.copy(
                        primary = hex,
                        secondary = hexAtHue(seedHue + 40.0, 0.45, 0.45),
                        tertiary = hexAtHue(seedHue - 40.0, 0.55, 0.50),
                        surfaceHue = seedHue,
                        surfaceChroma = 8.0
                    )
                    else -> draft
                }
                pickingRole = null
            },
            onDismiss = { pickingRole = null }
        )
    }

    if (showDeleteConfirm) {
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.theme_editor_delete_confirm),
            body = if (isSelectedTheme) stringResource(R.string.theme_editor_delete_confirm_body) else null,
            destructive = true,
            confirmLabel = stringResource(R.string.delete),
            onConfirm = { editing?.let { onDeleted(it.id) } },
            onClosed = { showDeleteConfirm = false },
            onClosedWithReason = { if (it == com.imsx3d.classy.ui.classy.ClassyDialogCloseReason.Confirm) onDeletionClosed() })
    }
}

private const val ROLE_SEED_PRIMARY = "seed_primary"
private const val ROLE_PRIMARY = "primary"
private const val ROLE_SECONDARY = "secondary"
private const val ROLE_TERTIARY = "tertiary"
private const val ROLE_SURFACE = "surface"


@Composable
private fun ActionEntry(
    icon: @Composable () -> Unit,
    title: String,
    desc: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().clip(SleepyTheme.shapes.large).noRippleClickable(onClick),
        color = colors.surfaceContainer, shape = SleepyTheme.shapes.large
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { icon() }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RoleRow(title: String, desc: String, swatchHex: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val swatch = remember(swatchHex) {
        runCatching { Color(swatchHex.toColorInt()) }
            .getOrDefault(colors.surfaceVariant)
    }
    Row(
        modifier = Modifier.fillMaxWidth().clip(SleepyTheme.shapes.medium)
            .background(colors.surfaceContainer).noRippleClickable(onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(32.dp).clip(ClassyShapes.capsule).background(swatch))
    }
}

@Composable
private fun DraftPreview(draft: CustomTheme) {
    val pageColors = MaterialTheme.colorScheme
    val isDark = pageColors.background.red < 0.5f
    val scheme = remember(draft, isDark) { CustomSchemeDeriver.derive(draft, isDark) }

    Column(
        modifier = Modifier.fillMaxWidth().clip(SleepyTheme.shapes.large).background(scheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(scheme.surfaceContainer).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(10.dp).clip(ClassyShapes.capsule).background(scheme.primary))
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.theme_editor_preview),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurface
            )
        }
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.clip(ClassyShapes.capsule).background(scheme.primary).padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    stringResource(R.string.schedule_week_prefix, 8),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onPrimary
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth().clip(SleepyTheme.shapes.medium).background(scheme.secondaryContainer).padding(10.dp)
            ) {
                Text(
                    stringResource(R.string.theme_editor_preview_card_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSecondaryContainer
                )
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier.alignByBaseline().clip(ClassyShapes.capsule).background(scheme.tertiary).padding(horizontal = 8.dp, vertical = 1.dp)
                    ) {
                        Text(
                            "1-2",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onTertiary
                        )
                    }
                    Text(
                        stringResource(R.string.theme_editor_preview_card_room),
                        modifier = Modifier.alignByBaseline(),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}


private fun randomDraft(current: CustomTheme): CustomTheme {
    val r = Random.Default
    val pHue = r.nextFloat() * 360f
    val sHue = r.nextFloat() * 360f
    val tHue = r.nextFloat() * 360f
    return current.copy(
        primary = hexAtHue(pHue.toDouble(), 0.70, 0.55),
        secondary = hexAtHue(sHue.toDouble(), 0.40, 0.50),
        tertiary = hexAtHue(tHue.toDouble(), 0.50, 0.55),
        surfaceHue = (r.nextFloat() * 360f).toDouble(),
        surfaceChroma = 4.0 + r.nextDouble() * 8.0
    )
}

private fun surfacePreviewHex(hue: Double, chroma: Double): String =
    hexAtHue(hue, chroma.coerceIn(0.0, 48.0) / 100.0, 0.92)

private fun hexAtHue(hue: Double, saturation: Double, value: Double): String {
    val c = CustomSchemeDeriver.hsvToColor(hue.toFloat(), saturation.toFloat(), value.toFloat())
    return String.format("#%02X%02X%02X", (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
}

private fun parseHexChannel(hex: String, index: Int): Float {
    val body = hex.removePrefix("#")
    return if (body.length >= index + 2) {
        body.substring(index, index + 2).toIntOrNull(16)?.toFloat() ?: 0f
    } else 0f
}
