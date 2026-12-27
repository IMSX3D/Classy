package com.imsx3d.classy.ui.screen.studio

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class StudioScheme(
    val schemaVersion: Int = 1,
    val id: String = "classic",
    val name: String = "经典",
    val origin: String = "factory",
    val background: StudioBackground = StudioBackground(),
    val theme: StudioTheme = StudioTheme(),
    val accent: StudioAccent = StudioAccent(),
    val courseColors: StudioCourseColors = StudioCourseColors(),
    val material: StudioMaterial = StudioMaterial(),
    val courseFrost: StudioCourseFrost = StudioCourseFrost(),
) {
    init {
        require(schemaVersion == 1 && id.isNotBlank() && name.isNotBlank())
        require(origin in listOf("factory", "user", "current"))
    }
    fun appearance() = copy(id = "current", name = "current", origin = "current")
}
@Serializable internal data class StudioBackground(val mode: String = "none", val params: StudioBackgroundParams = StudioBackgroundParams()) {
    init { require(mode in listOf("none", "mesh", "image", "style")) }
    fun withoutDecorativeMode() = if (mode == "image" || mode == "none") this else copy(mode = "none")
}
@Serializable internal data class StudioBackgroundParams(
    val mesh: String = "theme", val style: String = "memphis", val vivid: Float = .6f,
    val composition: Int = 1, val customMesh: String? = null, val localRef: String? = null,
    val imageLook: List<Float> = listOf(.18f, 0f, 1f, .5f, .5f, 1f, 0f, 1f, 0f, 30f, 0f, 0f),
    val blurModel: String = "radius",
) {
    init { require(vivid.isFinite() && imageLook.size == 12 && imageLook.all { it.isFinite() }) }
}
@Serializable internal data class StudioTheme(val source: String = "preset", val presetKey: String? = "classic", val custom: StudioCustomTheme? = null) {
    init {
        require(source in listOf("preset", "custom", "system", "implicit"))
        require(source != "custom" || custom != null)
        require(source != "preset" || !presetKey.isNullOrBlank())
        require(source != "implicit" || (presetKey == null && custom == null))
    }

    companion object {
        fun implicit() = StudioTheme(source = "implicit", presetKey = null)
    }
}
@Serializable internal data class StudioCustomTheme(val primary: String, val secondary: String, val tertiary: String,
    val surfaceHue: Double, val surfaceChroma: Double) {
    init {
        require(listOf(primary, secondary, tertiary).all { it.matches(Regex("#[0-9a-fA-F]{6}")) })
        require(surfaceHue.isFinite() && surfaceHue in 0.0..360.0 && surfaceChroma.isFinite() && surfaceChroma in 0.0..120.0)
    }
}
@Serializable internal data class StudioAccent(val style: String = "mixed") {
    init { require(style in listOf("mixed", "theme", "ink")) }
}
@Serializable internal data class StudioCourseColors(val preset: String = "soft", val depth: Float = 0f,
    val richness: Float = 1f, val uniform: Boolean = false) {
    init {
        require(preset in listOf("soft", "vivid", "mono", "theme", "scene"))
        require(depth.isFinite() && depth in -14f..26f && richness.isFinite() && richness in 0f..2.5f)
    }
}
@Serializable internal data class StudioMaterial(val mode: String = "auto", val glass: Float = .5f,
    val reduceTransparency: Boolean = false,
    val legacyChoice: String? = null, val legacyClarity: Float? = null, val legacyFinish: String? = null,
    val legacyTint: Boolean? = null) {
    init { require(mode in listOf("auto", "solid", "liquid", "glass") && glass.isFinite() && glass in 0f..1f) }
}
@Serializable internal data class StudioCourseFrost(val concentration: Float = .55f) {
    init { require(concentration == .55f) }
}

