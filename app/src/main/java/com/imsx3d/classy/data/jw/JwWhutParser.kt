// Period mapping adapted from XingHeYuZhuan/shiguang_warehouse, whut_01.js (MIT), Copyright (c) 2025 星河欲转.
package com.imsx3d.classy.data.jw

class JwWhutParser(source: String) : JwWiseduParser(source) {

    companion object {
        val SECTION_DM_TO_NODE: Map<Int, Int> = mapOf(
            1 to 1, 2 to 2, 3 to 3, 4 to 4, 5 to 5,
            8 to 6, 9 to 7, 10 to 8, 11 to 9, 12 to 10,
            14 to 11, 15 to 12, 16 to 13
        )

        fun mapSectionDm(dm: Int): Int = SECTION_DM_TO_NODE[dm] ?: dm
    }

    override val moduleNames: List<String> = listOf("cxxszhxqkb", "cxxskcb", "xskcb")

    override fun mapSection(dm: Int): Int = mapSectionDm(dm)

    override fun confidence(): Int = when {
        source.contains("cxxszhxqkb") -> 96
        source.contains("cxxskcb.do") -> 95
        source.contains("cxxskcb") -> 90
        source.contains("xskcb.do") -> 90
        source.contains("datas.xskcb") -> 80
        source.contains("/jwapp/sys/wdkb/") -> 100
        else -> 0
    }

    override fun matchedFeatures(): List<String> =
        super.matchedFeatures() + buildList {
            if (source.contains("cxxszhxqkb")) add("wdkbby/cxxszhxqkb.do")
            if (source.contains("cxxskcb.do")) add("kcbcxby/cxxskcb.do")
            if (source.contains("cxxskcb")) add("datas.cxxskcb.rows")
        }
}
