package eu.kanade.tachiyomi.ui.entry.chapters.selected

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.EntryChildProgressRequest
import app.katari.entry.interactions.child.EntryChildProgressResult
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.ui.entry.activity.EntryChapterTimes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryLanguageRepository
import tachiyomi.domain.entry.service.EntryChildOwnershipResolutionPort
import tachiyomi.domain.history.interactor.GetHistory
import kotlin.time.Clock

/** Looks up what the app knows of the one chapter selected in a list, for the bar of actions on it. */
@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class, binding = binding<ViewModel>())
class SelectedChapterViewModel(
    private val getEntry: GetEntry,
    private val chapterRepository: EntryChapterRepository,
    private val childOwnership: EntryChildOwnershipResolutionPort,
    private val languages: EntryLanguageRepository,
    private val childListFeature: EntryChildListFeature,
    private val chapterTimes: EntryChapterTimes,
    private val getHistory: GetHistory,
    private val downloads: EntryDownloadRuntimeFeature,
) : ViewModel() {
    private val subject = MutableStateFlow<Subject?>(null)

    val selected: StateFlow<SelectedChapter?> = subject
        .flatMapLatest { it?.let(::lookUp) ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun select(subject: Subject?) {
        this.subject.value = subject
    }

    private fun lookUp(subject: Subject): Flow<SelectedChapter?> = flow {
        val entry = getEntry.await(subject.entryId) ?: return@flow
        val chapter = chapterRepository.getChapterById(subject.chapterId) ?: return@flow
        val owner = (if (chapter.entryId == entry.id) entry else getEntry.await(chapter.entryId)) ?: return@flow
        val memberIds = childOwnership.resolveChildOwnership(entry.profileId, entry.id).orderedOwners
            .map(Entry::id)
            .ifEmpty { listOf(entry.id) }
        val progress = progressOf(entry, chapter, memberIds)
        val times = chapterTimes.subscribe(entry.type, memberIds).first()
        val selected = SelectedChapter(
            entry = entry,
            owner = owner,
            chapter = chapter,
            lockTime = Clock.System.now().toEpochMilliseconds(),
            showLanguage = languages.subscribeEntryIdsShowingSeveral(listOf(owner.id)).first().isNotEmpty(),
            progress = progress,
            estimatedMillis = times.catchUp.catchUpMillis(listOf(chapter.id))
                .takeIf { !chapter.read && progress == null },
            spentMillis = times.spent.firstOrNull { it.chapterId == chapter.id }?.durationMillis,
            // A chapter taken off the History list keeps its time there, last read at 0
            lastConsumedAt = getHistory.await(owner.id)
                .firstOrNull { it.chapterId == chapter.id }
                ?.readAt?.time
                ?.takeIf { it > 0L },
        )
        emit(selected)
        // After the rest: a storage folder can take seconds to measure
        downloads.downloadSize(owner, chapter)?.let { emit(selected.copy(downloadBytes = it)) }
    }.catch { logcat(LogPriority.ERROR, it) { "Couldn't look up the selected chapter" } }

    private suspend fun progressOf(
        entry: Entry,
        chapter: EntryChapter,
        memberIds: List<Long>,
    ): EntryChildProgressLabel? =
        when (
            val result = childListFeature.progressLabels(
                EntryChildProgressRequest(entry, listOf(chapter), memberIds),
            )
        ) {
            is EntryChildProgressResult.Available -> result.labels.first()[chapter.id]
            is EntryChildProgressResult.Inapplicable -> null
        }

    data class Subject(val chapterId: Long, val entryId: Long)
}