@Serializable internal enum class StudioPage { Schemes, Background, Theme, Courses, Material }
@Serializable internal data class StudioDraft(val sessionId: String, val baseline: StudioScheme, val value: StudioScheme,
    val page: StudioPage = StudioPage.Schemes, val detent: Int = 1,
    val courseEdits: List<StudioCourseEdit> = emptyList(),
    val selectedCourseId: Long? = null, val courseScope: StudioCourseScope = StudioCourseScope.Course,
) {
    init { require(sessionId.isNotBlank() && detent in 0..2) }
    val dirty get() = baseline.appearance() != value.appearance() || courseEdits.isNotEmpty()
    fun afterCompletionFailure(completedSession: String?, newSession: () -> String): StudioDraft =
        if (completedSession == sessionId) copy(sessionId = newSession(), baseline = value) else this
}
@Serializable internal enum class StudioCourseScope { Course, Group }
@Serializable internal data class StudioCourseColor(
    val color: String, val mode: Int, val renderVersion: String,
) {
    fun apply(course: com.imsx3d.classy.data.entity.CourseEntity) = course.copy(
        color = color, colorMode = mode, colorRenderVersion = renderVersion)
    companion object {
        fun from(course: com.imsx3d.classy.data.entity.CourseEntity) =
            StudioCourseColor(course.color, course.colorMode, course.colorRenderVersion)
    }
}
@Serializable internal data class StudioCourseEdit(
    val id: Long, val tableId: Long, val before: StudioCourseColor, val after: StudioCourseColor,
    val groupId: String? = null, val groupMembers: List<Long> = emptyList(), val sourceIdentity: String? = null,
) {
    init { require(id > 0 && tableId > 0) }
}
internal fun studioCourseIdentity(course: com.imsx3d.classy.data.entity.CourseEntity): String =
    course.copy(color = "", colorMode = 0, colorRenderVersion = "").toString()
internal fun StudioDraft.previewCourses(courses: List<com.imsx3d.classy.data.entity.CourseEntity>, comparing: Boolean = false)
    : List<com.imsx3d.classy.data.entity.CourseEntity> {
    if (comparing || courseEdits.isEmpty()) return courses
    val edits = courseEdits.associateBy { it.tableId to it.id }
    return courses.map { course -> edits[course.tableId to course.id]?.after?.apply(course) ?: course }
}
internal fun StudioDraft.withCourseColor(courses: List<com.imsx3d.classy.data.entity.CourseEntity>, hex: String): StudioDraft {
    require(com.imsx3d.classy.util.CourseColorInput.parse(hex) != null)
    val selected = courses.firstOrNull { it.id == selectedCourseId && it.id > 0 } ?: return this
    val targets = if (courseScope == StudioCourseScope.Group && selected.groupId.isNotBlank())
        courses.filter { it.tableId == selected.tableId && it.groupId == selected.groupId }
    else listOf(selected)
    val updates = courseEdits.associateBy { it.tableId to it.id }.toMutableMap()
    targets.forEach { course ->
        val key = course.tableId to course.id
        val before = updates[key]?.before ?: StudioCourseColor.from(course)
        val after = before.copy(color = hex, mode = if (courseScope == StudioCourseScope.Group)
            com.imsx3d.classy.data.entity.CourseColorMode.GROUP else com.imsx3d.classy.data.entity.CourseColorMode.CUSTOM)
        if (before == after) updates.remove(key)
        else updates[key] = StudioCourseEdit(course.id, course.tableId, before, after,
            groupId = selected.groupId.takeIf { courseScope == StudioCourseScope.Group && it.isNotBlank() },
            groupMembers = if (courseScope == StudioCourseScope.Group) targets.map { it.id }.sorted() else emptyList(),
            sourceIdentity = updates[key]?.sourceIdentity ?: studioCourseIdentity(course))
    }
    return copy(courseEdits = updates.values.toList())
}
internal fun StudioDraft.resetSelectedCourse(courses: List<com.imsx3d.classy.data.entity.CourseEntity>): StudioDraft {
    val selected = courses.firstOrNull { it.id == selectedCourseId } ?: return this
    val ids = if (courseScope == StudioCourseScope.Group && selected.groupId.isNotBlank())
        courses.filter { it.tableId == selected.tableId && it.groupId == selected.groupId }.map { it.id }.toSet()
    else setOf(selected.id)
    return copy(courseEdits = courseEdits.filterNot { it.tableId == selected.tableId && it.id in ids })
}

