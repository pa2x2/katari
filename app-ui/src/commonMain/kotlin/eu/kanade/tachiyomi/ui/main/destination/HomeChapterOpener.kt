package eu.kanade.tachiyomi.ui.main.destination

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.navigation.EntryOpenFeature
import app.katari.entry.interactions.navigation.EntryOpenOptions
import app.katari.entry.interactions.navigation.EntryOpenResult
import dev.zacsweers.metro.Inject
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository

/** Opens the chapter of a [HomeDestination.Chapter] in its reader or player, over the home. */
@Inject
class HomeChapterOpener(
    private val entryRepository: EntryRepository,
    private val entryChapterRepository: EntryChapterRepository,
    private val entryOpenFeature: EntryOpenFeature,
) {
    /**
     * Opens it in [profileId], the profile the home shows. False when the chapter or one of its entries is gone, or the
     * chapter doesn't open.
     */
    suspend fun open(
        context: PlatformContext,
        destination: HomeDestination.Chapter,
        profileId: Long,
    ): Boolean {
        val entry = entryRepository.getEntryById(destination.entryId, profileId) ?: return false
        val owner = entryRepository.getEntryById(destination.ownerEntryId, profileId) ?: return false
        val chapter = entryChapterRepository.getChapterById(destination.chapterId)
            ?.takeIf { it.entryId == owner.id }
            ?: return false
        return entryOpenFeature.open(
            context = context,
            entry = entry,
            chapter = chapter,
            options = EntryOpenOptions(ownerEntryId = destination.ownerEntryId),
        ) == EntryOpenResult.Opened
    }
}
