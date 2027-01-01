package eu.kanade.tachiyomi.ui.entry.downloads

import androidx.compose.runtime.mutableStateMapOf
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryBulkDownloadAction
import app.katari.entry.interactions.download.EntryBulkDownloadActionType
import app.katari.entry.interactions.download.EntryBulkDownloadRequest
import app.katari.entry.interactions.download.EntryBulkDownloadResolutionResult
import app.katari.entry.interactions.download.EntryDownloadActionFeature
import app.katari.entry.interactions.download.EntryDownloadActionRequest
import app.katari.entry.interactions.download.EntryDownloadCancellationResult
import app.katari.entry.interactions.download.EntryDownloadOptionSelection
import app.katari.entry.interactions.download.EntryDownloadOptions
import app.katari.entry.interactions.download.EntryDownloadOptionsFeature
import app.katari.entry.interactions.download.EntryDownloadOptionsResolution
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import app.katari.entry.interactions.download.sampleProgress
import app.katari.presentation.kit.feedback.SnackbarHostState
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.presentation.entry.DownloadAction
import eu.kanade.presentation.entry.chapterwork.toWorkItems
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.EntryDownloadChoices
import eu.kanade.presentation.entry.components.toChoices
import eu.kanade.tachiyomi.ui.download.DownloadFailureMessages
import eu.kanade.tachiyomi.ui.entry.EntryStateAccess
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterSelection
import eu.kanade.tachiyomi.ui.entry.deletion.ChapterDeletion
import eu.kanade.tachiyomi.ui.entry.library.EntryLibraryModel
import eu.kanade.tachiyomi.ui.entry.members.EntryMembers
import eu.kanade.tachiyomi.ui.entry.olderchapters.EntryOlderChapters
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.resubscribeOnFailure
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.service.EntryChapterFilters
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.source.local.server.FilePlace
import tachiyomi.source.local.server.LocalTitlePlaces
import kotlin.time.Duration.Companion.milliseconds

/**
 * The downloads of an entry screen's chapters: their states and progress on the list, queueing them, through the
 * download options sheet when the entry's type has options, and cancelling or deleting them.
 */
