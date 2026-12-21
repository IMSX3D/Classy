package com.imsx3d.classy.ui.classy.background

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot

@Stable
internal class BackgroundLayout(val stationary: Boolean = false) {
    var bounds by mutableStateOf<Rect?>(null)
    var title by mutableStateOf<Rect?>(null)
    var days by mutableStateOf<Rect?>(null)
    var axis by mutableStateOf<Rect?>(null)
    private var occupiedCards by mutableStateOf<List<Rect>>(emptyList())
    var raster by mutableStateOf<BackgroundRaster?>(null)
    var rasterKey by mutableStateOf<BackgroundRasterKey?>(null)
    private var placedTitleBottom by mutableStateOf<Float?>(null)
    private var headerSampling by mutableStateOf<HeaderSampling?>(null)
    private val headerParts = mutableStateMapOf<String, Int>()
    internal val collapsedHeaderHeight: Int? get() = headerSampling?.let { spec ->
        val primary = headerParts["primary"] ?: return null
        val control = headerParts["control"] ?: return null
        val extras = spec.extras.map { headerParts[it] ?: return null }
        spec.padding + maxOf(primary, control, spec.minimumRowHeight) + extras.sum()
    }

    fun configureHeaderSampling(padding: Int, extras: Set<String>, hasDays: Boolean, hasAxis: Boolean,
        minimumRowHeight: Int = 0) {
        if (stationary && headerSampling == null) headerSampling = HeaderSampling(padding,extras,hasDays,hasAxis,minimumRowHeight)
    }
    fun headerPart(name: String, height: Int) {
        if (stationary && name !in headerParts) headerParts[name] = height
    }
    private val textAreas = mutableMapOf<String, Rect>()
    private val textPlacements = mutableMapOf<String, Rect>()
    fun textPlacement(name: String): Rect? = textPlacements[name]
    fun rememberTextPlacement(name: String, bounds: Rect) { textPlacements.putIfAbsent(name,bounds) }
    fun title(coordinates: LayoutCoordinates, expandedHeight: Int = 0) {
        titleBounds(coordinates.boundsInRoot(), expandedHeight)
    }
    internal fun titleBounds(measured: Rect, expandedHeight: Int = 0) {
        if (!stationary || title == null) {
            placedTitleBottom = measured.bottom
            title = if (stationary) measured.copy(bottom = maxOf(measured.bottom,
                (bounds?.top ?: 0f) + expandedHeight)) else measured
        }
    }
    fun days(coordinates: LayoutCoordinates) { if (!stationary || days == null) days = coordinates.boundsInRoot() }
    fun axis(coordinates: LayoutCoordinates) { if (!stationary || axis == null) axis = coordinates.boundsInRoot() }
    fun axis(coordinates: LayoutCoordinates, width: Float) {
        if (stationary && axis != null) return
        val rect = coordinates.boundsInRoot()
        axis = Rect(rect.left,rect.top,(rect.left+width).coerceAtMost(rect.right),rect.bottom)
    }
    fun occupied(coordinates: LayoutCoordinates, cards: List<Rect>) {
        occupied(coordinates.positionInRoot(), cards)
    }
    internal fun occupied(origin: Offset, cards: List<Rect>) {
        if (!stationary) occupiedCards = cards.map { it.translate(origin) }
    }

    fun textArea(name: String, measured: Rect): Rect? {
        val root = bounds ?: return null
        val travel = movementTravel()
        if (headerSampling != null && travel == null) return null
        val token = if (name.startsWith("axis.")) "axis" else name
        if (name.startsWith("axis.") && axis == null) return null
        if (name.startsWith("day.") || name.startsWith("weeknav.")) {
            if (title == null || days == null) return null
        } else if (!name.startsWith("axis.") && !name.startsWith("weeklist.") && title == null) return null
        return textAreas.getOrPut(token) {
            stationaryTextEnvelope(name, measured, root, title, axis, travel)
        }
    }

    private fun movementTravel(): StationaryTextTravel? {
        val spec = headerSampling ?: return null
        val root = bounds ?: return null
        val top = title ?: return null
        val height = collapsedHeaderHeight ?: return null
        if (spec.hasDays && days == null || spec.hasAxis && axis == null) return null
        return stationaryTextTravel(root,top,days,axis,top.top+height,
            placedTitleBottom ?: top.bottom)
    }

    fun staticGeometry(density: Float): BackgroundGeometry? {
        val root = bounds ?: return null
        val w = root.width.toInt(); val h = root.height.toInt()
        if (w < 2 || h < 2) return null
        return BackgroundGeometry(w, h, density, emptyList(), QuietZone.fromPixels(w,h,0f,0f,density))
    }

