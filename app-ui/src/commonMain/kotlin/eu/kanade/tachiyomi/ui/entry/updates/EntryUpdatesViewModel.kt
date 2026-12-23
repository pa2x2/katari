package eu.kanade.tachiyomi.ui.entry.updates

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.newchapters.EntryNewChapterAction
import app.katari.entry.interactions.newchapters.EntryNewChapters
import app.katari.entry.interactions.newchapters.EntryNewChaptersFeature
import app.katari.library.update.pause.LibrarySourcePauses
import app.katari.ui.di.AppUiScope
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.tachiyomi.source.visualName
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.NewChapterWorkSetups
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.repository.CategoryRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.update.model.EntryUpdateStatus
import tachiyomi.domain.library.update.repository.LibraryUpdateReportRepository
import tachiyomi.domain.library.update.repository.LibraryUpdateRulesRepository
import tachiyomi.domain.source.service.SourceManager

/**
 * How library updates treat one entry, what the latest update that considered it decided, and what happens to its new
 * chapters.
 *
 * @param memberIds the entry's merged members, or the entry alone, whose sources may be paused.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@AssistedInject
class EntryUpdatesViewModel(
    @Assisted private val entryId: Long,
    @Assisted memberIds: List<Long>,
    private val rulesRepository: LibraryUpdateRulesRepository,
    reportRepository: LibraryUpdateReportRepository,
    categoryRepository: CategoryRepository,
    private val entryRepository: EntryRepository,
    libraryPreferences: LibraryPreferences,
    sourceManager: SourceManager,
    private val newChaptersFeature: EntryNewChaptersFeature,
    private val chapterWorkPresentations: Set<ChapterWorkPresentation>,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(entryId: Long, memberIds: List<Long>): EntryUpdatesViewModel
    }

    val state: StateFlow<EntryUpdatesViewModel.State>
        field = MutableStateFlow<EntryUpdatesViewModel.State>(State())

    private val sourcePauses = LibrarySourcePauses(libraryPreferences)

    val newChapterSetups = NewChapterWorkSetups(chapterWorkPresentations, viewModelScope)

    init {
        val sourceIds = flow { emit(entryRepository.getEntriesByIds(memberIds).map { it.source }.distinct()) }
        viewModelScope.launch {
            combine(
                rulesRepository.subscribeEntryMode(entryId),
                reportRepository.subscribeStatus(entryId),
                categoryRepository.getAllAsFlow(),
                sourceIds,
                sourcePauses.changes(),
            ) { mode, status, categories, entrySourceIds, pauses ->
                State(
                    mode = mode,
                    status = status,
                    categories = categories.associateBy(Category::id),
                    pausedSources = entrySourceIds.mapNotNull { sourceId ->
                        pauses[sourceId]?.let {
                            PausedSource(sourceId, sourceManager.getDisplayInfo(sourceId).visualName(), it.until)
                        }
                    },
                )
            }
                .collectLatest { newState ->
                    state.update { newState.copy(newChapters = it.newChapters, downloadSetNote = it.downloadSetNote) }
                }
        }
        viewModelScope.launch {
            entryRepository.getEntryByIdAsFlow(entryId)
                .flatMapLatest { entry -> newChaptersFeature.observe(entry).map { entry to it } }
                .collectLatest { (entry, newChapters) ->
                    state.update { it.copy(newChapters = newChapters) }
                    newChapters?.work?.forEach { newChapterSetups.watch(it.kind, listOf(entry), it.mode) }
                }
        }
    }

    fun setMode(mode: EntryRuleMode) {
        viewModelScope.launch { rulesRepository.setEntryMode(listOf(entryId), mode) }
    }

    fun setNewChapterMode(action: EntryNewChapterAction, mode: EntryRuleMode) {
        viewModelScope.launch {
            val entry = entryRepository.getEntryById(entryId) ?: return@launch
            val downloadSet = newChaptersFeature.setMode(listOf(entry), action, mode).isNotEmpty()
            val note = (action as? EntryNewChapterAction.Work)?.takeIf { downloadSet }?.let { work ->
                chapterWorkPresentations.firstOrNull { it.feature.kind == work.kind }?.downloadSetForNewChapters
            }
            state.update { current ->
                current.copy(
                    downloadSetNote = when {
                        note != null -> note
                        action == EntryNewChapterAction.Download -> null
                        else -> current.downloadSetNote
                    },
                )
            }
            newChapterSetups.chosen(action, mode, listOf(entry))
        }
    }

    fun setUpNewChapterWork(kind: EntryChapterWorkKind) {
        viewModelScope.launch {
            entryRepository.getEntryById(entryId)?.let { newChapterSetups.open(kind, listOf(it)) }
        }
    }

    fun chapterWork(kind: EntryChapterWorkKind): ChapterWorkPresentation? =
        chapterWorkPresentations.firstOrNull { it.feature.kind == kind }

    fun resumeSource(sourceId: Long) {
        sourcePauses.resume(listOf(sourceId))
    }

    /** @param until when the pause ends, or null when it lasts until the source is resumed. */
    data class PausedSource(val id: Long, val name: String, val until: Long?)

    @Immutable
    data class State(
        val mode: EntryRuleMode = EntryRuleMode.FOLLOW_RULES,
        /** Null until a library update has considered the entry. */
        val status: EntryUpdateStatus? = null,
        /** For naming the category a decision came from. */
        val categories: Map<Long, Category> = emptyMap(),
        val pausedSources: List<PausedSource> = emptyList(),
        /** Null while loading and for an entry whose type has no automatic download. */
        val newChapters: EntryNewChapters? = null,
        /** Says the download choice was set to always so a kind of chapter work could work on new chapters. */
        val downloadSetNote: StringResource? = null,
    )
}
