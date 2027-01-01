package eu.kanade.domain.extension.usage

import eu.kanade.domain.source.model.SourceFeed
import eu.kanade.tachiyomi.extension.model.Extension

/** What the profiles have from an installed extension. A profile with nothing of a kind is left out of its map. */
data class ExtensionUsage(
    /** How many library titles, by profile ID. */
    val titlesByProfile: Map<Long, Long> = emptyMap(),
    val feedsByProfile: Map<Long, List<SourceFeed>> = emptyMap(),
    /** Epoch milliseconds when something from it was last read in any profile; null when nothing was. */
    val lastReadAt: Long? = null,
) {
    /** One profile using it is enough, whichever is open. */
    val isUsed: Boolean
        get() = titlesByProfile.isNotEmpty() || feedsByProfile.isNotEmpty()

    val titleCount: Long
        get() = titlesByProfile.values.sum()
}

/** What the profiles have from every source, out of which an extension's [ExtensionUsage] is put together. */
data class SourceUsages(
    private val titles: Map<Long, Map<Long, Long>>,
    private val feedsByProfile: Map<Long, List<SourceFeed>>,
    private val lastRead: Map<Long, Long>,
) {
    fun of(extension: Extension.Loaded): ExtensionUsage {
        val sourceIds = extension.sources.mapTo(HashSet()) { it.id }
        return ExtensionUsage(
            titlesByProfile = extension.libraryCountsByProfile(titles),
            feedsByProfile = feedsByProfile
                .mapValues { (_, feeds) -> feeds.filter { it.sourceId in sourceIds } }
                .filterValues { it.isNotEmpty() },
            lastReadAt = sourceIds.mapNotNull(lastRead::get).maxOrNull(),
        )
    }

    /** The sources of [extension] the library of [profileId] has titles from. */
    fun sourcesWithTitles(extension: Extension.Loaded, profileId: Long): List<Long> =
        extension.sources.map { it.id }.distinct().filter { profileId in titles[it].orEmpty() }
}

/**
 * How many library entries each profile has from this extension, by profile ID, out of [counts], the library's entries
 * by source and profile. None for an extension that isn't loaded: it provides no sources, so its titles aren't known.
 */
fun Extension.Installed.libraryCountsByProfile(counts: Map<Long, Map<Long, Long>>): Map<Long, Long> =
    (this as? Extension.Loaded)?.sources.orEmpty()
        .mapNotNull { counts[it.id] }
        .flatMap { it.entries }
        .groupingBy { it.key }
        .fold(0L) { total, entry -> total + entry.value }
