package com.imsx3d.classy.ui.screen.studio

internal data class StudioEditSnapshot(val scheme: StudioScheme, val courseEdits: List<StudioCourseEdit> = emptyList()) {
    constructor(draft: StudioDraft) : this(draft.value, draft.courseEdits)
    fun restore(draft: StudioDraft) = draft.copy(value = scheme, courseEdits = courseEdits)
}

internal class StudioHistory {
    private val previous = ArrayDeque<StudioEditSnapshot>()
    private val following = ArrayDeque<StudioEditSnapshot>()
    private var gestureStart: StudioEditSnapshot? = null

    val canUndo get() = previous.isNotEmpty() || gestureStart != null
    val canRedo get() = gestureStart == null && following.isNotEmpty()

    fun update(before: StudioScheme, after: StudioScheme, continuous: Boolean) =
        update(StudioEditSnapshot(before), StudioEditSnapshot(after), continuous)
    fun update(before: StudioDraft, after: StudioDraft, continuous: Boolean) =
        update(StudioEditSnapshot(before), StudioEditSnapshot(after), continuous)
    private fun update(before: StudioEditSnapshot, after: StudioEditSnapshot, continuous: Boolean) {
        if (continuous) {
            if (before != after && gestureStart == null) gestureStart = before
        } else {
            finish(before)
            record(before, after)
        }
    }

    fun finish(current: StudioScheme) = finish(StudioEditSnapshot(current))
    fun finish(current: StudioDraft) = finish(StudioEditSnapshot(current))
    private fun finish(current: StudioEditSnapshot) {
        val start = gestureStart ?: return
        gestureStart = null
        record(start, current)
    }

    fun undo(current: StudioScheme): StudioScheme? = undo(StudioEditSnapshot(current))?.scheme
    fun undo(current: StudioDraft): StudioDraft? = undo(StudioEditSnapshot(current))?.restore(current)
    private fun undo(current: StudioEditSnapshot): StudioEditSnapshot? {
        finish(current)
        val restored = previous.removeLastOrNull() ?: return null
        following.addLast(current)
        return restored
    }

    fun redo(current: StudioScheme): StudioScheme? = redo(StudioEditSnapshot(current))?.scheme
    fun redo(current: StudioDraft): StudioDraft? = redo(StudioEditSnapshot(current))?.restore(current)
    private fun redo(current: StudioEditSnapshot): StudioEditSnapshot? {
        finish(current)
        val restored = following.removeLastOrNull() ?: return null
        previous.addLast(current)
        return restored
    }

    fun clear() {
        gestureStart = null
        previous.clear()
        following.clear()
    }

    fun photoReferences(): Set<String> = buildSet {
        previous.mapNotNullTo(this) { it.scheme.background.params.localRef }
        following.mapNotNullTo(this) { it.scheme.background.params.localRef }
        gestureStart?.scheme?.background?.params?.localRef?.let(::add)
    }

    private fun record(before: StudioEditSnapshot, after: StudioEditSnapshot) {
        if (before == after) return
        following.clear()
        if (previous.size == 50) previous.removeFirst()
        previous.addLast(before)
    }
}

internal fun StudioDraft.pageDefaults(schemes: List<StudioScheme>): StudioScheme {
    val defaults = schemes.firstOrNull { it.id == value.id && value.origin == "user" }
        ?: StudioScheme(theme = StudioTheme.implicit())
    return when (page) {
        StudioPage.Schemes -> value
        StudioPage.Background -> value.copy(background = defaults.background.withoutDecorativeMode())
        StudioPage.Theme -> value.copy(theme = defaults.theme, accent = defaults.accent)
        StudioPage.Courses -> value.copy(courseColors = defaults.courseColors, courseFrost = defaults.courseFrost)
        StudioPage.Material -> value.copy(material = defaults.material)
    }
}
