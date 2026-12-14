package app.katari.entry.interactions.download

import app.katari.entry.interactions.newchapters.EntryNewChapterAction
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository
import tachiyomi.domain.library.model.EntryRuleMode
import java.util.concurrent.atomic.AtomicBoolean

internal interface EntryAutomaticDownloadCoordinator : EntryAutomaticDownloadFeature {
    fun newLibraryUpdateBatch(): EntryAutomaticDownloadBatch

    suspend fun downloadAfterEntryRefresh(
        entry: Entry,
        newChapters: List<EntryChapter>,
    ): EntryAutomaticDownloadResult
}

internal interface EntryAutomaticDownloadBatch {
    suspend fun enqueue(
        entry: Entry,
        newChapters: List<EntryChapter>,
    ): EntryAutomaticDownloadResult

    fun complete()
}

internal class DefaultEntryAutomaticDownloadFeature(
    private val applicableTypes: Set<EntryType>,
    private val interaction: EntryDownloadInteraction,
    private val sharedPolicy: EntryAutomaticDownloadPolicy,
    private val modes: EntryNewChapterModesRepository,
    private val getCategories: GetCategories,
) : EntryAutomaticDownloadCoordinator {
    private val mutableScheduled = MutableSharedFlow<EntryAutomaticDownloadScheduled>(extraBufferCapacity = 64)

    override val scheduled: Flow<EntryAutomaticDownloadScheduled> = mutableScheduled.asSharedFlow()

    override fun isApplicable(type: EntryType): Boolean = type in applicableTypes

    override fun newLibraryUpdateBatch(): EntryAutomaticDownloadBatch {
        return DefaultEntryAutomaticDownloadBatch(::scheduleForLibraryUpdate, interaction::startDownloads)
    }

    override suspend fun downloadAfterEntryRefresh(
        entry: Entry,
        newChapters: List<EntryChapter>,
    ): EntryAutomaticDownloadResult {
        return when (val candidates = selectCandidates(entry, newChapters)) {
            is SelectedCandidates.Empty -> candidates.result
            is SelectedCandidates.Selected -> {
                interaction.download(entry, candidates.chapters)
                mutableScheduled.emit(EntryAutomaticDownloadScheduled(entry, candidates.chapters))
                EntryAutomaticDownloadResult.Scheduled(candidates.chapters.size)
            }
        }
    }

    private suspend fun scheduleForLibraryUpdate(
        entry: Entry,
        newChapters: List<EntryChapter>,
    ): EntryAutomaticDownloadResult {
        return when (val candidates = selectCandidates(entry, newChapters)) {
            is SelectedCandidates.Empty -> candidates.result
            is SelectedCandidates.Selected -> {
                interaction.queue(entry, candidates.chapters, autoStart = false)
                mutableScheduled.emit(EntryAutomaticDownloadScheduled(entry, candidates.chapters))
                EntryAutomaticDownloadResult.Scheduled(candidates.chapters.size)
            }
        }
    }

    private suspend fun selectCandidates(
        entry: Entry,
        newChapters: List<EntryChapter>,
    ): SelectedCandidates {
        if (!isApplicable(entry.type)) {
            return SelectedCandidates.Empty(EntryAutomaticDownloadResult.Inapplicable(entry.type))
        }

        val mode = modes.getByEntryId(entry.id)[EntryNewChapterAction.Download.id] ?: EntryRuleMode.FOLLOW_RULES
        val categories = getCategories.await(entry.id, entry.profileId)
        val decision = sharedPolicy.evaluate(entry, mode, categories, newChapters)
        val blocker = decision.blocker
        return if (blocker != null) {
            SelectedCandidates.Empty(EntryAutomaticDownloadResult.Blocked(setOf(blocker)))
        } else {
            SelectedCandidates.Selected(decision.candidates)
        }
    }

    private sealed interface SelectedCandidates {
        data class Empty(val result: EntryAutomaticDownloadResult) : SelectedCandidates

        data class Selected(val chapters: List<EntryChapter>) : SelectedCandidates
    }
}

private class DefaultEntryAutomaticDownloadBatch(
    private val schedule: suspend (Entry, List<EntryChapter>) -> EntryAutomaticDownloadResult,
    private val startDownloads: () -> Unit,
) : EntryAutomaticDownloadBatch {
    private val queuedWork = AtomicBoolean(false)
    private val completed = AtomicBoolean(false)

    override suspend fun enqueue(
        entry: Entry,
        newChapters: List<EntryChapter>,
    ): EntryAutomaticDownloadResult {
        check(!completed.get()) { "Cannot enqueue automatic downloads after the library-update batch completed" }
        return schedule(entry, newChapters).also { result ->
            if (result is EntryAutomaticDownloadResult.Scheduled) queuedWork.set(true)
        }
    }

    override fun complete() {
        if (completed.compareAndSet(false, true) && queuedWork.get()) {
            startDownloads()
        }
    }
}
