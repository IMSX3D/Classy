package com.imsx3d.classy.util

object GridTextPolicy {
    private val titleTokens = Regex("[\\p{IsHan}]|[^\\s\\p{IsHan}]+|[ \\t]+|\\n")
    private val dictionaryWord = Regex("[\\p{IsLatin}&&\\p{Lu}]?[\\p{IsLatin}&&\\p{Ll}]+" +
        "(?:-[\\p{IsLatin}&&\\p{Lu}]?[\\p{IsLatin}&&\\p{Ll}]+)*")
    private val sectionIdentifier = Regex("([\\p{IsLatin}]*[\\p{IsLatin}&&\\p{Ll}])([A-Z]{1,3}[0-9]{0,3}|[0-9]{1,4})")
    fun words(text: String): List<String> = titleTokens.findAll(text).map { it.value }.toList()
    internal fun isDictionaryHyphenCandidate(token: String): Boolean = dictionaryWord.matches(token)

    internal fun wrapGridIdentifier(token: String, width: Float, lines: Int, measure: (String) -> Float): String? {
        if (lines < 2 || measure(token) <= width) return null
        val (stem, tail) = sectionIdentifier.matchEntire(token)?.destructured ?: return null
        if (measure(tail) > width) return null
        return "${shorten(stem, width, measure)}\n$tail"
    }

    fun joinHyphenatedWords(tokens: List<String>): List<String> {
        if ("-" !in tokens) return tokens
        fun Char.isAsciiAlphanumeric() = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'
        return buildList {
            var index = 0
            while (index < tokens.size) {
                var word = tokens[index++]
                while (index + 1 < tokens.size && tokens[index] == "-" &&
                    word.lastOrNull()?.isAsciiAlphanumeric() == true &&
                    tokens[index + 1].firstOrNull()?.isAsciiAlphanumeric() == true) {
                    word += "-" + tokens[index + 1]
                    index += 2
                }
                add(word)
            }
        }
    }

    fun titleFontScale(longestWord: Float, width: Float): Float =
        if (longestWord <= 0f) 1f else (width / longestWord).coerceIn(.75f, 1f)
    fun hyphenatedTitleFontScale(longestWord: Float,width: Float): Float =
        if(longestWord>width) 11f/12f else 1f
    fun axisFontScale(system: Float): Float = system.coerceAtMost(1.3f)

    fun wrapTitle(text: String, width: Float, measure: (String) -> Float): String = wrapTitle(text, width, words(text), measure=measure)
    fun wrapTitle(text: String, width: Float, tokens: List<String>, canHyphenate: (String) -> Boolean = { false },
        measure: (String) -> Float): String {
        val lines = mutableListOf<String>()
        var line = ""
        var space = false
        val fittingTokens = tokens.flatMap { token ->
            if (token.all { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN } && measure(token) > width)
                token.codePoints().toArray().map { String(Character.toChars(it)) }
            else listOf(token)
        }
        for (token in fittingTokens) {
            if (token == "\n") { lines += line; line=""; space=false; continue }
            if (token.isBlank()) { space = line.isNotEmpty(); continue }
            val word = if (canHyphenate(token)) token else shorten(token, width, measure)
            val candidate = line + (if(space) " " else "") + word
            if (line.isNotEmpty() && measure(candidate) > width) { lines += line; line=word }
            else line=candidate
            space=false
        }
        lines += line
        return lines.joinToString("\n")
    }

    private fun shorten(word: String, width: Float, measure: (String) -> Float): String {
        if (measure(word) <= width) return word
        val points = word.codePoints().toArray()
        var low = 0; var high = points.size
        while (low < high) {
            val mid = (low + high + 1) / 2
            if (measure(String(points,0,mid)+"…") <= width) low = mid else high = mid-1
        }
        return String(points,0,low)+"…"
    }
    fun cardStartPadding(widthDp: Float, bar: Boolean): Float =
        if (!bar) 3f else if (widthDp < 48f) 5f else 10f

    fun stripeInset(widthDp: Float): Float = if (widthDp < 48f) 0f else 3f

    fun fontScale(system: Float): Float = system.coerceAtMost(1.15f)

    fun balanceFinalHanLine(text: String, lineStarts: List<Int>): String {
        if ('\n' in text || lineStarts.size < 2) return text
        val last = lineStarts.last()
        val previous = lineStarts[lineStarts.lastIndex - 1]
        if (last !in 1 until text.length || text.length - last != 1 || last - previous < 3) return text
        if ((previous until text.length).any { Character.UnicodeScript.of(text[it].code) != Character.UnicodeScript.HAN }) return text
        return text.substring(0, last - 1) + "\n" + text.substring(last - 1)
    }
    fun courseTypeScale(columnWidthDp: Float, windowWidthDp: Int): Float =
        if (windowWidthDp < 600) 1f else (columnWidthDp / 120f).coerceIn(1f, 1.3f)
    fun liveRow(minute: Float, periods: List<Pair<Float, Float>>): Float? {
        periods.forEachIndexed { index, (start, end) ->
            if (end > start && minute >= start && minute < end)
                return index + (minute - start) / (end - start)
            val next = periods.getOrNull(index + 1)?.first
            if (next != null && minute >= end && minute < next) return index + 1f
        }
        return null
    }
}
