package eu.kanade.tachiyomi.ui.main.destination

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.navigation.EntryOpenFeature
import app.katari.entry.interactions.navigation.EntryOpenOptions
import app.katari.entry.interactions.navigation.EntryOpenResult
import dev.zacsweers.metro.Inject
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository

/** Opens the chapter of a [HomeDestination.Chapter] in its reader or player, over the home the platform has shown. */
@Inject
class HomeChapterOpener(
    private val entryRepository: EntryRepository,
    private val entryChapterRepository: EntryChapterRepository,
    private val entryOpenFeature: EntryOpenFeature,
) {
    /**
     * False when the chapter or one of its entries is gone, or the chapter doesn't open, which the platform tells the
     * user of. [options] are the platform's own, such as Android's task flags.
     */
    suspend fun open(
        context: PlatformContext,
        destination: HomeDestination.Chapter,
        options: EntryOpenOptions = EntryOpenOptions(),
    ): Boolean {
        val entry = entryRepository.getEntryById(destination.entryId, destination.profileId) ?: return false
        val owner = entryRepository.getEntryById(destination.ownerEntryId, destination.profileId) ?: return false
        val chapter = entryChapterRepository.getChapterById(destination.chapterId)
            ?.takeIf { it.entryId == owner.id }
            ?: return false
        return entryOpenFeature.open(
            context = context,
            entry = entry,
            chapter = chapter,
            options = options.copy(ownerEntryId = destination.ownerEntryId),
        ) == EntryOpenResult.Opened
    }
}