@Serializable internal data class StudioLibrary(val schemaVersion: Int = 1, val schemes: List<StudioScheme> = emptyList(), val draft: StudioDraft? = null) {
    init { require(schemaVersion == 1 && schemes.all { it.origin == "user" } && schemes.map { it.id }.distinct().size == schemes.size) }

    fun imageReferences(): Set<String> = buildSet {
        schemes.mapNotNullTo(this) { it.background.params.localRef }
        draft?.baseline?.background?.params?.localRef?.let(::add)
        draft?.value?.background?.params?.localRef?.let(::add)
    }
}
internal object StudioJson {
    val format = Json { encodeDefaults = true; ignoreUnknownKeys = false }
    fun encode(scheme: StudioScheme) = format.encodeToString(scheme)
    fun decode(raw: String): Result<StudioScheme> = runCatching { format.decodeFromString<StudioScheme>(raw) }
    fun encodeLibrary(value: StudioLibrary) = format.encodeToString(value)
    fun decodeLibrary(raw: String): Result<StudioLibrary> = runCatching { format.decodeFromString<StudioLibrary>(raw) }
}

internal class StudioCompletion(private val lastSession: () -> String?, private val write: (StudioDraft) -> Unit) {
    @Synchronized fun complete(draft: StudioDraft): Boolean {
        if (lastSession() == draft.sessionId) return false
        if (draft.dirty) write(draft)
        return draft.dirty
    }
}

internal class StudioDocuments(private val readRaw: () -> String?, private val writeRaw: (String) -> Unit) {
    fun read(): StudioLibrary = readRaw()?.let { StudioJson.decodeLibrary(it).getOrThrow() } ?: StudioLibrary()
    fun write(value: StudioLibrary) = writeRaw(StudioJson.encodeLibrary(value))
    fun saveScheme(value: StudioScheme, name: String): StudioLibrary {
        val library = read()
        val trimmed = validateName(name, library.schemes)
        val saved = value.copy(id = java.util.UUID.randomUUID().toString(), name = trimmed, origin = "user")
        return library.copy(schemes = library.schemes + saved).also(::write)
    }
    fun renameScheme(id: String, name: String): StudioLibrary {
        val library = read()
        val index = library.schemes.indexOfFirst { it.id == id }
        require(index >= 0) { "Scheme not found" }
        val renamed = library.schemes[index].copy(name = validateName(name, library.schemes, id))
        return library.copy(schemes = library.schemes.toMutableList().also { it[index] = renamed }).also(::write)
    }
    fun duplicateScheme(id: String, name: String): StudioLibrary {
        val library = read()
        val source = library.schemes.firstOrNull { it.id == id } ?: error("Scheme not found")
        val copy = source.copy(id = java.util.UUID.randomUUID().toString(), name = validateName(name, library.schemes), origin = "user")
        return library.copy(schemes = library.schemes + copy).also(::write)
    }
    fun deleteScheme(id: String): StudioLibrary {
        val library = read()
        require(library.schemes.any { it.id == id }) { "Scheme not found" }
        return library.copy(schemes = library.schemes.filterNot { it.id == id }).also(::write)
    }

    companion object {
        fun validateName(name: String, schemes: List<StudioScheme>, excludingId: String? = null): String {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "Name is empty" }
            require(trimmed.codePointCount(0, trimmed.length) <= 12) { "Name is too long" }
            require(schemes.none { it.id != excludingId && it.name.equals(trimmed, ignoreCase = true) }) { "Duplicate name" }
            return trimmed
        }
    }
}
