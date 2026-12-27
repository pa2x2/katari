package eu.kanade.tachiyomi.ui.entry.deletion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import app.katari.entry.interactions.download.EntryDownloadActionFeature
import app.katari.entry.interactions.download.EntryDownloadMaintenanceFeature
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.ui.downloads.DeleteDownloadResultsDialog
import app.katari.entry.ui.downloads.DownloadResultWording
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.presentation.entry.chapterwork.ChapterWorkItem
import eu.kanade.presentation.entry.components.entryChapterTitle
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.download.model.DownloadSharing
import tachiyomi.domain.entry.interactor.IsSingleTitle
import tachiyomi.domain.entry.model.Entry

/**
 * Deletes the downloads of a screen's chapters, or only what background work made of them, and asks first: what goes
 * along, and whether another profile loses it too.
 */
@AssistedInject
class ChapterDeletion(
    @Assisted private val scope: CoroutineScope,
    private val downloadActions: EntryDownloadActionFeature,
    private val downloadMaintenance: EntryDownloadMaintenanceFeature,
    private val isSingleTitle: IsSingleTitle,
    presentations: Set<ChapterWorkPresentation>,
) {
    @AssistedFactory
    fun interface Factory {
        fun create(scope: CoroutineScope): ChapterDeletion
    }

    private val work = presentations.sortedBy(ChapterWorkPresentation::order)

    private val question = MutableStateFlow<Question?>(null)

    /** Asks before the downloads of [items] are deleted; [onConfirm] runs once that is agreed to. */
    fun askDownloads(items: List<ChapterWorkItem>, onConfirm: () -> Unit) {
        scope.launch { chaptersToDelete(items.downloaded())?.let { ask(it, onConfirm) } }
    }

    /** Deletes the downloads of [items], and only asks when a profile that may be named loses them too. */
    fun deleteDownloads(items: List<ChapterWorkItem>) {
        scope.launch {
            val chapters = chaptersToDelete(items.downloaded()) ?: return@launch
            if (chapters.sharing.profiles.isEmpty()) delete(chapters) else ask(chapters, onConfirm = {})
        }
    }

    /** Asks before what the work of [presentation] made of [items] is deleted. */
    fun askResults(items: List<ChapterWorkItem>, presentation: ChapterWorkPresentation) {
        scope.launch {
            val chapters = chaptersToDelete(items) ?: return@launch
            question.value = Question.Results(chapters, presentation)
        }
    }

    fun dismiss() {
        question.value = null
    }

    @Composable
    fun Overlay() {
        val asked by question.collectAsState()
        when (val question = asked) {
            null -> Unit
            is Question.Downloads -> DeleteChapterDownloadsDialog(
                chapters = question.chapters,
                results = question.results,
                onDismissRequest = ::dismiss,
                onConfirm = {
                    question.onConfirm()
                    delete(question.chapters)
                },
            )
            is Question.Results -> DeleteDownloadResultsDialog(
                wording = question.work.resultWording,
                name = question.chapters.name(),
                count = question.chapters.items.size,
                titles = question.chapters.titles,
                sharing = question.chapters.sharing,
                onDismissRequest = ::dismiss,
                onConfirm = { deleteResults(question.chapters, question.work) },
            )
        }
    }

    private suspend fun ask(chapters: ChaptersToDelete, onConfirm: () -> Unit) {
        val ids = chapters.items.mapTo(HashSet()) { it.id }
        val results = work
            .map { kind -> kind.resultWording to kind.doneChapters(chapters.entries).count { it in ids } }
            .filter { (_, count) -> count > 0 }
        question.value = Question.Downloads(chapters, results, onConfirm)
    }

    private suspend fun ChapterWorkPresentation.doneChapters(entries: List<Entry>): Set<Long> = entries
        .filter { feature.isApplicable(it.type, it.source) }
        .flatMapTo(HashSet()) { entry ->
            feature.observeStatuses(entry).first().filterValues { it == EntryChapterWorkStatus.Done }.keys
        }

    private suspend fun chaptersToDelete(items: List<ChapterWorkItem>): ChaptersToDelete? {
        if (items.isEmpty()) return null
        return ChaptersToDelete(
            items = items,
            singleTitle = items.singleOrNull()?.entry?.takeIf { isSingleTitle.await(it) },
            sharing = downloadMaintenance.sharing(items.map { it.entry }.distinctBy(Entry::id)),
        )
    }

    private fun delete(chapters: ChaptersToDelete) = chapters.deleteByEntry { entry, group ->
        val _ = downloadActions.delete(entry, group.map { it.chapter })
    }

    private fun deleteResults(chapters: ChaptersToDelete, work: ChapterWorkPresentation) =
        chapters.deleteByEntry { entry, group -> work.feature.deleteResults(entry, group.map { it.chapter }) }

    private fun ChaptersToDelete.deleteByEntry(delete: suspend (Entry, List<ChapterWorkItem>) -> Unit) {
        scope.launchNonCancellable {
            try {
                items.groupBy { it.entry }.forEach { (entry, group) -> delete(entry, group) }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
            }
        }
    }

    private fun List<ChapterWorkItem>.downloaded() = filter { it.downloadState == EntryDownloadState.DOWNLOADED }

    private sealed interface Question {
        val chapters: ChaptersToDelete

        class Downloads(
            override val chapters: ChaptersToDelete,
            val results: List<Pair<DownloadResultWording, Int>>,
            val onConfirm: () -> Unit,
        ) : Question

        class Results(override val chapters: ChaptersToDelete, val work: ChapterWorkPresentation) : Question
    }
}

/**
 * The chapters a question is about.
 *
 * @property singleTitle the title when its only chapter is asked about, as a chapter of it is never named or listed.
 */
@Immutable
internal class ChaptersToDelete(
    val items: List<ChapterWorkItem>,
    val singleTitle: Entry?,
    val sharing: DownloadSharing,
) {
    val entries: List<Entry> = items.map { it.entry }.distinctBy(Entry::id)
    val titles: Int get() = entries.size

    /** What the chapter is called when it is the only one. */
    @Composable
    fun name(): String? = singleTitle?.displayTitle
        ?: items.singleOrNull()?.let { entryChapterTitle(it.entry, it.chapter) }
}
