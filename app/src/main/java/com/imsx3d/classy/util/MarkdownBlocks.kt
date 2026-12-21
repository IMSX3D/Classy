package com.imsx3d.classy.util

object MarkdownBlocks {

    sealed class Block {
        data class Heading(val level: Int, val text: String) : Block()
        data class Bullet(val items: List<String>) : Block()
        data class Paragraph(val text: String) : Block()
    }

    sealed class Inline {
        data class Text(val text: String) : Inline()
        data class Bold(val text: String) : Inline()
        data class Code(val text: String) : Inline()
        data class Link(val text: String, val url: String) : Inline()
    }

    fun parse(markdown: String): List<Block> {
        val blocks = mutableListOf<Block>()
        var listItems = mutableListOf<String>()
        var paragraphLines = mutableListOf<String>()

        fun flushList() {
            if (listItems.isNotEmpty()) {
                blocks += Block.Bullet(listItems.toList())
                listItems = mutableListOf()
            }
        }
        fun flushParagraph() {
            if (paragraphLines.isNotEmpty()) {
                blocks += Block.Paragraph(paragraphLines.joinToString(" ").trim())
                paragraphLines = mutableListOf()
            }
        }
        fun flushAll() { flushList(); flushParagraph() }

        for (rawLine in markdown.lines()) {
            val line = rawLine.trimEnd()
            val t = line.trim()
            when {
                t.isEmpty() -> flushAll()
                Regex("""^(#{1,6})\s+(.*)$""").matches(t) -> {
                    flushAll()
                    val m = Regex("""^(#{1,6})\s+(.*)$""").find(t)!!
                    blocks += Block.Heading(m.groupValues[1].length, m.groupValues[2].trim())
                }
                Regex("""^[-*+]\s+(.*)$""").matches(t) -> {
                    flushParagraph()
                    listItems += t.removePrefix("-").removePrefix("*").removePrefix("+").trim()
                }
                else -> {
                    flushList()
                    paragraphLines += t
                }
            }
        }
        flushAll()
        return blocks
    }

    fun parseInline(text: String): List<Inline> {
        val spans = mutableListOf<Inline>()
        val patterns = listOf(
            Regex("""\*\*(.+?)\*\*"""),
            Regex("""`([^`]+)`"""),
            Regex("""\[([^\]]+)]\(([^)]+)\)""")
        )
        var i = 0
        while (i < text.length) {
            var bestMatch: MatchResult? = null
            var bestKind = -1
            for ((kind, p) in patterns.withIndex()) {
                val m = p.find(text, i)
                if (m != null && (bestMatch == null || m.range.first < bestMatch.range.first)) {
                    bestMatch = m; bestKind = kind
                }
            }
            if (bestMatch == null) {
                spans += Inline.Text(text.substring(i))
                break
            }
            if (bestMatch.range.first > i) {
                spans += Inline.Text(text.substring(i, bestMatch.range.first))
            }
            when (bestKind) {
                0 -> spans += Inline.Bold(bestMatch.groupValues[1])
                1 -> spans += Inline.Code(bestMatch.groupValues[1])
                else -> spans += Inline.Link(bestMatch.groupValues[1], bestMatch.groupValues[2])
            }
            i = bestMatch.range.last + 1
        }
        return spans.filter { it !is Inline.Text || it.text.isNotEmpty() }
    }
}
