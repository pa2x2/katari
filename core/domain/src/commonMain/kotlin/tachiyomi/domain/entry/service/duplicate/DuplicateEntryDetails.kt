package tachiyomi.domain.entry.service.duplicate

import com.aallam.similarity.NormalizedLevenshtein
import tachiyomi.domain.entry.model.DuplicateMatchReason
import tachiyomi.domain.entry.model.Entry
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** What an entry's page says about it beside its names, and whether another entry's says much the same. */
internal class DuplicateEntryDetails(entry: Entry, private val title: DuplicateTitle) {
    private val titleWords = title.normalized.wordsOf(minLength = 2) - COMMON_TITLE_WORDS
    private val descriptionWords = entry.description.orEmpty().lowercase(Locale.ROOT).toComparableText()
        .wordsOf(minLength = 4)
    private val creators = listOfNotNull(entry.author, entry.artist)
        .map { it.lowercase(Locale.ROOT).toComparableText() }
        .filter(String::isNotEmpty)
        .toSet()

    fun matchWith(other: DuplicateEntryDetails): DetailsMatch? {
        val titleSimilarity = titleSimilarity(other)
        val descriptionSimilarity = descriptionSimilarity(other)
        val sameCreator = creators.any { creator -> other.creators.any { isSameCreator(creator, it) } }
        val otherCreator = !sameCreator && creators.isNotEmpty() && other.creators.isNotEmpty()

        val sameTitle = titleSimilarity >= SAME_TITLE && !otherCreator
        val sameDescription = descriptionSimilarity >= SAME_DESCRIPTION
        if (!sameTitle && !sameDescription) return null

        return DetailsMatch(
            similarity = titleSimilarity + descriptionSimilarity,
            reasons = listOfNotNull(
                DuplicateMatchReason.Title.takeIf { sameTitle },
                DuplicateMatchReason.Description.takeIf { sameDescription },
                DuplicateMatchReason.Author.takeIf { sameCreator },
            ),
        )
    }

    private fun titleSimilarity(other: DuplicateEntryDetails): Double {
        return max(
            levenshtein.similarity(title.normalized, other.title.normalized),
            sharedShare(titleWords, other.titleWords),
        )
    }

    private fun descriptionSimilarity(other: DuplicateEntryDetails): Double {
        if (min(descriptionWords.size, other.descriptionWords.size) < DESCRIPTION_MIN_WORDS) return 0.0
        return sharedShare(descriptionWords, other.descriptionWords)
    }

    /** How much of both word lists together is in each of them, from 0 to 1. */
    private fun sharedShare(words: Set<String>, others: Set<String>): Double {
        if (words.isEmpty() || others.isEmpty()) return 0.0
        return 2.0 * words.count(others::contains) / (words.size + others.size)
    }

    private fun isSameCreator(creator: String, other: String): Boolean {
        // Sites disagree on whether the family name goes first
        return creator.split(' ').toSet() == other.split(' ').toSet() ||
            levenshtein.similarity(creator, other) >= SAME_CREATOR
    }

    private companion object {
        val levenshtein = NormalizedLevenshtein()
        const val SAME_TITLE = 0.85
        const val SAME_DESCRIPTION = 0.6
        const val SAME_CREATOR = 0.9

        // Shorter ones are often a line of facts, which a source repeats on many titles
        const val DESCRIPTION_MIN_WORDS = 20

        val COMMON_TITLE_WORDS = setOf("an", "and", "at", "for", "from", "in", "of", "on", "or", "the", "to", "with")
    }
}

/** How alike two entries' details are, for the order they are listed in, and what about them is. */
internal class DetailsMatch(val similarity: Double, val reasons: List<DuplicateMatchReason>)

private fun String.wordsOf(minLength: Int): Set<String> = split(' ').filterTo(hashSetOf()) { it.length >= minLength }
