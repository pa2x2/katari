package app.katari.entry.interactions.merge

import app.katari.entry.interactions.merge.host.EntryMergeHost
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.domain.entry.model.Entry

internal class EntryMergeNavigationCoordinator(
    private val host: EntryMergeHost,
) : EntryMergeNavigationFeature {
    override suspend fun resolveNavigation(subject: EntryMergeSubject): EntryMergeNavigationProjection {
        val membership = host.profile(subject.profileId).membership(subject.entryId)
        return EntryMergeNavigationProjection(subject, membership?.targetEntryId ?: subject.entryId)
    }

    override fun observeNavigation(subject: EntryMergeSubject): Flow<EntryMergeNavigationProjection> {
        return host.profile(subject.profileId).observeMembership(subject.entryId).map { membership ->
            EntryMergeNavigationProjection(subject, membership?.targetEntryId ?: subject.entryId)
        }
    }

    override suspend fun ownTitle(entry: Entry): String {
        val profile = host.profile(entry.profileId)
        val membership = profile.membership(entry.id)
        val holderId = when (entry.id) {
            membership?.targetEntryId -> membership.swappedEntryId
            membership?.swappedEntryId -> membership.targetEntryId
            else -> null
        } ?: return entry.displayTitle
        val holder = profile.entries(listOf(holderId)).singleOrNull() ?: return entry.displayTitle
        return entry.copy(displayName = holder.displayName).displayTitle
    }
}
