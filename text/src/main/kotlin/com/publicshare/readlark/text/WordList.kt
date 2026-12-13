// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import java.util.Locale

/**
 * The dehyphenation word list (F06 step 4): lowercase a–z words, sorted, packed into one byte
 * array and searched by halving, so 200k words cost about 3 MB and no per-word objects. The bundled
 * list is web2 (Webster's Second International, 1934, public domain), 3 to 20 letters.
 */
class WordList private constructor(private val data: ByteArray, private val starts: IntArray) {
    val size: Int get() = starts.size - 1

    fun contains(word: String): Boolean {
        var low = 0
        var high = size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val order = compare(word, mid)
            when {
                order < 0 -> high = mid - 1
                order > 0 -> low = mid + 1
                else -> return true
            }
        }
        return false
    }

    /** True if [word], or the stem left after one common English ending, is in the list. */
    fun isWordOrInflection(word: String): Boolean {
        val w = word.lowercase(Locale.ROOT)
        return contains(w) || Inflections.stems(w).any(::contains)
    }

    private fun compare(word: String, index: Int): Int {
        val from = starts[index]
        val to = starts[index + 1] - 1 // without the newline
        val n = minOf(word.length, to - from)
        for (k in 0 until n) {
            val diff = word[k].code - (data[from + k].toInt() and BYTE)
            if (diff != 0) return diff
        }
        return word.length - (to - from)
    }

    companion object {
        private const val BYTE = 0xFF
        private const val RESOURCE = "/com/publicshare/readlark/text/words.txt"

        /** The bundled list, loaded once. */
        val bundled: WordList by lazy {
            val bytes = checkNotNull(WordList::class.java.getResourceAsStream(RESOURCE)) { "missing $RESOURCE" }
                .use { it.readBytes() }
            pack(bytes)
        }

        /** A list from [words], for tests. */
        fun of(words: Collection<String>): WordList =
            pack(words.map { it.lowercase(Locale.ROOT) }.distinct().sorted().joinToString("") { "$it\n" }.toByteArray())

        private fun pack(bytes: ByteArray): WordList {
            val starts = ArrayList<Int>()
            starts.add(0)
            bytes.forEachIndexed { i, b -> if (b == '\n'.code.toByte()) starts.add(i + 1) }
            return WordList(bytes, starts.toIntArray())
        }
    }
}

/** Candidate stems of an inflected word: one level of the common English endings. */
internal object Inflections {
    private const val MIN_STEM = 3

    fun stems(w: String): List<String> = buildList {
        ending(w, "ies") { add(it + "y") }
        ending(w, "ied") { add(it + "y") }
        ending(w, "ier") { add(it + "y") }
        ending(w, "iest") { add(it + "y") }
        ending(w, "ily") { add(it + "y") }
        ending(w, "ally") { add(it + "al"); add(it) }
        listOf("es", "s", "ed", "ing", "er", "est", "ly", "ness", "ment", "ful", "less", "able").forEach { suffix ->
            ending(w, suffix) { stem ->
                add(stem)
                add(stem + "e")
                if (stem.length > MIN_STEM && stem[stem.length - 1] == stem[stem.length - 2]) add(stem.dropLast(1))
            }
        }
    }.filter { it.length >= MIN_STEM }

    private inline fun ending(w: String, suffix: String, block: (String) -> Unit) {
        if (w.length > suffix.length + 2 && w.endsWith(suffix)) block(w.dropLast(suffix.length))
    }
}
