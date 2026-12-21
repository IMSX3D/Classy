package com.imsx3d.classy.ui.component

import android.icu.text.BreakIterator
import com.imsx3d.classy.util.GridTextPolicy
import java.util.Locale

internal object CourseTitleWords {
    private val cache = object : LinkedHashMap<String, List<String>>(64, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>?) = size > 256
    }
    @Synchronized fun tokens(text: String): List<String> = cache.getOrPut(text) {
        val iterator = BreakIterator.getWordInstance(Locale.SIMPLIFIED_CHINESE).apply { setText(text) }
        val result = mutableListOf<String>()
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            val word = text.substring(start, end)
            if (word.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN }) result += word
            else result += GridTextPolicy.words(word)
            start = end
            end = iterator.next()
        }
        result
    }
}
