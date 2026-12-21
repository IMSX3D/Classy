package com.imsx3d.classy.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.imsx3d.classy.ui.classy.ClassyMotion
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.ui.classy.glass.rememberSystemReducedMotion

internal val LocalMainTabVisible = compositionLocalOf { true }
internal val LocalMainTabDrawn = compositionLocalOf { true }

internal class MainTabDrawPreparation {
    var revision by mutableIntStateOf(0)
        private set
    var drawnRevision = -1
    fun request() { revision++ }
}
internal val LocalMainTabDrawPreparation = staticCompositionLocalOf<MainTabDrawPreparation?> { null }

private class TabLifecycleOwner(private val parent: Lifecycle) : LifecycleOwner {
    override val lifecycle = LifecycleRegistry(this)
    var visible = false
    fun update() {
        if (lifecycle.currentState == Lifecycle.State.DESTROYED) return
        val parentState = parent.currentState
        if (parentState == Lifecycle.State.DESTROYED) {
            destroy()
        } else {
            lifecycle.currentState = if (visible) parentState else minOf(parentState, Lifecycle.State.CREATED)
        }
    }

    fun destroy() {
        if (lifecycle.currentState == Lifecycle.State.INITIALIZED) {
            lifecycle.currentState = Lifecycle.State.CREATED
        }
        lifecycle.currentState = Lifecycle.State.DESTROYED
    }
}

internal class MainTabPresentation<T>(val drawnTab: T, val fromTab: T, val progress: () -> Float)

private class LastDrawn<T>(var tab: T)

internal fun tabEntryDirection(from: Int, to: Int, rtl: Boolean): Int =
    if (rtl) from.compareTo(to) else to.compareTo(from)

@Composable
internal fun <T> rememberMainTabPresentation(selected: T, reducedMotion: Boolean): MainTabPresentation<T> {
    val last = remember { LastDrawn(selected) }
    val from = remember(selected, reducedMotion) { if (reducedMotion) selected else last.tab }
    SideEffect { last.tab = selected }
    val progress = remember(selected, reducedMotion) { Animatable(if (from == selected) 1f else 0f) }
    LaunchedEffect(progress) {
        if (progress.value < 1f) progress.animateTo(1f, tween(ClassyMotion.fadeMillis))
    }
    return remember(progress) { MainTabPresentation(selected, from) { progress.value } }
}

@Composable
internal fun <T> MainTabTransition(selected: T, destinations: List<T>, content: @Composable (T) -> Unit) {
    val reducedMotion = LocalClassyGlass.current?.reducedMotion ?: rememberSystemReducedMotion()
    MainTabTransition(selected, destinations, rememberMainTabPresentation(selected, reducedMotion), content = content)
}

@Composable
internal fun <T> MainTabTransition(
    selected: T,
    destinations: List<T>,
    presentation: MainTabPresentation<T>,
    mountAllInitially: Boolean = true,
    content: @Composable (T) -> Unit,
) {
    val parent = LocalLifecycleOwner.current
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == LayoutDirection.Rtl
    val fromIndex = destinations.indexOf(presentation.fromTab)
    val toIndex = destinations.indexOf(presentation.drawnTab)
    var mounted by remember { mutableStateOf(if (mountAllInitially) destinations.toSet() else setOf(selected)) }
    SideEffect {
        if (selected !in mounted) mounted = mounted + selected
    }
    Box(Modifier.fillMaxSize()) {
        destinations.filter { it == selected || it == presentation.drawnTab || it in mounted }.forEach { tab -> key(tab) {
            val active = tab == selected
            val drawing = tab == presentation.drawnTab
            val interactive = active && drawing
            val owner = remember(parent) { TabLifecycleOwner(parent.lifecycle) }
            DisposableEffect(owner, parent) {
                val observer = LifecycleEventObserver { _, _ -> owner.update() }
                parent.lifecycle.addObserver(observer)
                onDispose {
                    parent.lifecycle.removeObserver(observer)
                    owner.destroy()
                }
            }
            SideEffect { owner.visible = active; owner.update() }
            val preparation = remember { MainTabDrawPreparation() }
            Box(Modifier.fillMaxSize().zIndex(if (drawing) 1f else 0f)
                .graphicsLayer {
                    alpha = if (drawing) 1f else 0f
                    translationX = if (drawing) {
                        val direction = tabEntryDirection(fromIndex, toIndex, rtl)
                        direction * 16.dp.toPx() * (1f - presentation.progress())
                    } else 0f
                }
                .drawWithContent {
                    val revision = preparation.revision
                    if (drawing || preparation.drawnRevision != revision) {
                        drawContent()
                        preparation.drawnRevision = revision
                    }
                }
                .then(if (interactive) Modifier else Modifier.clearAndSetSemantics { }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    })) {
                CompositionLocalProvider(LocalMainTabVisible provides active, LocalLifecycleOwner provides owner,
                    LocalMainTabDrawn provides drawing,
                    LocalMainTabDrawPreparation provides preparation) {
                    com.imsx3d.classy.util.NavigationTrace.begin("MainTabTransition.$tab")
                    content(tab)
                    com.imsx3d.classy.util.NavigationTrace.end()
                }
            }
        } }
    }
}
