package com.imsx3d.classy.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyAnchoredMenu
import com.imsx3d.classy.ui.classy.ClassyGlassButton
import com.imsx3d.classy.ui.classy.ClassyMenuAction
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassyTabBarLayout
import com.imsx3d.classy.ui.classy.ClassyTabBarSpec
import com.imsx3d.classy.ui.classy.CompactNavigationGeometry
import com.imsx3d.classy.ui.classy.NavigationControlButton
import com.imsx3d.classy.ui.classy.compactNavigationRim
import com.imsx3d.classy.ui.classy.glass.ClassyGlassState
import com.imsx3d.classy.ui.classy.glass.ClassyMaterial
import com.imsx3d.classy.ui.classy.glass.CompactLiquidNavigationPolicy
import com.imsx3d.classy.ui.classy.glass.CompactLiquidPhotoCapture
import com.imsx3d.classy.ui.classy.glass.LocalCompactPhotoFrame
import com.imsx3d.classy.ui.classy.glass.CompactPhotoAppearance
import com.imsx3d.classy.ui.classy.glass.GlassForegroundPolicy
import com.imsx3d.classy.ui.classy.glass.GlassThickness
import com.imsx3d.classy.ui.classy.glass.LocalClassyCompactShadow
import com.imsx3d.classy.ui.classy.glass.LocalClassyShadowEnabled
import com.imsx3d.classy.ui.classy.glass.classyGlass
import com.imsx3d.classy.ui.classy.glass.classyGlassSurfaceColor
import com.imsx3d.classy.ui.classy.glass.glassContentColors
import com.imsx3d.classy.ui.classy.glass.navigationCapsuleLens
import com.imsx3d.classy.ui.classy.glass.rememberGlassLuminance
import com.imsx3d.classy.ui.theme.DefaultUiPalette
import com.kyant.backdrop.Backdrop

@Composable
internal fun MainAddMenu(
    canRefresh: Boolean,
    onAddCourse: () -> Unit,
    onImport: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    staticPhoto: com.imsx3d.classy.ui.component.ScheduleChromeState.StaticHeaderSource? = null,
    neutralBackdrop: Backdrop? = null,
    photoSelected: Boolean = true,
    lightPalette: DefaultUiPalette? = null,
    suppressCastShadow: Boolean = false,
    compactGlass: ClassyGlassState? = null,
    compactPhoto: CompactLiquidPhotoCapture? = null,
    compactLiquidTint: Float = CompactLiquidNavigationPolicy.DEFAULT_TINT,
    compactLiquidNoLens: Boolean = false,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.size(if (compactGlass != null) com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.shellHeightWithAction
            else ClassyTabBarSpec.actionTarget), contentAlignment = Alignment.Center) {
            val icon = if (expanded) com.imsx3d.classy.ui.classy.ClassyFacadeIcons.add.filled
                else com.imsx3d.classy.ui.classy.ClassyFacadeIcons.add.outline
            val description = stringResource(R.string.nav_add)
            if (compactGlass != null) {
                CompactAddButton(
                    icon, description, compactGlass, compactPhoto, compactLiquidTint, compactLiquidNoLens,
                    lightPalette, expanded, onClick = { expanded = true },
                )
            } else if (staticPhoto == null && lightPalette != null) {
                NavigationControlButton(icon, description, diameter = 44.dp, iconSize = 22.dp,
                    fill = if (expanded) lightPalette.navigationControlActive else lightPalette.navigationControlSurface,
                    outline = lightPalette.navigationControlOutline, ink = lightPalette.text,
                    onClick = { expanded = true })
            } else if (staticPhoto == null || neutralBackdrop == null) {
                val castShadow = com.imsx3d.classy.ui.classy.glass.LocalClassyShadowEnabled
                CompositionLocalProvider(castShadow provides (castShadow.current && !suppressCastShadow)) {
                    ClassyGlassButton(icon, description, { expanded = true }, separateTouchTarget = true)
                }
            } else {
                val opacity = androidx.compose.animation.core.animateFloatAsState(
                    if (photoSelected) 1f else 0f,
                    androidx.compose.material3.MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "Navigation action source")
                val neutralEpoch = remember(com.imsx3d.classy.ui.classy.ClassyTheme.colors.page) { Any() }
                listOf(true, false).forEach { photo -> key(photo) {
                    val active = photo == photoSelected
                    Box(Modifier.zIndex(if (active) 1f else 0f).graphicsLayer {
                        alpha = if (photo) opacity.value else 1f - opacity.value
                    }.then(if (active) Modifier else Modifier.clearAndSetSemantics { })) {
                        CompositionLocalProvider(
                            com.imsx3d.classy.ui.classy.glass.LocalClassyBackdropOverride provides
                                if (photo) staticPhoto.backdrop else neutralBackdrop,
                            com.imsx3d.classy.ui.classy.glass.LocalGlassLuminanceSource provides
                                if (photo) staticPhoto.epoch else neutralEpoch,
                        ) { ClassyGlassButton(icon, description, { expanded = true }, separateTouchTarget = true) }
                    }
                } }
            }
            ClassyAnchoredMenu(expanded, onDismissRequest = { expanded = false }) {
                ClassyMenuAction(
                    stringResource(R.string.schedule_add_course), icon = Icons.Outlined.Add,
                    onClick = { expanded = false; onAddCourse() },
                )
                ClassyMenuAction(
                    stringResource(R.string.nav_import_new), icon = Icons.Outlined.FileUpload,
                    onClick = { expanded = false; onImport() },
                )
                if (canRefresh) ClassyMenuAction(
                    stringResource(R.string.schedule_refresh_school), icon = Icons.Outlined.Refresh,
                    onClick = { expanded = false; onRefresh() },
                )
            }
        }
    }
}

