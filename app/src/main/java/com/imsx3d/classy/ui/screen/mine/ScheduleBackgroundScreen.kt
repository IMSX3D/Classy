package com.imsx3d.classy.ui.screen.mine

import com.imsx3d.classy.ui.component.checkedReset
import com.imsx3d.classy.ui.component.SettingsResetFeedback
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.BuildConfig
import com.imsx3d.classy.data.BackgroundAdjustments
import com.imsx3d.classy.data.ScheduleBackgroundStore
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.classy.background.*
import com.imsx3d.classy.ui.classy.glass.*
import com.imsx3d.classy.ui.component.*
import com.imsx3d.classy.ui.screen.schedule.ScheduleScreen
import com.imsx3d.classy.ui.screen.schedule.ViewMode
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val BackgroundDraftSaver = listSaver<BackgroundDraft,Any>(save = { d ->
    val l=d.image.look
    listOf(d.settings.mode.key,d.settings.meshKey,d.settings.style.style.key,d.settings.style.vivid,d.settings.style.seed,
        d.image.blurModel.key,l.visibility,l.blur,l.saturation,l.horizontal,l.vertical,l.zoom,l.brightness,l.contrast,
        l.vignette,l.tintHue,l.tint,l.veil,d.settings.customMesh?.toJson().orEmpty())
},restore = { v ->
    BackgroundDraft(ScheduleBackgroundSettings(BackgroundMode.entries.first { it.key==v[0] },v[1] as String,
        StyleLook(BackgroundStyle.entries.firstOrNull { it.key==v[2] } ?: BackgroundStyle.Memphis,v[3] as Float,v[4] as Int),
            com.imsx3d.classy.ui.classy.mesh.MeshSpec.fromJson(v.getOrNull(18) as? String)),
        ImageBackgroundSettings(BackgroundLook(v[6] as Float,v[7] as Float,v[8] as Float,v[9] as Float,v[10] as Float,
            v[11] as Float,v[12] as Float,v[13] as Float,v[14] as Float,v[15] as Float,v[16] as Float,v[17] as Float),
            ImageBlurModel.entries.first { it.key==v[5] }))
})

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun ScheduleBackgroundScreen(onBack: () -> Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var draft by rememberSaveable(stateSaver=BackgroundDraftSaver) { mutableStateOf(BackgroundDraft(
        ScheduleBackgroundPreferences.read(context),ImageBackgroundPreferences.read(context))) }
    var positionBase by rememberSaveable(stateSaver=BackgroundDraftSaver) { mutableStateOf(draft) }
    var positioning by rememberSaveable { mutableStateOf(false) }
    var panel by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var view by rememberSaveable { mutableStateOf(ViewMode.Cards) }
    val revision by ScheduleBackgroundStore.revision.collectAsState()
    val file=remember(revision) { ScheduleBackgroundStore.file(context).takeIf { it.exists() } }
    val layout=remember { BackgroundLayout() }
    val materialChoice = com.imsx3d.classy.util.AppPrefs.getDockMaterialChoice(context)
    val glass = rememberClassyGlass(
        requested = materialChoice.requested(com.imsx3d.classy.ui.classy.glass.rememberHasScheduleBackground()),
        clarity = com.imsx3d.classy.util.AppPrefs.getDockClarity(context),
        themeTint = com.imsx3d.classy.util.AppPrefs.isDockThemeTint(context),
        frostedFinish = materialChoice.finish(com.imsx3d.classy.util.AppPrefs.getFrostedFinish(context)),
    )
    val panelGlass = rememberClassyGlass(ClassyMaterial.Solid, themeTint=glass.themeTint,
        reducedMotionOverride=glass.reducedMotion)
    fun persist(next: BackgroundDraft = draft) {
        if(ScheduleBackgroundPreferences.read(context)!=next.settings) ScheduleBackgroundPreferences.save(context,next.settings)
        if(ImageBackgroundPreferences.read(context)!=next.image) ImageBackgroundPreferences.save(context,next.image)
    }
    fun changeMode(mode: BackgroundMode) { if(!busy) { draft=draft.copy(settings=draft.settings.copy(mode=mode));persist() } }
    fun leavePosition() { draft=positionBase;positioning=false }
    BackHandler(enabled=busy || positioning) { if(!busy) leavePosition() }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if(uri!=null) scope.launch {
            busy=true;failed=false
            try {
                ScheduleBackgroundStore.import(context,uri)
                draft=draft.copy(settings=draft.settings.copy(mode=BackgroundMode.Image),
                    image=ImageBackgroundPreferences.read(context).copy(look=draft.image.look.copy(horizontal=.5f,vertical=.5f,zoom=1f)))
                persist()
            } catch(cancel:kotlinx.coroutines.CancellationException) { throw cancel }
            catch(_:Exception) { failed=true }
            finally { busy=false }
        }
    }
    CompositionLocalProvider(LocalClassyGlass provides glass,
        LocalContentColor provides ClassyTheme.colors.contentPrimary) {
    BoxWithConstraints(Modifier.fillMaxSize().background(ClassyTheme.colors.page).windowInsetsPadding(WindowInsets.safeDrawing)
        .testTag("background-editor")) {
        val height=maxHeight
        val availableHeightPx=with(LocalDensity.current) { height.toPx() }
        val panelHeightPx=remember { mutableIntStateOf(0) }
        Column(Modifier.fillMaxSize()) {
            ClassyCenteredHeader(Modifier.fillMaxWidth().height(classyEditorToolbarHeight()).padding(horizontal = 8.dp),
                leading = { ClassyNavigationBack({ if (positioning) leavePosition() else onBack() }, enabled = !busy) },
                trailing = {
                    ClassyHeaderIconButton(Icons.Outlined.Tune, stringResource(R.string.bg_panel),
                        enabled = !positioning && !busy, onClick = { panel = !panel })
                }) {
                Text(stringResource(R.string.background_title), style = ClassyType.title,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            CompositionLocalProvider(LocalBackgroundDraft provides draft,LocalBackgroundLayout provides layout,
                LocalNavExtraBottomPadding provides 96.dp,LocalNavStartPadding provides 0.dp,LocalNavEndPadding provides 0.dp) {
                Box(Modifier.fillMaxSize()) {
                    ScheduleScreen(viewMode=view,onViewModeChange={ view=it })
                    if(panel && !positioning) Box(Modifier.matchParentSize().drawBehind {
                        val expansion=((panelHeightPx.intValue/availableHeightPx-.4f)/.3f).coerceIn(0f,1f)
                        if(expansion>0f) drawRect(Color.Black.copy(alpha=.12f*expansion))
                    })
                    if(positioning) {
                        ScheduleBackground { }
                        val current by rememberUpdatedState(draft)
                        val options=remember(file) { BitmapFactory.Options().apply {
                            inJustDecodeBounds=true;file?.let { BitmapFactory.decodeFile(it.absolutePath,this) }
                        } }
                        Box(Modifier.matchParentSize().testTag("background-position").pointerInput(file) {
                            detectTransformGestures { _,pan,zoom,_ ->
                                if(options.outWidth>0 && options.outHeight>0) {
                                    var look=current.image.look.copy(zoom=(current.image.look.zoom*zoom).coerceIn(1f,3f))
                                    val crop=BackgroundLookMath.cropRect(options.outWidth,options.outHeight,size.width.toFloat(),size.height.toFloat(),look)
                                    val scale=size.width/crop[2]
                                    val excessW=options.outWidth-crop[2];val excessH=options.outHeight-crop[3]
                                    if(excessW>1f) look=look.copy(horizontal=(look.horizontal-pan.x/scale/excessW).coerceIn(0f,1f))
                                    if(excessH>1f) look=look.copy(vertical=(look.vertical-pan.y/scale/excessH).coerceIn(0f,1f))
                                    draft=current.copy(image=current.image.copy(look=look))
                                }
                            }
                        })
                    }
                }
            }
        }
        if(panel && !positioning) CompositionLocalProvider(LocalClassyGlass provides panelGlass) {
        ClassyDetentPanel(height,
            Modifier.align(Alignment.BottomCenter).padding(12.dp).widthIn(max=560.dp).fillMaxWidth()
                .onSizeChanged { panelHeightPx.intValue=it.height }.testTag("background-panel"),
            handleDescription=stringResource(R.string.bg_panel),handleClickLabel=stringResource(R.string.bg_panel_height)) {
            SegmentedSwitcher(options=BackgroundMode.entries.map { it to stringArrayResource(R.array.bg_modes)[it.ordinal] },
                selected=draft.settings.mode,onSelect=::changeMode,modifier=Modifier.fillMaxWidth())
            val raster=layout.raster
            val key=layout.rasterKey
            if(raster==null) Text(stringResource(R.string.bg_measuring),style=ClassyType.footnote)
            else {
                if(BuildConfig.DEBUG) raster.readings.forEach { r ->
                    Text(stringResource(R.string.bg_contrast,
                        stringResource(if(r.region=="axis") R.string.bg_axis else R.string.bg_header),r.primary,r.secondary),
                        style=ClassyType.footnote,color=if(r.ok) ClassyTheme.colors.contentPrimary else MaterialTheme.colorScheme.error)
                }
                Text(stringResource(if(raster.readings.all { it.ok }) R.string.bg_readable else R.string.bg_low_contrast),
                    style=ClassyType.footnote)
                if(draft.settings.mode==BackgroundMode.Image && raster.readings.any { !it.ok }) {
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        ClassyButton(stringResource(R.string.bg_fix_veil),{
                            draft=draft.copy(image=draft.image.copy(look=draft.image.look.copy(veil=raster.requiredVeil)))
                            persist()
                        },enabled=!busy,style=ClassyButtonStyle.Secondary)
                        ClassyButton(stringResource(R.string.bg_fix_visibility),{
                            if(key!=null) scope.launch {
                                busy=true
                                try {
                                    val visibility=BackgroundRasterCache.maxPassingVisibility(key)
                                    draft=draft.copy(image=draft.image.copy(look=draft.image.look.copy(visibility=visibility,veil=0f)))
                                    persist()
                                } finally { busy=false }
                            }
                        },enabled=!busy,style=ClassyButtonStyle.Secondary)
                    }
                }
            }
            if(failed) Text(stringResource(R.string.background_failed),color=MaterialTheme.colorScheme.error,style=ClassyType.footnote)
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            when(draft.settings.mode) {
                BackgroundMode.None -> Text(stringResource(R.string.bg_none_hint),style=ClassyType.callout)
                BackgroundMode.Mesh -> {
                    BackgroundChoices(stringArrayResource(R.array.bg_mesh_names).toList(),
                        if(draft.settings.customMesh!=null) -1 else ScheduleBackgroundSettings.MeshKeys.indexOf(draft.settings.meshKey),!busy) { index ->
                        draft=draft.copy(settings=draft.settings.copy(meshKey=ScheduleBackgroundSettings.MeshKeys[index],customMesh=null));persist()
                    }
                    MeshBackgroundControls(draft.settings,!busy,{ next -> draft=draft.copy(settings=next) },{ persist() }) {
                        val preset = draft.settings.copy(customMesh = null)
                        val result = checkedReset(
                            read = { ScheduleBackgroundPreferences.read(context) },
                            write = { ScheduleBackgroundPreferences.save(context, preset) },
                            accepted = { it == preset },
                        )
                        if (SettingsResetFeedback.show(context, result)) draft = draft.copy(settings = preset)
                    }
                }
                BackgroundMode.Style -> {
                    BackgroundChoices(stringArrayResource(R.array.bg_style_names).toList(),draft.settings.style.style.ordinal,!busy) { index ->
                        draft=draft.copy(settings=draft.settings.copy(style=draft.settings.style.copy(style=BackgroundStyle.entries[index])));persist()
                    }
                    SettingsSliderRow(stringResource(R.string.bg_vivid),"${(draft.settings.style.vivid*100).roundToInt()}%",
                        draft.settings.style.vivid,{ draft=draft.copy(settings=draft.settings.copy(style=draft.settings.style.copy(vivid=it))) },
                        0f..1f,onValueChangeFinished={ persist() },enabled=!busy)
                    SegmentedSwitcher(options=(1..3).map { it to stringResource(R.string.bg_composition,it) },selected=draft.settings.style.seed,
                        onSelect={ if(!busy) { draft=draft.copy(settings=draft.settings.copy(style=draft.settings.style.copy(seed=it)));persist() } },
                        modifier=Modifier.fillMaxWidth())
                }
                BackgroundMode.Image -> {
                    ClassyButton(stringResource(if(file==null) R.string.background_choose else R.string.background_change),
                        { picker.launch("image/*") },enabled=!busy)
                    if(file!=null) {
                        ClassyButton(stringResource(R.string.bg_position),{ positionBase=draft;positioning=true },
                            style=ClassyButtonStyle.Secondary,enabled=!busy)
                        ImageBackgroundControls(draft.image,{ draft=draft.copy(image=it) },{ persist() },!busy) {
                            val defaults = ImageBackgroundSettings()
                            val result = checkedReset(
                                read = { ImageBackgroundPreferences.read(context) },
                                write = { ImageBackgroundPreferences.save(context, defaults) },
                                accepted = { it == defaults },
                            )
                            if (SettingsResetFeedback.show(context, result)) draft = draft.copy(image = defaults)
                        }
                        ClassyButton(stringResource(R.string.background_remove),{
                            scope.launch {
                                busy=true
                                try { ScheduleBackgroundStore.clear(context);draft=draft.copy(settings=draft.settings.copy(mode=BackgroundMode.None));persist() }
                                finally { busy=false }
                            }
                        },style=ClassyButtonStyle.Destructive,enabled=!busy)
                    }
                }
            }
        }
        }
        if(positioning) Row(Modifier.align(Alignment.BottomCenter).padding(16.dp),
            horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(stringResource(R.string.bg_position_hint),Modifier.weight(1f).background(ClassyTheme.colors.card).padding(12.dp),style=ClassyType.callout)
            ClassyButton(stringResource(R.string.bg_done),{ persist();positioning=false })
        }
    }
    }
}

