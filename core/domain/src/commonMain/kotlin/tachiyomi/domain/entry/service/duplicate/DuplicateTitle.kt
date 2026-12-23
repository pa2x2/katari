package tachiyomi.domain.entry.service.duplicate

import java.util.Locale

/** One of the names an entry goes by, as it is compared with another entry's. */
internal class DuplicateTitle(
    val text: String,
    ignored: List<Regex>,
) {
    val lowercase: String = text.lowercase(Locale.ROOT).trim()

    /** The name without the parts [ignored] matches, its punctuation and its case; blank when nothing is left. */
    val normalized: String

    /** The numbers in the ignored parts: "[TV-1]" and "[TV-2]" after the same name tell two seasons apart. */
    private val ignoredNumbers: Set<String>

    init {
        val numbers = mutableSetOf<String>()
        val kept = ignored.fold(text) { current, pattern ->
            current.replace(pattern) { match ->
                NUMBER.findAll(match.value).mapTo(numbers, MatchResult::value)
                " "
            }
        }
        normalized = kept.lowercase(Locale.ROOT)
            .replace(CHAPTER_REFERENCE, " ")
            .toComparableText()
        ignoredNumbers = numbers
    }

    fun isSameAs(other: DuplicateTitle): Boolean {
        return normalized.isNotEmpty() &&
            normalized == other.normalized &&
            (ignoredNumbers.isEmpty() || other.ignoredNumbers.isEmpty() || ignoredNumbers == other.ignoredNumbers)
    }

    private companion object {
        val NUMBER = Regex("""\d+""")
        val CHAPTER_REFERENCE = Regex("""((- часть|- глава) \d*)""")
    }
}

/** The letters and digits of a lowercase text, its words one space apart. */
internal fun String.toComparableText(): String {
    return replace(NON_TEXT, " ").replace(CONSECUTIVE_SPACES, " ").trim()
}

private val NON_TEXT = Regex("[^\\p{L}0-9 ]")
private val CONSECUTIVE_SPACES = Regex(" +")
