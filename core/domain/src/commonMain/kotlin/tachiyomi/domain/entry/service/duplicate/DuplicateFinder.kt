package tachiyomi.domain.entry.service.duplicate

import tachiyomi.domain.entry.model.DuplicateEntryCandidate
import tachiyomi.domain.entry.model.DuplicateMatchReason
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.service.DuplicatePreferences
import tachiyomi.domain.library.service.DuplicateTitleExclusions
import java.util.Locale

data class DuplicateConfig(
    val comparesDetails: Boolean,
    val ignoredInTitles: List<Regex>,
)

fun DuplicatePreferences.toDuplicateConfig(): DuplicateConfig {
    return DuplicateConfig(
        comparesDetails = extendedDuplicateDetectionEnabled.get(),
        ignoredInTitles = DuplicateTitleExclusions.compilePatterns(titleExclusionPatterns.get()).map { it.regex },
    )
}

/** A title of the library: [entry] alone, or the merged entry it stands for with its [members]. */
data class LibraryTitle(
    val entry: Entry,
    val members: List<Entry>,
    val count: Long,
)

/**
 * Finds the library titles that look like the same work as another entry: by their names, and by what their pages say
 * once [config] asks for it. [sourceName] is the site a source belongs to, whatever language it is for.
 */
class DuplicateFinder(
    private val config: DuplicateConfig,
    private val sourceName: (Long) -> String,
) {
    /** The titles of [library] that look like [entry], the likeliest first. */
    fun find(entry: Entry, library: List<LibraryTitle>): List<DuplicateEntryCandidate> {
        if (entry.title.isBlank()) return emptyList()
        val current = ComparedEntry(entry)
        return library.mapNotNull { title ->
            title.members
                .mapNotNull { member -> current.matchWith(ComparedEntry(member)) }
                .maxByOrNull(Match::likelihood)
                ?.let { title to it }
        }
            .sortedWith(
                compareByDescending<Pair<LibraryTitle, Match>> { it.second.likelihood }
                    .thenBy { it.first.entry.displayTitle.lowercase(Locale.ROOT) },
            )
            .map { (title, match) -> DuplicateEntryCandidate(title.entry, title.count, match.reasons) }
    }

    private class Match(val likelihood: Double, val reasons: List<DuplicateMatchReason>)

    private inner class ComparedEntry(val entry: Entry) {
        val names = DuplicateEntryNames(entry, config.ignoredInTitles)
        val details by lazy(LazyThreadSafetyMode.NONE) { DuplicateEntryDetails(entry, names.title) }

        fun matchWith(other: ComparedEntry): Match? {
            val name = if (isSamePageAs(other)) DuplicateMatchReason.SamePage else names.matchWith(other.names)
            if (name != null) return Match(NAME_MATCH_LIKELIHOOD, listOf(name))
            if (!config.comparesDetails) return null
            return details.matchWith(other.details)?.let { Match(it.similarity, it.reasons) }
        }

        private fun isSamePageAs(other: ComparedEntry): Boolean {
            return entry.url == other.entry.url &&
                entry.source != other.entry.source &&
                sourceName(entry.source) == sourceName(other.entry.source)
        }
    }

    private companion object {
        // Above any likeness of details, whose two shares add up to 2 at most
        const val NAME_MATCH_LIKELIHOOD = 3.0
    }
}
