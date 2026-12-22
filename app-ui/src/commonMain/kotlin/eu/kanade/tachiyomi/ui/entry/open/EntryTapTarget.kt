package eu.kanade.tachiyomi.ui.entry.open

import app.katari.core.common.CustomPreferences
import app.katari.core.common.SingleTitleOpening
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.navigation.EntryOpenFeature
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.service.EntryChildOwnershipResolutionPort
import tachiyomi.domain.source.service.SourceManager

/** What a tap on a title opens. */
sealed interface EntryTapTarget {
    data object Details : EntryTapTarget

    /** The only chapter of a title that is always one chapter. */
    data class Content(val chapter: EntryChapter) : EntryTapTarget

    /** Its content too, once its source has said what the chapter is. */
    data object UnfetchedContent : EntryTapTarget
}

/**
 * A title that is always one chapter opens its content, unless the person chose its details for its source or only its
 * details page can help, by offering to install its missing extension. One merged with other titles is a series, and
 * opens its details as every series does.
 */
@Inject
class GetEntryTapTarget(
    private val getEntry: GetEntry,
    private val chapterRepository: EntryChapterRepository,
    private val childOwnership: EntryChildOwnershipResolutionPort,
    private val openFeature: EntryOpenFeature,
    private val sourceManager: SourceManager,
    private val downloads: EntryDownloadRuntimeFeature,
    private val customPreferences: CustomPreferences,
) {
    suspend fun await(entryId: Long): EntryTapTarget {
        val entry = getEntry.await(entryId) ?: return EntryTapTarget.Details
        if (!entry.singleChapter || !openFeature.isApplicable(entry.type)) return EntryTapTarget.Details
        if (customPreferences.singleTitleOpening(entry.source) == SingleTitleOpening.DETAILS) {
            return EntryTapTarget.Details
        }
        if (entry.isMerged()) return EntryTapTarget.Details
        val chapter = chapterRepository.getChaptersByEntryIdAwait(entryId).firstOrNull()
        if (isSourceMissing(entry.source) && (chapter == null || !downloads.isDownloaded(entry, chapter))) {
            return EntryTapTarget.Details
        }
        return if (chapter == null) EntryTapTarget.UnfetchedContent else EntryTapTarget.Content(chapter)
    }

    private suspend fun isSourceMissing(source: Long): Boolean {
        val _ = sourceManager.isInitialized.first { it }
        return sourceManager.get(source) == null
    }

    private suspend fun Entry.isMerged(): Boolean =
        childOwnership.resolveChildOwnership(profileId, id).orderedOwners.size > 1
}
