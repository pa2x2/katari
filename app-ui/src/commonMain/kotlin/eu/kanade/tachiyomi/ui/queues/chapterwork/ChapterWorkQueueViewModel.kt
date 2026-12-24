package eu.kanade.tachiyomi.ui.queues.chapterwork

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.chapterwork.EntryChapterWorkQueueItem
import app.katari.entry.interactions.chapterwork.EntryChapterWorkWaiting
import app.katari.entry.interactions.download.EntryDownloadActionFeature
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.presentation.entry.chapterwork.ChapterWorkAction
import eu.kanade.presentation.entry.chapterwork.ChapterWorkItem
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWork
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkHost
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.deletion.ChapterDeletion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository

/** Each kind's chapter work queue as a tab of the queue screen, with pausing, cancelling and retrying its chapters. */
@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class ChapterWorkQueueViewModel(
    context: PlatformContext,
    presentations: Set<ChapterWorkPresentation>,
    deletionFactory: ChapterDeletion.Factory,
    private val entries: EntryRepository,
    private val chapters: EntryChapterRepository,
    private val downloads: EntryDownloadRuntimeFeature,
    private val downloadAction: EntryDownloadActionFeature,
) : ViewModel() {
    val snackbarHostState = SnackbarHostState()

    private val work = ChapterWork(
        host = ChapterWorkHost(
            scope = viewModelScope,
            context = context,
            snackbarHostState = snackbarHostState,
            deletion = deletionFactory.create(viewModelScope),
            download = { items ->
                viewModelScope.launch {
                    items.groupBy { it.entry }.forEach { (entry, group) ->
                        val _ = downloadAction.download(entry, group.map { it.chapter }, startNow = false)
                    }
                }
            },
        ),
        presentations = presentations,
    )

    /** The kinds that work in the background on some entry type; the others have no tab. */
    val tabs: List<Tab> = work.kinds
        .filter { kind -> EntryType.entries.any(kind.presentation.feature::isApplicable) }
        .map(::Tab)

    inner class Tab internal constructor(private val kind: ChapterWork.Kind) {
        val presentation: ChapterWorkPresentation = kind.presentation

        private val feature = presentation.feature

        /** The queue in processing order; null until first loaded. */
        val rows: StateFlow<List<ChapterWorkQueueRow>?> = feature.queue
            .mapLatest(::rowsOf)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

        val waiting: StateFlow<EntryChapterWorkWaiting?> = feature.waiting
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

        val paused: StateFlow<Boolean> = feature.paused
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

        val queueing = kind.queueing

        fun pause() = feature.pause()

        fun resume() = feature.resume()

        fun cancelAll() {
            viewModelScope.launch { feature.cancelAll() }
        }

        fun cancel(rows: List<ChapterWorkQueueRow>) {
            viewModelScope.launch { feature.cancel(rows.map { it.chapter.id }) }
        }

        fun startNow(row: ChapterWorkQueueRow) {
            viewModelScope.launch { feature.startNow(listOf(row.chapter.id)) }
        }

        /** Queues failed chapters again; those that failed for want of setup ask the user to settle it first. */
        fun retry(rows: List<ChapterWorkQueueRow>) {
            kind.run(
                items = rows.map { ChapterWorkItem(it.entry, it.chapter, downloadState(it.entry, it.chapter)) },
                action = ChapterWorkAction.RETRY,
                statuses = rows.associate { it.chapter.id to it.status },
            )
        }
    }

    private suspend fun rowsOf(queue: List<EntryChapterWorkQueueItem>): List<ChapterWorkQueueRow> {
        val entriesById = entries.getEntriesByIds(queue.map { it.entryId }.distinct()).associateBy(Entry::id)
        return queue.mapNotNull { item ->
            val entry = entriesById[item.entryId] ?: return@mapNotNull null
            val chapter = chapters.getChapterById(item.chapterId) ?: return@mapNotNull null
            ChapterWorkQueueRow(entry, chapter, item.status)
        }
    }

    private fun downloadState(entry: Entry, chapter: EntryChapter): EntryDownloadState =
        downloads.status(
            type = entry.type,
            childId = chapter.id,
            childName = chapter.name,
            childScanlator = chapter.scanlator,
            childUrl = chapter.url,
            entryTitle = entry.downloadFolderTitle,
            sourceId = entry.source,
        )?.state ?: EntryDownloadState.NOT_DOWNLOADED

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
