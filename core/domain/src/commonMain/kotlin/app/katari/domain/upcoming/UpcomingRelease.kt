package app.katari.domain.upcoming

import tachiyomi.domain.entry.service.nextupdate.ExpectedRelease
import tachiyomi.domain.library.model.LibraryItem
import kotlin.time.Instant

/** A library title expected to release something, once however many sources it is merged from. */
data class UpcomingRelease(val item: LibraryItem, val expectedAt: Instant)

/**
 * What to expect of the title by what [expectedReleases] says of its entries. A merged one is expected on the earliest
 * day from [from] on that one of its shown sources is, or else the last day one was; it stopped once all of them did.
 */
fun LibraryItem.expectedRelease(from: Instant, expectedReleases: Map<Long, ExpectedRelease>): ExpectedRelease? {
    val ofShownSources = memberEntries.filter { it.source in sourceIds }.mapNotNull { expectedReleases[it.id] }
    val days = ofShownSources.filterIsInstance<ExpectedRelease.On>()
    return days.filter { it.at >= from }.minByOrNull(ExpectedRelease.On::at)
        ?: days.maxByOrNull(ExpectedRelease.On::at)
        ?: ofShownSources.filterIsInstance<ExpectedRelease.Stopped>().maxByOrNull(
            ExpectedRelease.Stopped::lastReleaseAt,
        )
}

/**
 * The titles expected to release something from [from] on, soonest first, by what [expectedReleases] says of their
 * entries. With [includedCategories] only titles in one of them count; titles in
 * [excludedCategories] never do.
 */
fun List<LibraryItem>.upcomingReleases(
    from: Instant,
    expectedReleases: Map<Long, ExpectedRelease>,
    includedCategories: Collection<Long>,
    excludedCategories: Collection<Long>,
): List<UpcomingRelease> {
    return filter { item ->
        (includedCategories.isEmpty() || item.categories.any { it in includedCategories }) &&
            item.categories.none { it in excludedCategories }
    }
        .mapNotNull { item ->
            (item.expectedRelease(from, expectedReleases) as? ExpectedRelease.On)
                ?.takeIf { it.at >= from }
                ?.let { UpcomingRelease(item, it.at) }
        }
        .sortedBy(UpcomingRelease::expectedAt)
}