@AssistedInject
class EntryChapterDownloads(
    @Assisted private val scope: CoroutineScope,
    @Assisted private val context: PlatformContext,
    @Assisted private val snackbarHostState: SnackbarHostState,
    @Assisted private val state: EntryStateAccess,
    @Assisted private val members: EntryMembers,
    @Assisted private val selection: EntryChapterSelection,
    @Assisted private val library: EntryLibraryModel,
    @Assisted private val deletion: ChapterDeletion,
    private val downloadRuntime: EntryDownloadRuntimeFeature,
    private val entryDownloadActionFeature: EntryDownloadActionFeature,
    private val entryDownloadOptionsFeature: EntryDownloadOptionsFeature,
    private val entryRepository: EntryRepository,
    private val olderChapters: EntryOlderChapters,
    private val failureMessages: DownloadFailureMessages,
    private val titlePlaces: LocalTitlePlaces,
) {

    @AssistedFactory
    fun interface Factory {
        fun create(
            scope: CoroutineScope,
            context: PlatformContext,
            snackbarHostState: SnackbarHostState,
            state: EntryStateAccess,
            members: EntryMembers,
            selection: EntryChapterSelection,
            library: EntryLibraryModel,
            deletion: ChapterDeletion,
        ): EntryChapterDownloads
    }

    private val optionsSheetState = MutableStateFlow<EntryDownloadOptionsSheet?>(null)
    val optionsSheet: StateFlow<EntryDownloadOptionsSheet?> = optionsSheetState.asStateFlow()

    /** Lists the open sheet's options, for as long as more becomes known about them. */
    private var optionsJob: Job? = null

    // Progress ticks often, so only the download indicators that read it recompose instead of every tick rebuilding
    // the chapter list
    private val downloadProgress = mutableStateMapOf<Long, Int>()

    // Worded as it arrives, since the words can depend on the connection there was then
    private val downloadFailures = mutableStateMapOf<Long, String>()

    private val isFavorited: Boolean
        get() = state.loaded?.entry?.favorite ?: false

    init {
        scope.launchIO {
            downloadRuntime.statusUpdates()
                .filter { download ->
                    state.loaded?.containsChapter(download) == true
                }
                // Each tick looks up its chapter row, and the progress shown needn't move more often than this
                .sampleProgress(200.milliseconds)
                .resubscribeOnFailure(this@EntryChapterDownloads)
                .collect(::updateDownloadState)
        }
    }

    fun progress(chapterId: Long): Int = downloadProgress[chapterId] ?: 0

    /** Why the chapter's download failed; null unless it did. */
    fun failure(chapterId: Long): String? = downloadFailures[chapterId]

    /** [chapters] of [entry] or its members as list items, with their download states. */
    suspend fun chapterItems(chapters: List<EntryChapter>, entry: Entry): List<EntryChapterList.Item> {
        val entriesById = mutableMapOf(entry.id to entry)
        val downloadStatuses = mutableMapOf<Long, EntryDownloadStatus>()
        val filePlaces = mutableMapOf<Long, FilePlace>()
        chapters.groupBy { it.entryId }.forEach { (entryId, memberChapters) ->
            val chapterEntry = entriesById[entryId]
                ?: (entryRepository.getEntryById(entryId) ?: entry).also { entriesById[entryId] = it }
            downloadRuntime.statuses(chapterEntry, memberChapters)?.let(downloadStatuses::putAll)
            if (chapterEntry.source == LOCAL_SOURCE_ID) filePlaces += filePlaces(chapterEntry, memberChapters)
        }
        return chapters.map { chapter ->
            val chapterEntry = entriesById.getValue(chapter.entryId)
            val download = downloadStatuses[chapter.id]
                ?: EntryDownloadStatus(chapterEntry.type, chapter.id, EntryDownloadState.NOT_DOWNLOADED)
            updateDownloadDetails(download)

            EntryChapterList.Item(
                chapter = chapter,
                entry = chapterEntry,
                downloadState = download.state,
                selected = selection.isSelected(chapter.id),
                place = filePlaces[chapter.id],
            )
        }.toPersistentList()
    }

    /** Where the files of [chapters] are; empty while the local title [entry] has every one of its own here. */
    private fun filePlaces(entry: Entry, chapters: List<EntryChapter>): Map<Long, FilePlace> {
        val places = chapters.associate { chapter ->
            chapter.id to (titlePlaces.chapter(entry.type, chapter.url) ?: FilePlace.Own(sizeOfOther = null))
        }
        return places.takeIf { it.values.any { place -> place != FilePlace.Own(sizeOfOther = null) } }.orEmpty()
    }

    fun start(items: List<EntryChapterList.Item>, startNow: Boolean) {
        val loaded = state.loaded ?: return
        if (items.isEmpty()) return

        if (!entryDownloadOptionsFeature.isApplicable(loaded.entry.type)) {
            queue(items, startNow)
            return
        }

        optionsSheetState.value = EntryDownloadOptionsSheet(items = items, startNow = startNow, choices = null)
        optionsJob?.cancel()
        optionsJob = scope.launchIO {
            entryDownloadOptionsFeature.resolve(
                context,
                items.first().entry,
                items.first().chapter,
                selection = null,
            ).collect { resolution ->
                when (resolution) {
                    is EntryDownloadOptionsResolution.Resolved -> optionsSheetState.update { sheet ->
                        if (sheet == null || sheet.items.map { it.id } != items.map { it.id }) return@update sheet
                        sheet.listing(resolution.options, reload = null)
                    }
                    EntryDownloadOptionsResolution.ContextuallyUnavailable,
                    EntryDownloadOptionsResolution.Inapplicable,
                    -> {
                        var stillCurrent = false
                        optionsSheetState.update { sheet ->
                            if (sheet == null || sheet.items.map { it.id } != items.map { it.id }) return@update sheet
                            stillCurrent = true
                            null
                        }
                        if (stillCurrent) queue(items, startNow)
                    }
                }
            }
        }
    }

    fun selectOption(groupKey: String, optionKey: String?) {
        var listing: Pair<EntryDownloadOptionsSheet, EntryDownloadChoices.Reload>? = null
        optionsSheetState.update { sheet ->
            val choices = sheet?.choices ?: return@update sheet
            val picked = choices.pick(groupKey, optionKey)
            listing = picked.reload?.takeIf { it != choices.reload }?.let { sheet to it }
            sheet.copy(choices = picked)
        }
        val (sheet, reload) = listing ?: return
        optionsJob?.cancel()
        optionsJob = scope.launchIO {
            entryDownloadOptionsFeature.resolve(
                context,
                sheet.items.first().entry,
                sheet.items.first().chapter,
                EntryDownloadOptionSelection(reload.picks),
            ).collect { resolution ->
                // The sheet opened with options, so getting none now means the source couldn't list them.
                val options = (resolution as? EntryDownloadOptionsResolution.Resolved)?.options
                    ?: EntryDownloadOptions(groups = emptyList(), listingFailed = true)
                optionsSheetState.update { current ->
                    if (current == null || current.items != sheet.items) current else current.listing(options, reload)
                }
            }
        }
    }

    fun confirmOptions() {
        val sheet = optionsSheetState.value ?: return
        val choices = sheet.choices?.takeIf { it.canDownload } ?: return
        dismissOptions()
        queue(sheet.items, sheet.startNow, choices.selection)
    }

    fun dismissOptions() {
        optionsJob?.cancel()
        optionsSheetState.value = null
    }

    fun runChapterActions(
        items: List<EntryChapterList.Item>,
        action: ChapterDownloadAction,
    ) {
        when (action) {
            ChapterDownloadAction.START, ChapterDownloadAction.RETRY -> {
                start(items, false)
            }
            ChapterDownloadAction.START_NOW -> {
                start(items, true)
            }
            ChapterDownloadAction.CANCEL -> {
                val chapterId = items.singleOrNull()?.id ?: return
                cancel(chapterId)
            }
            ChapterDownloadAction.DELETE -> {
                deletion.deleteDownloads(items.toWorkItems())
            }
        }
    }

    fun runBulkAction(action: DownloadAction) {
        scope.launchNonCancellable {
            // A failed one waits in the queue for the person to retry or cancel it
            val items = bulkCandidates(action) {
                it.downloadState.canDownload && it.downloadState != EntryDownloadState.ERROR
            }
            if (items.isNotEmpty()) start(items, false)
        }
    }

    /** The chapters [action] picks for another device to download, whether or not this device has them. */
    suspend fun chaptersElsewhere(action: DownloadAction): List<EntryChapterList.Item> =
        bulkCandidates(action) { true }

    private suspend fun bulkCandidates(
        action: DownloadAction,
        isCandidate: (EntryChapterList.Item) -> Boolean,
    ): List<EntryChapterList.Item> {
        val bulkAction = action.toEntryBulkDownloadAction()
        if (bulkAction.needsWholeChildList && state.loaded?.olderChapters != null) finishOlderChapters()
        val loaded = state.loaded ?: return emptyList()
        // Next in a versions merge goes on after the last chapter read, which it can only find among the read ones
        val keepRead = bulkAction.type == EntryBulkDownloadActionType.NEXT && loaded.mergeKind == MergeKind.VERSIONS
        val candidateItems = loaded.processedChapters.filter { isCandidate(it) || (keepRead && it.chapter.read) }
        val result = entryDownloadActionFeature.resolveBulkDownloadCandidates(
            EntryBulkDownloadRequest(
                entry = loaded.entry,
                action = bulkAction,
                sourceIds = loaded.chapters.mapTo(mutableSetOf(loaded.entry.source)) { it.entry.source },
                visibleCandidates = candidateItems.map(EntryChapterList.Item::chapter),
                allChapters = loaded.unfilteredChapters,
                memberEntryIds = loaded.memberIds,
                reading = loaded.reading,
            ),
        )
        if (result !is EntryBulkDownloadResolutionResult.Candidates) return emptyList()
        val itemsByChapterId = candidateItems.associateBy { it.chapter.id }
        return result.chapters.mapNotNull { itemsByChapterId[it.id] }
    }

    private fun queue(
        items: List<EntryChapterList.Item>,
        startNow: Boolean,
        optionSelection: EntryDownloadOptionSelection? = null,
    ) {
        val loaded = state.loaded ?: return
        selection.setAll(false)

        scope.launchNonCancellable {
            val entry = loaded.entry
            val chapters = items.map { it.chapter }
            if (optionSelection != null) {
                val _ = entryDownloadOptionsFeature.download(entry, chapters, optionSelection, startNow)
            } else {
                val _ = entryDownloadActionFeature.download(entry, chapters, startNow)
            }

            if (!isFavorited && !loaded.hasPromptedToAddBefore) {
                state.update { it.copy(hasPromptedToAddBefore = true) }
                val picked = snackbarHostState.showSnackbar(
                    message = context.stringResource(MR.strings.snack_add_to_library),
                    actionLabel = context.stringResource(MR.strings.action_add),
                    withDismissAction = true,
                )
                if (picked && !isFavorited) {
                    library.toggleFavorite()
                }
            }
        }
    }

    private fun cancel(chapterId: Long) {
        val chapterItem = state.loaded?.chapters.orEmpty().firstOrNull { it.id == chapterId } ?: return
        val result = entryDownloadActionFeature.cancel(
            EntryDownloadActionRequest.forEntry(chapterItem.entry),
            chapterId,
        )
        if (result is EntryDownloadCancellationResult.Cancelled) {
            updateDownloadState(result.status)
        }
    }

    // Reads the rest of the chapter lists, then the chapters from storage, so candidates come from every chapter rather
    // than waiting for the list's own update
    private suspend fun finishOlderChapters() {
        val loaded = state.loaded ?: return
        olderChapters.finish(loaded.chapters.map(EntryChapterList.Item::entry).plus(loaded.entry).distinctBy(Entry::id))
        val entry = runCatching { entryRepository.getEntryById(loaded.entry.id) }.getOrNull() ?: return
        val chapters = chapterItems(members.displayedChapters(), entry)
        state.update { it.copy(entry = entry, chapters = chapters).rebuildChapterPresentation() }
    }

    private fun updateDownloadDetails(download: EntryDownloadStatus) {
        val failure = download.failure
        if (failure != null) {
            downloadFailures[download.chapterId] = failureMessages.message(context, failure)
        } else {
            downloadFailures.remove(download.chapterId)
        }
        if (download.state == EntryDownloadState.DOWNLOADING) {
            downloadProgress[download.chapterId] = download.progress
        } else {
            downloadProgress.remove(download.chapterId)
        }
    }

    private fun updateDownloadState(download: EntryDownloadStatus) {
        updateDownloadDetails(download)
        state.update { loaded ->
            val item = loaded.chapter(download) ?: return@update loaded
            if (item.downloadState == download.state) return@update loaded
            val updatedItem = item.copy(downloadState = download.state)
            loaded.updateChapterItems(
                items = listOf(updatedItem),
                rebuildPresentation =
                EntryChapterFilters(loaded.entry, loaded.downloadedOnly).downloaded != TriState.DISABLED &&
                    item.isDownloaded != updatedItem.isDownloaded,
            )
        }
    }
}

