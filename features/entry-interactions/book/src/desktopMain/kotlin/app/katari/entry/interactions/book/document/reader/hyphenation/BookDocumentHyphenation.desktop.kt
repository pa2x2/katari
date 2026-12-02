package app.katari.entry.interactions.book.document.reader.hyphenation

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

internal actual val LAYOUT_SHOWS_SOFT_HYPHENS: Boolean = false

internal actual fun softHyphenOffsets(text: String, languageTag: String?): IntArray =
    HyphenationPatterns.softHyphenOffsets(text, languageTag)

/**
 * Hyphenates with hyph-utf8's patterns, which `tools/hyphenation-patterns` copies into this module's resources with
 * `languages.tsv`: a language tag, the pattern file for it and the letters a break keeps before and after it. A tag
 * takes the file of its longest listed prefix, so `de-AT` hyphenates as `de`.
 */
private object HyphenationPatterns {
    private val languages: Map<String, PatternFile> by lazy {
        resource("languages.tsv").orEmpty().lines().filter(String::isNotBlank).associate { line ->
            val (tag, name, left, right) = line.split('\t')
            tag to PatternFile(name, left.toInt(), right.toInt())
        }
    }

    // Loaded once per pattern file; the words a reader turns pages through repeat, so their breaks are kept too.
    private val hyphenators = ConcurrentHashMap<PatternFile, CachingHyphenator>()

    fun softHyphenOffsets(text: String, languageTag: String?): IntArray {
        val tag = (languageTag ?: Locale.getDefault().toLanguageTag()).lowercase(Locale.ROOT)
        val file = generateSequence(tag) { it.substringBeforeLast('-', "").ifEmpty { null } }
            .firstNotNullOfOrNull(languages::get)
            ?: return NO_OFFSETS
        val hyphenator = hyphenators.computeIfAbsent(file, ::CachingHyphenator)
        val locale = Locale.forLanguageTag(tag)
        val offsets = mutableListOf<Int>()
        var start = 0
        while (start < text.length) {
            if (!text[start].isWordCharacter()) {
                start++
                continue
            }
            var end = start
            while (end < text.length && text[end].isWordCharacter()) end++
            val word = text.substring(start, end)
            val lowercase = word.lowercase(locale)
            // A word with soft hyphens of the book's own breaks only there; one whose lowercase has another length,
            // such as with a dotted capital I, would put the breaks it finds at other letters.
            if (SOFT_HYPHEN !in word && lowercase.length == word.length) {
                hyphenator.breaks(lowercase).forEach { offsets += start + it }
            }
            start = end
        }
        return offsets.toIntArray()
    }

    private fun Char.isWordCharacter(): Boolean = isLetter() || this == SOFT_HYPHEN || when (Character.getType(this)) {
        Character.NON_SPACING_MARK.toInt(),
        Character.COMBINING_SPACING_MARK.toInt(),
        Character.ENCLOSING_MARK.toInt(),
        -> true
        else -> false
    }

    private data class PatternFile(val name: String, val leftMin: Int, val rightMin: Int)

    private class CachingHyphenator(file: PatternFile) {
        private val hyphenator = LiangHyphenator(
            patterns = resource("hyph-${file.name}.pat.txt").orEmpty(),
            exceptions = resource("hyph-${file.name}.hyp.txt").orEmpty(),
            leftMin = file.leftMin,
            rightMin = file.rightMin,
        )
        private val words = object : LinkedHashMap<String, IntArray>(WORD_CACHE_SIZE, 0.75f, true) {
            override fun removeEldestEntry(eldest: Map.Entry<String, IntArray>) = size > WORD_CACHE_SIZE
        }

        fun breaks(word: String): IntArray = synchronized(words) { words.getOrPut(word) { hyphenator.breaks(word) } }
    }

    private fun resource(name: String): String? =
        HyphenationPatterns::class.java.getResourceAsStream("$RESOURCES/$name")?.use {
            it.readBytes().decodeToString()
        }
}

private const val RESOURCES = "/app/katari/entry/interactions/book/hyphenation"
private const val WORD_CACHE_SIZE = 20_000
private val NO_OFFSETS = IntArray(0)
