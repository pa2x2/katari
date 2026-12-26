package app.katari.sync.host

import app.katari.entry.interactions.library.membership.EntryLibraryAddRequest
import app.katari.entry.interactions.library.membership.EntryLibraryAddResult
import app.katari.entry.interactions.library.membership.EntryLibraryCategorySelection
import app.katari.entry.interactions.library.membership.EntryLibraryDuplicatePolicy
import app.katari.entry.interactions.library.membership.EntryLibraryMembershipFeature
import app.katari.entry.interactions.source.EntrySourceRefreshFeature
import app.katari.entry.interactions.source.EntrySourceRefreshRequest
import app.katari.entry.interactions.source.EntrySourceRefreshResult
import app.katari.profiles.core.ProfileConstants
import app.katari.profiles.core.ProfileDatabase
import app.katari.sync.client.localsource.LocalTitleLibrary
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.interactor.NetworkToLocalEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.source.local.server.LocalTitleKey

/**
 * Adds local titles to a library as the person does from Browse, with the categories new titles get by themselves. A
 * title in the library lists its chapters afterwards, which downloading them takes.
 */
@Inject
@ContributesBinding(AppScope::class)
class AppLocalTitleLibrary(
    private val profiles: ProfileDatabase,
    private val entries: EntryRepository,
    private val chapters: EntryChapterRepository,
    private val networkToLocalEntry: NetworkToLocalEntry,
    private val refresh: EntrySourceRefreshFeature,
    private val membership: EntryLibraryMembershipFeature,
) : LocalTitleLibrary {
    override suspend fun add(title: LocalTitleKey, profileUuid: String): Boolean {
        val inLibrary = profiles.getProfiles().firstNotNullOfOrNull { profile ->
            find(title, profile.id)?.takeIf { it.favorite }
        }
        // One added from Browse lists no chapters until it is opened
        if (inLibrary != null) return hasChapters(inLibrary) || refresh(inLibrary)
        val profileId = profiles.getProfileByUuid(profileUuid)?.id ?: ProfileConstants.DEFAULT_PROFILE_ID
        val entry = find(title, profileId) ?: networkToLocalEntry(title.toEntry(), profileId)
        // First, as a title in the library keeps the name it joined with
        return refresh(entry) && add(entries.getEntryById(entry.id, profileId) ?: return false)
    }

    private suspend fun hasChapters(entry: Entry) = chapters.getChaptersByEntryIdAwait(entry.id).isNotEmpty()

    private suspend fun refresh(entry: Entry) =
        refresh.refresh(EntrySourceRefreshRequest(entry, manual = false)) is EntrySourceRefreshResult.Refreshed

    private suspend fun add(
        entry: Entry,
        categories: EntryLibraryCategorySelection = EntryLibraryCategorySelection.ResolveDefault,
    ): Boolean {
        val request = EntryLibraryAddRequest(entry, EntryLibraryDuplicatePolicy.ALLOW, categories)
        return when (val result = membership.add(request)) {
            is EntryLibraryAddResult.Added, is EntryLibraryAddResult.AlreadyInLibrary -> true
            is EntryLibraryAddResult.DuplicateCandidates -> false
            // Nobody is there to be asked
            is EntryLibraryAddResult.CategorySelectionRequired ->
                add(entry, EntryLibraryCategorySelection.Selected(emptyList()))
            is EntryLibraryAddResult.Failed -> {
                logcat(LogPriority.ERROR, result.cause) { "A local title couldn't join the library" }
                false
            }
        }
    }

    private suspend fun find(title: LocalTitleKey, profileId: Long): Entry? =
        entries.getEntryByUrlAndSourceId(title.folder, LOCAL_SOURCE_ID, title.type, profileId)

    private fun LocalTitleKey.toEntry() =
        Entry.create().copy(source = LOCAL_SOURCE_ID, url = folder, title = folder, type = type)
}