/** The download options sheet for [items]; [choices] is null until the sheet's options are listed. */
data class EntryDownloadOptionsSheet(
    val items: List<EntryChapterList.Item>,
    val startNow: Boolean,
    val choices: EntryDownloadChoices?,
) {
    /**
     * The sheet with [options], listed for its opening or for [reload]. They come again as more is known about them,
     * which the picks made meanwhile outlast; a pick that lists the options anew leaves them out.
     */
    fun listing(options: EntryDownloadOptions, reload: EntryDownloadChoices.Reload?): EntryDownloadOptionsSheet = when {
        choices == null -> copy(choices = options.toChoices())
        choices.reload != null && choices.reload != reload -> this
        else -> copy(choices = choices.reloaded(options))
    }
}

private fun DownloadAction.toEntryBulkDownloadAction(): EntryBulkDownloadAction {
    return when (this) {
        DownloadAction.NEXT_1_CHAPTER -> EntryBulkDownloadAction.next(1)
        DownloadAction.NEXT_5_CHAPTERS -> EntryBulkDownloadAction.next(5)
        DownloadAction.NEXT_10_CHAPTERS -> EntryBulkDownloadAction.next(10)
        DownloadAction.NEXT_25_CHAPTERS -> EntryBulkDownloadAction.next(25)
        DownloadAction.UNREAD_CHAPTERS -> EntryBulkDownloadAction.unread
        DownloadAction.BOOKMARKED_CHAPTERS -> EntryBulkDownloadAction.bookmarked
    }
}