@Composable
private fun BackgroundChoices(labels:List<String>,selected:Int,enabled:Boolean,onSelect:(Int)->Unit) {
    SegmentedSwitcher(labels.mapIndexed { index, label -> index to label }, selected, onSelect,
        Modifier.fillMaxWidth(), enabled = enabled)
}

@Composable
internal fun ImageBackgroundControls(value:ImageBackgroundSettings,onChange:(ImageBackgroundSettings)->Unit,
    onFinished:()->Unit,enabled:Boolean=true,
    onResetImage: () -> Unit = {
        onChange(ImageBackgroundSettings())
        onFinished()
    }) {
    val look=value.look
    BackgroundAdjustmentControls(BackgroundAdjustments(look.visibility,look.blur,look.saturation,look.horizontal,look.vertical),{ next ->
        onChange(value.copy(look=look.copy(visibility=next.visibility,blur=next.softness,saturation=next.saturation,
            horizontal=next.horizontal,vertical=next.vertical)))
    },onFinished,onResetImage,{ onChange(value.withBlur(it)) },enabled)
    val values=listOf(Triple(R.string.bg_brightness,look.brightness,-.4f.. .4f),Triple(R.string.bg_contrast_amount,look.contrast,.5f..1.5f),
        Triple(R.string.bg_vignette,look.vignette,0f..1f),Triple(R.string.bg_tint,look.tint,0f..1f),
        Triple(R.string.bg_hue,look.tintHue,0f..360f),Triple(R.string.bg_zoom,look.zoom,1f..3f))
    values.forEachIndexed { index,(label,current,range) ->
        SettingsSliderRow(stringResource(label),"%.2f".format(current),current,{ next ->
            val l=when(index) { 0->look.copy(brightness=next);1->look.copy(contrast=next);2->look.copy(vignette=next)
                3->look.copy(tint=next);4->look.copy(tintHue=next);else->look.copy(zoom=next) }
            onChange(value.copy(look=l))
        },range,onValueChangeFinished=onFinished,enabled=enabled)
    }
}