internal val LocalCompactActionPlacement = androidx.compose.runtime.staticCompositionLocalOf<com.imsx3d.classy.ui.classy.ClassyTabBarState?> { null }

@Composable
private fun CompactAddButton(
    icon: ImageVector,
    description: String,
    glass: ClassyGlassState,
    capture: CompactLiquidPhotoCapture?,
    tint: Float,
    noLens: Boolean,
    lightPalette: DefaultUiPalette?,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    if (glass.material == ClassyMaterial.Frosted) {
        val luminance = rememberGlassLuminance(glass, GlassThickness.Small)
        val foreground = glassContentColors(luminance, glass)
        val paletteFill = if (expanded) lightPalette?.navigationControlActive else lightPalette?.navigationControlSurface
        val surface = if (paletteFill == null) Modifier.classyGlass(
            ClassyShapes.capsule, GlassThickness.Small, glass, luminance = luminance,
        ) else Modifier
        NavigationControlButton(
            icon, description, diameter = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.shellHeightWithAction, iconSize = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.iconSize,
            fill = paletteFill ?: Color.Transparent, outline = lightPalette?.navigationControlOutline,
            ink = lightPalette?.text ?: foreground.contentPrimary, onClick = onClick, surfaceModifier = surface,
        )
        return
    }
    var circleBounds by remember { mutableStateOf<Rect?>(null) }
    val liquid = ClassyTabBarLayout.usesCompactLiquid(true, glass.requested, glass.material)
    val placement = LocalCompactActionPlacement.current
    val photo = capture.takeIf { liquid }
    val guard = with(LocalDensity.current) { 8.dp.toPx() }
    val photoFrameProvider = LocalCompactPhotoFrame.current
    val photoFrame = if (photo != null && photoFrameProvider != null) circleBounds?.let(photoFrameProvider) else null
    val backdrop = if (photoFrameProvider != null) photoFrame?.backdrop
        else if (photo != null) circleBounds?.let { photo.backdropFor(it, guard) } else null
    val source = if (photoFrameProvider != null) photoFrame?.surfaces else photo?.sourceSurfaces()
    val spec = glass.spec(GlassThickness.Medium)
    val brightPhoto = photoFrame?.bright == true
    val appearance = remember(spec, tint, source, brightPhoto) {
        if (brightPhoto) CompactPhotoAppearance.resolveBright(spec, tint, source)
        else CompactPhotoAppearance.resolve(spec, tint, source)
    }
    val liveAppearance = appearance.takeIf { backdrop != null }
    val transfer = remember(liveAppearance) { liveAppearance?.shellTransfer() }
    val reference = if (photoFrameProvider == null && transfer == null && photo != null)
        circleBounds?.let(photo::referenceFor) else null
    val carrier = remember(appearance, reference, transfer) { if (transfer == null) appearance?.opaqueCarrier(reference) else null }
    val ink = liveAppearance?.idleInk ?: carrier?.idleInk
    val solidFill = ((if (expanded) lightPalette?.navigationControlActive else lightPalette?.navigationControlSurface)
        ?: classyGlassSurfaceColor(glass)).copy(alpha = 1f)
    CompositionLocalProvider(LocalClassyShadowEnabled provides false, LocalClassyCompactShadow provides false) {
        val optics = if (backdrop != null && transfer != null) Modifier.classyGlass(
            ClassyShapes.capsule, GlassThickness.Medium, glass,
            backdrop = backdrop,
            spec = transfer.spec,
            refractionEffect = {
                if (!noLens) {
                    val strength = ClassyTabBarLayout.compactRefraction(0f)
                    navigationCapsuleLens(Rect(Offset.Zero, size), transfer.spec.refractionHeight.toPx() * strength,
                        transfer.spec.refractionAmount.toPx() * strength, transfer.spec.depthEffect)
                }
                transfer.applyTo(this)
            },
        ) else Modifier
        NavigationControlButton(
            icon, description, diameter = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.shellHeightWithAction, iconSize = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.iconSize,
            fill = if (transfer != null) Color.Transparent else carrier?.fill ?: solidFill,
            outline = null,
            ink = ink ?: GlassForegroundPolicy.primary(solidFill),
            onClick = onClick,
            surfaceModifier = (if (photo != null || placement != null) Modifier.onGloballyPositioned {
                if (photo != null) circleBounds = it.boundsInRoot()
                placement?.compactActionCoordinates = it
            }
                else Modifier).then(optics).then(if (liquid && !glass.highContrast) {
                    Modifier.compactNavigationRim(glass.dark)
                } else Modifier),
        )
    }
}
