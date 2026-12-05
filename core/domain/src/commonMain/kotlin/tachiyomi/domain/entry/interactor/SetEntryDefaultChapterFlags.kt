package tachiyomi.domain.entry.interactor

import dev.zacsweers.metro.Inject
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.service.chosenMergeKind
import tachiyomi.domain.entry.service.withChosenMergeKind
import tachiyomi.domain.library.service.LibraryPreferences

@Inject
class SetEntryDefaultChapterFlags(
    private val libraryPreferences: LibraryPreferences,
    private val entryRepository: EntryRepository,
) {

    /** Applies the defaults to [entryIds]. A merge's kind isn't a display default, so each entry keeps its own. */
    suspend fun await(entryIds: Collection<Long>) {
        val flags = libraryPreferences.defaultChapterFlags()
        entryIds.forEach { entryId ->
            val mergeKind = entryRepository.getEntryById(entryId)?.chosenMergeKind
            val _ = entryRepository.setChapterFlags(entryId, flags.withChosenMergeKind(mergeKind))
        }
    }

    /** Applies the defaults to [entryIds] and to every entry in the active profile's library. */
    suspend fun awaitWithLibrary(entryIds: Collection<Long>) {
        await(entryIds.toSet() + entryRepository.getFavorites().map { it.id })
    }
}
