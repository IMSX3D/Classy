package com.imsx3d.classy.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseColorAssignmentTest {

    private fun course(name: String, groupId: String = "some-random-uuid") =
        com.imsx3d.classy.data.entity.CourseEntity(
            groupId = groupId, tableId = 1, courseName = name, day = 1,
            startNode = 1, step = 1, startWeek = 1, endWeek = 16,
            color = "#FF6750A4",
            colorMode = com.imsx3d.classy.data.entity.CourseColorMode.GROUP
        )

    private val names = listOf(
        "高等数学 A", "大学英语（三）", "程序设计基础", "线性代数", "大学物理",
        "数据结构", "马克思主义基本原理", "体育（羽毛球）", "大学物理实验", "形势与政策",
        "微观经济学", "中级财务会计Ⅱ", "管理学原理", "欧洲古典音乐欣赏（公选）", "大学体育3（定向运动）"
    )

    @Test
    fun `same course name always maps to the same slot`() {
        names.forEach { n ->
            val a = CourseColorUtil.accentFor(CourseColorUtil.colorSeed(course(n, "uuid-a")), false)
            val b = CourseColorUtil.accentFor(CourseColorUtil.colorSeed(course(n, "uuid-b")), false)
            assertEquals("$n 的色相必须与 groupId 无关", a.first, b.first, 0f)
            assertEquals("$n 的档位必须与 groupId 无关", a.second, b.second, 0f)
            assertEquals("$n 的明度必须与 groupId 无关", a.third, b.third, 0f)
        }
    }

    @Test
    fun `hue distribution spreads across the ring instead of piling up`() {
        val hues = names.map { CourseColorUtil.accentFor(CourseColorUtil.colorSeed(course(it)), false).first }
        val distinct = hues.toSet().size
        assertTrue("15 个课名至少要用到 7 个不同色相，实际 $distinct", distinct >= 7)
    }

    @Test
    fun `hue and tone are decorrelated`() {
        val combos = names.map {
            val (h, _, _) = CourseColorUtil.accentFor(CourseColorUtil.colorSeed(course(it)), false)
            val (h2, _, _) = CourseColorUtil.accentFor(CourseColorUtil.colorSeed(course(it)), true)
            h to h2
        }.toSet().size
        assertTrue("色相维度在深浅两种模式下都应有区分度", combos >= 7)
    }

    @Test
    fun `table-wide assignment gives every course a different hue up to ring size`() {
        val courses = names.take(9).mapIndexed { i, n -> course(n, "gid-$i").copy(id = (i + 1).toLong()) }
        val slots = CourseColorUtil.slotsFor(courses)
        assertEquals("9 门课应有 9 个槽位", 9, slots.size)
        val hues = slots.map { (seed, slot) -> CourseColorUtil.accentFor(seed, false, slot).first }
        assertEquals("前 9 门课的色相必须两两不同", 9, hues.toSet().size)
    }

    @Test
    fun `appending a course keeps existing colours`() {
        val base = names.take(6).mapIndexed { i, n -> course(n, "gid-$i").copy(id = (i + 1).toLong()) }
        val before = CourseColorUtil.slotsFor(base)
        val after = CourseColorUtil.slotsFor(base + course("新加的课", "gid-new").copy(id = 99))
        before.forEach { (seed, slot) -> assertEquals("$seed 的槽位不该被新增课程改变", slot, after[seed]) }
    }

    @Test
    fun `blank name falls back to group id`() {
        val c = course("   ", "fallback-uuid")
        assertEquals("fallback-uuid", CourseColorUtil.colorSeed(c))
    }
}
