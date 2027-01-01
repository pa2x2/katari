package app.katari.textsearch

import com.aallam.similarity.OptimalStringAlignment
import java.text.Normalizer
import java.util.Locale

/** How a searched word was found, the best way first. */
internal enum class WordMatch {
    WordStart,
    InsideWord,
    Mistyped,
}

/**
 * A name or description that a search field looks through, one [searchWords] word at a time. Making one is
 * most of the work, so a long list keeps its texts from one key to the next.
 */
internal class SearchedText(text: String) {
    private val words = text.searchWords()

    /**
     * How [word], one of the query's [searchWords], is found here; null when it isn't. [allowTypos] is for a second look
     * once the whole search found nothing: next to real matches, "lock" would find "look" too.
     */
    fun match(word: String, allowTypos: Boolean): WordMatch? = when {
        words.any { it.startsWith(word) } || isWrittenApart(word) -> WordMatch.WordStart
        words.any { it.contains(word) } -> WordMatch.InsideWord
        allowTypos && words.any { it.isLike(word) } -> WordMatch.Mistyped
        else -> null
    }

    /**
     * Whether words here that follow each other make up [word], as "Wi-Fi" does "wifi". Only whole ones count, or
     * "theme" would find "the menu".
     */
    private fun isWrittenApart(word: String): Boolean = words.indices.any { first ->
        var rest = word
        var next = first
        while (rest.isNotEmpty() && next < words.size && rest.startsWith(words[next])) {
            rest = rest.removePrefix(words[next++])
        }
        rest.isEmpty()
    }
}

/**
 * The words a search compares, for the query and the searched text alike: without case, accents, punctuation and what
 * is often left out when typing Arabic, its vowel marks and hamzas. Other marks stay, since they are vowels in languages
 * such as Hindi and tell Japanese sounds apart.
 */
internal fun String.searchWords(): List<String> = Normalizer
    .normalize(lowercase(Locale.ROOT), Normalizer.Form.NFKD)
    .replace(accents, "")
    .replace(lettersWithoutDecomposition) { PLAIN_LETTERS.getValue(it.value) }
    .split(wordSeparators)
    .filter { it.isNotEmpty() }

/**
 * Whether this word is [typed] but for a typo or two, or its beginning is, as while [typed] is still being typed. The
 * beginning doesn't count for a short word, which is close to too many: "wifi" would find "Wikidata".
 */
private fun String.isLike(typed: String): Boolean {
    val typos = when {
        typed.length < MIN_LENGTH_FOR_TYPO -> return false
        typed.length < MIN_LENGTH_FOR_TWO_TYPOS -> 1
        else -> 2
    }
    if (typed.length < MIN_LENGTH_FOR_TYPO_IN_BEGINNING) return typoCounter.distance(typed, this) <= typos
    return (typed.length - typos..minOf(length, typed.length + typos))
        .any { typoCounter.distance(typed, take(it)) <= typos }
}

private const val MIN_LENGTH_FOR_TYPO = 4
private const val MIN_LENGTH_FOR_TYPO_IN_BEGINNING = 5
private const val MIN_LENGTH_FOR_TWO_TYPOS = 8

/** Counts two swapped letters as one typo. */
private val typoCounter = OptimalStringAlignment()

// Latin accents, then Arabic marks and the stroke that only lengthens an Arabic word
private val accents = Regex("[\\u0300-\\u036f\\u064b-\\u065f\\u0670\\u0640]+")
private val wordSeparators = Regex("[^\\p{L}\\p{M}\\p{N}]+")

/** Letters that Unicode doesn't take apart into a plain one and an accent, but that people type as the plain one. */
private val PLAIN_LETTERS =
    mapOf("ł" to "l", "đ" to "d", "ø" to "o", "ı" to "i", "ß" to "ss", "ة" to "ه", "ى" to "ي")
private val lettersWithoutDecomposition = Regex("[${PLAIN_LETTERS.keys.joinToString("")}]")
