package tachiyomi.domain.entry.service.duplicate

import tachiyomi.domain.entry.model.DuplicateMatchReason
import tachiyomi.domain.entry.model.Entry

/** Every name an entry goes by, and whether another entry goes by one of them too. */
internal class DuplicateEntryNames(entry: Entry, ignored: List<Regex>) {
    val title = DuplicateTitle(entry.title, ignored)

    private val givenAlternatives = entry.alternativeTitles.map { DuplicateTitle(it, ignored) }
    private val all = listOf(title) + givenAlternatives +
        (listOfNotNull(entry.displayName) + namesListedIn(entry.description.orEmpty()))
            .map { DuplicateTitle(it, ignored) }

    fun matchWith(other: DuplicateEntryNames): DuplicateMatchReason? {
        if (title.isSameAs(other.title) || title.lowercase in other.title.lowercase) return DuplicateMatchReason.Title
        val shared = when {
            other.goesBy(title) || goesBy(other.title) -> title
            else -> all.firstOrNull(other::goesBy) ?: containedIn(other)
        }
        return shared?.let { DuplicateMatchReason.OtherName(it.text) }
    }

    private fun goesBy(name: DuplicateTitle): Boolean = all.any(name::isSameAs)

    private fun containedIn(other: DuplicateEntryNames): DuplicateTitle? {
        val otherGiven = other.givenAlternatives + other.title
        return other.givenAlternatives.firstOrNull { title.lowercase in it.lowercase }
            // The other names include short ones, such as initials, which turn up inside unrelated titles
            ?: givenAlternatives.firstOrNull { name ->
                name.lowercase.length >= CONTAINED_NAME_MIN_LENGTH &&
                    otherGiven.any { name.lowercase in it.lowercase }
            }
    }

    private companion object {
        const val CONTAINED_NAME_MIN_LENGTH = 6
    }
}
