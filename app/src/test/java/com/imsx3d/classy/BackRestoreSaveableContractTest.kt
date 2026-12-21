package com.imsx3d.classy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackRestoreSaveableContractTest {

    private fun loadSource(vararg relPaths: String): String =
        sequenceOf(
            java.io.File("app/src/main/java/com/imsx3d/classy/"),
            java.io.File("src/main/java/com/imsx3d/classy/"),
        ).firstOrNull { it.isDirectory }?.let { root ->
            relPaths.map { java.io.File(root, it) }.firstOrNull { it.isFile }?.readText()
        } ?: error("Unable to load sources: ${relPaths.joinToString()}")

    private val navSource: String by lazy { loadSource("ui/nav/SleepyNavHost.kt") }
    private val navigatorSource: String by lazy { loadSource("ui/nav/SleepyNavigator.kt") }
    private val jwImportSource: String by lazy { loadSource("ui/screen/imports/JwImportActivity.kt") }
    @Test
    fun addCourse_route_is_deliberately_outside_any_saveable_scope() {
        val block = balancedBlock(navSource, "entry<SleepyRoute.AddCourse>")
        assertTrue("SleepyNavHost AddCourse 目的地不存在", block.isNotEmpty())
        assertFalse(
            "AddCourse 禁止 SaveableStateProvider(基线 §1.3 编辑会话可丢弃例外, 防恢复空表单重复加课)",
            Regex("""SaveableStateProvider\(""").containsMatchIn(block)
        )
    }

    @Test
    fun editing_course_session_is_not_persisted() {
        val session = Regex("""class NavSession[\s\S]*?\n\}""").find(navigatorSource)?.value.orEmpty()
        assertTrue("NavSession 不存在", session.isNotEmpty())
        assertTrue("配置重建必须保留编辑会话", navigatorSource.contains("val session: NavSession = viewModel()"))
        assertTrue("编辑会话由 ViewModel 持有", session.contains("class NavSession : ViewModel()"))
        assertTrue(
            "editingCourse 必须是普通 mutableStateOf(进程恢复即丢弃)",
            Regex("""var editingCourse\b[\s\S]{0,80}?by\s+mutableStateOf""").containsMatchIn(session)
        )
        assertFalse(
            "editingCourse 禁止 rememberSaveable(基线 §1.3)",
            Regex("""editingCourse[\s\S]{0,120}?rememberSaveable""").containsMatchIn(session)
        )
    }

    @Test
    fun restore_guard_pops_add_course_when_session_is_gone() {
        val guard = balancedBlock(
            navSource,
            "LaunchedEffect(currentRoute, deepLinkCourse?.id)",
        )
        assertTrue("AddCourse 恢复守卫不存在", guard.isNotEmpty())
        assertTrue(
            "守卫必须在 editing=true 且会话为空时弹掉 add_course",
            Regex("""currentRoute\?\.editing == true\s*&&\s*session\.editingCourse == null\s*&&\s*deepLinkCourse == null""").containsMatchIn(guard)
        )
        val typedAnchor = Regex("""currentRoute\s*=\s*navigator\.backStack\.lastOrNull\(\)\s*as\?\s*SleepyRoute\.AddCourse""")
            .containsMatchIn(navSource)
        assertTrue("守卫必须针对 SleepyRoute.AddCourse(currentRoute 的 as? 判型)", typedAnchor)
        assertTrue("守卫必须调用 navigator.pop", guard.contains("navigator.pop()"))
    }

    private fun balancedBlock(source: String, anchor: String): String {
        val start = source.indexOf(anchor)
        if (start < 0) return ""
        val open = source.indexOf('{', start)
        if (open < 0) return ""
        var depth = 0
        for (i in open until source.length) {
            when (source[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return source.substring(start, i + 1)
                }
            }
        }
        return ""
    }

    @Test
    fun jwImportActivity_stage_branches_use_SaveableStateProvider() {
        assertTrue(
            "JwImportActivity must obtain a SaveableStateHolder via rememberSaveableStateHolder()",
            Regex("""rememberSaveableStateHolder\(\)""").containsMatchIn(jwImportSource)
        )
        listOf("SelectSchool", "WebViewLogin", "ConfigureConfirm").forEach { stage ->
            assertTrue(
                "Stage '$stage' branch must be wrapped in SaveableStateProvider keyed by stage class name",
                Regex("""SaveableStateProvider\(\s*[^)]*"$stage"|SaveableStateProvider\(\s*stage::class""").containsMatchIn(jwImportSource)
            )
        }
    }
}
