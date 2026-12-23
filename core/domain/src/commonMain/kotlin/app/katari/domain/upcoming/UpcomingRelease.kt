package app.katari.domain.upcoming

import tachiyomi.domain.entry.model.EntryStatus
import tachiyomi.domain.entry.service.nextupdate.ExpectedRelease
import tachiyomi.domain.library.model.LibraryItem
import kotlin.time.Instant

/** A library title expected to release something, once however many sources it is merged from. */
data class UpcomingRelease(val item: LibraryItem, val expectedAt: Instant)

/**
 * The titles expected to release something from [from] on, soonest first, by what [expectedReleases] says of their
 * entries. A merged title is expected on the earliest day one of its shown sources is, and one that stopped releasing
 * isn't expected at all. With [includedCategories] only titles in one of them count; titles in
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
            item.memberEntries
                .filter { it.source in item.sourceIds && it.status in RELEASING_STATUSES }
                .mapNotNull { (expectedReleases[it.id] as? ExpectedRelease.On)?.at }
                .filter { it >= from }
                .minOrNull()
                ?.let { UpcomingRelease(item, it) }
        }
        .sortedBy(UpcomingRelease::expectedAt)
}

private val RELEASING_STATUSES = setOf(EntryStatus.ONGOING, EntryStatus.PUBLISHING_FINISHED)
