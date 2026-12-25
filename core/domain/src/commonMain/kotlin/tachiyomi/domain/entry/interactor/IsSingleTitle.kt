package tachiyomi.domain.entry.interactor

import dev.zacsweers.metro.Inject
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.service.EntryChildOwnershipResolutionPort

/** Whether an entry is a title that is always one chapter. Merged with others, it is a series as any other. */
@Inject
class IsSingleTitle(
    private val childOwnership: EntryChildOwnershipResolutionPort,
) {
    suspend fun await(entry: Entry): Boolean = entry.singleChapter &&
        childOwnership.resolveChildOwnership(entry.profileId, entry.id).orderedOwners.size <= 1
}