    fun geometry(density: Float): BackgroundGeometry? {
        val root = bounds ?: return null
        if (root.width < 2 || root.height < 2) return null
        val top = title ?: return null
        val day = days
        val left = axis
        val travel = if (stationary) movementTravel() else null
        if (stationary && headerSampling != null && travel == null) return null
        val headerBottom = travel?.dayBottom ?: maxOf(top.bottom,day?.bottom ?: top.bottom)
        val bands = buildList {
            val bottom = headerBottom
            add(InkRegion("header", ((top.left-root.left)/root.width).coerceIn(0f,1f),
                ((top.top-root.top)/root.height).coerceIn(0f,1f),
                ((maxOf(top.right,day?.right ?: top.right)-root.left)/root.width).coerceIn(0f,1f),
                ((bottom-root.top)/root.height).coerceIn(0f,1f)))
            if (left != null && left.width > 0 && left.height > 0) add(InkRegion("axis",
                ((left.left-root.left)/root.width).coerceIn(0f,1f), ((travel?.axisTop ?: left.top)-root.top).div(root.height).coerceIn(0f,1f),
                ((left.right-root.left)/root.width).coerceIn(0f,1f), if (stationary) 1f else ((left.bottom-root.top)/root.height).coerceIn(0f,1f)))
        }
        val w = root.width.toInt(); val h = root.height.toInt()
        val occupied = if (stationary) emptyList() else occupiedCards.mapNotNull { card ->
            val clipped = card.intersect(root)
            if (clipped.width <= 0 || clipped.height <= 0) null else InkRegion("course",
                (clipped.left-root.left)/root.width, (clipped.top-root.top)/root.height,
                (clipped.right-root.left)/root.width, (clipped.bottom-root.top)/root.height)
        }
        return BackgroundGeometry(w,h,density,bands,QuietZone.fromPixels(w,h,
            headerBottom-root.top, (left?.right ?: root.left)-root.left,density),occupied)
    }
}

private data class HeaderSampling(val padding: Int, val extras: Set<String>, val hasDays: Boolean,
    val hasAxis: Boolean, val minimumRowHeight: Int)

internal data class BackgroundGeometry(val width: Int, val height: Int, val density: Float,
    val regions: List<InkRegion>, val quiet: QuietZone, val occupied: List<InkRegion> = emptyList())
internal val LocalBackgroundLayout = staticCompositionLocalOf<BackgroundLayout?> { null }
internal val LocalBackgroundLayoutReporting = staticCompositionLocalOf<() -> Boolean> { { true } }
internal val LocalBackgroundReading = staticCompositionLocalOf<BackgroundRaster?> { null }
internal data class BackgroundDraft(val settings: ScheduleBackgroundSettings, val image: ImageBackgroundSettings,
    val imageSource: DraftImageSource? = null)
internal data class DraftImageSource(val reference: String?)
internal val LocalBackgroundDraft = staticCompositionLocalOf<BackgroundDraft?> { null }

internal object BackgroundDiagnostics {
    @Volatile var current: Pair<BackgroundRasterKey, BackgroundRaster>? = null
}

internal data class StationaryTextTravel(val dayTop: Float,val dayBottom: Float,val axisTop: Float)

internal fun stationaryTextTravel(root: Rect, title: Rect, days: Rect?, axis: Rect?,
    collapsedHeaderBottom: Float, placedTitleBottom: Float): StationaryTextTravel {
    val dayGap = days?.let { (it.top-placedTitleBottom).coerceAtLeast(0f) } ?: 0f
    val dayTop = (collapsedHeaderBottom+dayGap).coerceIn(root.top,root.bottom)
    val dayBottom = (title.bottom+dayGap+(days?.height ?: 0f)).coerceIn(dayTop,root.bottom)
    val axisGap = if (days != null && axis != null) (axis.top-days.bottom).coerceAtLeast(0f) else 0f
    return StationaryTextTravel(dayTop,dayBottom,(dayTop+(days?.height ?: 0f)+axisGap).coerceIn(dayTop,root.bottom))
}

internal fun stationaryTextEnvelope(name: String, measured: Rect, root: Rect,
    title: Rect?, axis: Rect?, travel: StationaryTextTravel?): Rect = when {
    name.startsWith("axis.") -> Rect(axis?.left ?: measured.left, travel?.axisTop ?: measured.top,
        axis?.right ?: measured.right, root.bottom)
    name.startsWith("weeklist.") -> Rect(measured.left, travel?.dayTop ?: measured.top, measured.right, root.bottom)
    name.startsWith("day.") || name.startsWith("weeknav.") ->
        Rect(root.left, travel?.dayTop ?: measured.top, root.right, travel?.dayBottom ?: measured.bottom)
    else -> Rect(measured.left, title?.top ?: measured.top, measured.right,
        (title?.bottom ?: measured.bottom).coerceAtMost(root.bottom))
}
