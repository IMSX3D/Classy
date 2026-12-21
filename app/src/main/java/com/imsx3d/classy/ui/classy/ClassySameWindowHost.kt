package com.imsx3d.classy.ui.classy

import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.FrameLayout
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.ViewGroupCompat
import java.lang.ref.WeakReference
import java.util.UUID
import java.util.WeakHashMap
import kotlinx.coroutines.CancellationException

private fun Context.modalActivity(): Activity? = generateSequence(this) {
    (it as? ContextWrapper)?.baseContext?.takeUnless { base -> base === it }
}.filterIsInstance<Activity>().firstOrNull()

@Composable
internal fun ClassySameWindowLayer(
    active: Boolean,
    onDismiss: () -> Unit,
    prewarm: Boolean = false,
    prepareContent: Boolean = false,
    content: @Composable () -> Unit
) {
    val source = LocalView.current
    val context = LocalContext.current
    val parent = rememberCompositionContext()
    val root = remember(source) {
        val window = generateSequence(source as View?) { it.parent as? View }
            .filterIsInstance<DialogWindowProvider>().firstOrNull()?.window
        val decor = window?.decorView ?: source.rootView
        decor.findViewById<ViewGroup>(android.R.id.content) ?: (decor as ViewGroup)
    }
    val host = remember(root) { SameWindowModalHost.forRoot(root) }
    val id = rememberSaveable { UUID.randomUUID().toString() }
    val savedContent = rememberSaveableStateHolder()
    val latestContent = rememberUpdatedState(content)
    val latestDismiss = remember { mutableStateOf(onDismiss, referentialEqualityPolicy()) }
    latestDismiss.value = onDismiss
    val latestActive = rememberUpdatedState(active)
    val latestPrepared = rememberUpdatedState(prepareContent)
    val view = remember(context, parent, id) {
        ComposeView(context).apply {
            setTag(androidx.compose.ui.R.id.compose_view_saveable_id_tag, "classy-modal-$id")
            setParentCompositionContext(parent)
            isFocusableInTouchMode = true
            clipChildren = false
            elevation = 8f * resources.displayMetrics.density
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    outline.setRect(0, 0, view.width, view.height)
                    outline.alpha = 0f
                }
            }
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        }
    }
    var attached by remember { mutableStateOf(prewarm || active) }
    if (active) attached = true
    if (!attached) return
    DisposableEffect(host, view) {
        host.attach(view)
        host.prepare(view, latestPrepared.value)
        view.setContent {
            if (latestActive.value || latestPrepared.value) {
                PredictiveBackHandler(enabled = latestActive.value && (host.top === view || host.top == null)) { events ->
                    try {
                        events.collect { }
                        latestDismiss.value()
                    } catch (_: CancellationException) { }
                }
                savedContent.SaveableStateProvider(id) {
                    val drawn = remember(latestActive.value) { booleanArrayOf(false) }
                    Box(Modifier.fillMaxSize().drawWithContent {
                        if (drawn[0]) drawContent() else {
                            android.os.Trace.beginSection("Classy/modal/firstDraw")
                            try { drawContent() } finally { drawn[0] = true; android.os.Trace.endSection() }
                        }
                    }) { latestContent.value() }
                }
            }
            SideEffect {
                host.prepare(view, latestPrepared.value)
                host.show(view, latestActive.value)
            }
        }
        view.createComposition()
        onDispose { host.detach(view); view.disposeComposition() }
    }
    LaunchedEffect(active, prepareContent) { if (!active && !prepareContent) savedContent.removeState(id) }
}

internal class SameWindowModalHost private constructor(private val root: ViewGroup) {
    private val container = FrameLayout(root.context).apply {
        layoutParams = ViewGroup.LayoutParams(-1, -1)
        clipChildren = false
        clipToPadding = false
        visibility = View.GONE
        outlineProvider = null
    }
    private val layers = mutableListOf<ComposeView>()
    private val prepared = mutableSetOf<ComposeView>()
    private val backgroundFocusPolicies = mutableMapOf<ViewGroup, Int>()
    var top by mutableStateOf<ComposeView?>(null); private set

    fun attach(view: ComposeView) {
        if (android.os.Build.VERSION.SDK_INT < 30) ViewGroupCompat.installCompatInsetsDispatch(root)
        if (container.parent == null) root.addView(container)
        container.elevation = (0 until root.childCount).map { root.getChildAt(it) }
            .filter { it !== container }.maxOfOrNull { it.elevation } ?: 0f
        container.bringToFront()
        view.visibility = View.GONE
        container.addView(view)
    }

    fun prepare(view: ComposeView, enabled: Boolean) {
        if (enabled) prepared.add(view) else prepared.remove(view)
        if (view !in layers) view.visibility = if (enabled) View.INVISIBLE else View.GONE
        if (top == null) container.visibility = if (prepared.isEmpty()) View.GONE else View.INVISIBLE
    }

    fun show(view: ComposeView, visible: Boolean) {
        if (visible == layers.contains(view)) return
        if (visible) {
            layers.add(view)
            view.visibility = View.VISIBLE
            view.bringToFront()
        } else {
            layers.remove(view)
        }
        top = layers.lastOrNull()
        if (visible) container.visibility = View.VISIBLE
        updateBackgroundFocusPolicy()
        if (visible) ViewCompat.requestApplyInsets(view)
        if (!visible) {
            view.visibility = if (view in prepared) View.INVISIBLE else View.GONE
            container.visibility = if (top != null) View.VISIBLE else if (prepared.isEmpty()) View.GONE else View.INVISIBLE
        }
    }

    private fun updateBackgroundFocusPolicy() {
        backgroundFocusPolicies.forEach { (view, policy) ->
            view.descendantFocusability = policy
        }
        backgroundFocusPolicies.clear()
        if (top == null) return
        fun blockBackgroundFocus(view: ViewGroup) {
            backgroundFocusPolicies[view] = view.descendantFocusability
            view.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        }
        for (index in 0 until root.childCount) {
            val sibling = root.getChildAt(index)
            if (sibling is ViewGroup && sibling !== container) blockBackgroundFocus(sibling)
        }
        layers.filter { it !== top }.forEach(::blockBackgroundFocus)
    }

    fun detach(view: ComposeView) {
        prepared.remove(view)
        show(view, false)
        root.post {
            if (view.parent === container) container.removeView(view)
            if (container.childCount == 0 && container.parent === root) root.removeView(container)
        }
    }

    companion object {
        private val hosts = WeakHashMap<ViewGroup, WeakReference<SameWindowModalHost>>()
        fun forRoot(root: ViewGroup): SameWindowModalHost = hosts[root]?.get()
            ?: SameWindowModalHost(root).also { hosts[root] = WeakReference(it) }
    }
}
