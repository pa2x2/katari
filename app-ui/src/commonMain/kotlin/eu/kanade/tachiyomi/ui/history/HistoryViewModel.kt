package eu.kanade.tachiyomi.ui.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.merge.EntryMergeNavigationFeature
import app.katari.entry.interactions.merge.EntryMergeSubject
import app.katari.entry.interactions.navigation.EntryOpenFeature
import app.katari.entry.interactions.navigation.EntryOpenResult
import app.katari.entry.interactions.source.EntrySourceRefreshFeature
import app.katari.entry.interactions.source.EntrySourceRefreshRequest
import app.katari.profiles.core.ProfileScopedStateEvent
import app.katari.profiles.core.observeProfileScopedState
import app.katari.sync.client.handoff.LastReadDevices
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import eu.kanade.core.util.insertSeparators
import eu.kanade.presentation.history.HistoryUiItem
import eu.kanade.presentation.history.HistoryUiModel
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.base.viewmodel.GatedStateViewModel
import eu.kanade.tachiyomi.ui.collapseByVisibleEntry
import eu.kanade.tachiyomi.ui.countRowsLeftOut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.resubscribeOnFailure
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.asEntryCover
import tachiyomi.domain.entry.model.isLockedAt
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryLanguageRepository
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.RemoveHistory
import tachiyomi.domain.history.model.HistoryItem
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.model.toHistoryItem
import tachiyomi.domain.statistics.repository.StatisticsRepository
import kotlin.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
@AssistedInject
class HistoryViewModel(
    @Assisted private val savedState: SavedStateHandle,
    private val entryMergeNavigationFeature: EntryMergeNavigationFeature,
    private val entryOpenFeature: EntryOpenFeature,
    private val sourceRefreshFeature: EntrySourceRefreshFeature,
    private val entryChapterRepository: EntryChapterRepository,
    private val getEntry: GetEntry,
    private val languages: EntryLanguageRepository,
    private val getHistory: GetHistory,
    private val removeHistory: RemoveHistory,
    private val activeProfileProvider: ActiveProfileProvider,
    private val lastReadDevices: LastReadDevices,
    statisticsRepository: StatisticsRepository,
) : GatedStateViewModel<HistoryViewModel.State>(State(searchQuery = savedState[SEARCH_QUERY_KEY])) {

    @AssistedFactory
    @ViewModelAssistedFactoryKey(HistoryViewModel::class)
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ViewModelAssistedFactory {
        override fun create(extras: CreationExtras): HistoryViewModel = create(extras.createSavedStateHandle())

        fun create(savedState: SavedStateHandle): HistoryViewModel
    }

    private val _events: Channel<Event> = Channel(Channel.UNLIMITED)
    val events: Flow<Event> = _events.receiveAsFlow()

    private var visitedEntry: Entry? = null

    private val searchQuery = MutableStateFlow<String?>(savedState[SEARCH_QUERY_KEY])

    /** Time spent on each day with timed activity, counted as the Activity screen for that day counts it. */
    val dayDurations: StateFlow<Map<LocalDate, Long>> = activeProfileProvider.activeProfileIdFlow
        .flatMapLatest { profileId ->
            // Open-ended, so a day that begins while the screen is open still gets its total.
            statisticsRepository.subscribeActivityTimeline(profileId, null, LAST_LOCAL_DATE)
        }
        .map { timeline ->
            timeline.activity
                .groupBy { LocalDate.parse(it.localDate) }
                .mapValues { (_, buckets) -> buckets.sumOf { it.durationMillis } }
        }
        .resubscribeOnFailure(this@HistoryViewModel) {
            emit(emptyMap())
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    init {
        gatedScope.launch {
            observeProfileScopedState(activeProfileProvider.activeProfileIdFlow) { profileId ->
                searchQuery
                    .flatMapLatest { query ->
                        getHistory.subscribe(query ?: "", profileId)
                            .distinctUntilChanged()
                            .resubscribeOnFailure(this@HistoryViewModel) {
                                _events.send(Event.InternalError)
                            }
                            .flatMapLatest { feed ->
                                val stated = feed.rows.filter { it.chapterLanguage != null }
                                languages.subscribeEntryIdsShowingSeveral(stated.map { it.entryId })
                                    .map { inSeveralLanguages ->
                                        val list = feed.rows.toHistoryUiModels(inSeveralLanguages)
                                        list to entryMergeNavigationFeature.countRowsLeftOut(
                                            profileId = profileId,
                                            entryIds = feed.fromHiddenSources,
                                            shownEntryIds = list.filterIsInstance<HistoryUiModel.Item>()
                                                .mapTo(mutableSetOf()) { it.item.visibleEntryId },
                                        )
                                    }
                            }
                            .flowOn(Dispatchers.IO)
                    }
            }.collect { event ->
                when (event) {
                    is ProfileScopedStateEvent.Reset -> {
                        mutableState.update { it.copy(list = null, fromHiddenSources = 0, dialog = null) }
                    }
                    is ProfileScopedStateEvent.Value -> {
                        val (list, fromHiddenSources) = event.value
                        mutableState.update { it.copy(list = list, fromHiddenSources = fromHiddenSources) }
                    }
                }
            }
        }
    }

    /** [inSeveralLanguages] are the entries whose chapters say their language, those of series shown in several. */
    private suspend fun List<HistoryWithRelations>.toHistoryUiModels(
        inSeveralLanguages: Set<Long>,
    ): List<HistoryUiModel> {
        val visibleTargetCache = mutableMapOf<Long, Long>()
        val entryCache = mutableMapOf<Long, Entry?>()
        val timeZone = TimeZoneContext.System.currentTimeZone()

        return map { historyWithRelations ->
            val historyItem = historyWithRelations.toHistoryItem()
            val ownerEntry = entryCache.getOrPut(historyItem.entryId) { getEntry.await(historyItem.entryId) }
            val visibleEntryId = visibleTargetCache.getOrPut(historyItem.entryId) {
                ownerEntry?.let { entry ->
                    entryMergeNavigationFeature.resolveNavigation(
                        EntryMergeSubject(entry.profileId, historyItem.entryId),
                    ).visibleEntryId
                } ?: historyItem.entryId
            }
            val entry = entryCache.getOrPut(visibleEntryId) {
                getEntry.await(visibleEntryId)
            }

            val visibleTitle = entry?.displayTitle ?: historyItem.entryTitle
            val visibleCoverData = entry?.asEntryCover() ?: historyItem.coverData

            HistoryUiModel.Item(
                HistoryUiItem(
                    historyItem = historyItem,
                    visibleEntryId = visibleEntryId,
                    visibleTitle = visibleTitle,
                    memberTitle = ownerEntry?.let { entryMergeNavigationFeature.ownTitle(it) }?.takeIf {
                        visibleEntryId != historyItem.entryId && it != visibleTitle
                    },
                    visibleCoverData = visibleCoverData,
                    chapterLanguage = historyWithRelations.chapterLanguage
                        .takeIf { historyItem.entryId in inSeveralLanguages },
                ),
            )
        }
            .collapseByVisibleEntry(
                actualEntryId = { it.item.historyItem.entryId },
                visibleEntryId = { it.item.visibleEntryId },
            )
            .insertSeparators { before, after ->
                val beforeDate = before?.item?.historyItem?.readAt?.toLocalDateTime(timeZone)?.date
                val afterDate = after?.item?.historyItem?.readAt?.toLocalDateTime(timeZone)?.date
                when {
                    beforeDate != afterDate && afterDate != null -> HistoryUiModel.Header(afterDate)
                    else -> null
                }
            }
    }

    suspend fun getMostRecentItem(): HistoryUiItem? {
        return withIOContext {
            mutableState.value.list
                ?.filterIsInstance<HistoryUiModel.Item>()
                ?.firstOrNull()
                ?.item
        }
    }

    suspend fun otherReadingDevice(item: HistoryItem): String? {
        val readAt = item.history.readAt ?: return null
        return lastReadDevices.otherDeviceName(item.history.chapterId, readAt.time)
    }

    fun isOpenApplicable(type: EntryType): Boolean = entryOpenFeature.isApplicable(type)

    /**
     * Opens the chapter the item names, as its entry's list would: in its viewer, or for a chapter locked at its source,
     * its sheet, which counts as opened. Null when its entry or chapter is gone.
     */
    suspend fun openHistory(context: PlatformContext, item: HistoryItem): EntryOpenResult? {
        val entry = getEntry.await(getVisibleEntryId(item.entryId)) ?: return null
        val chapter = entryChapterRepository.getChapterById(item.history.chapterId) ?: return null
        val now = Clock.System.now().toEpochMilliseconds()
        if (chapter.isLockedAt(now)) {
            val owner = getEntry.await(chapter.entryId) ?: return null
            val inSeveralLanguages = languages.subscribeEntryIdsShowingSeveral(listOf(chapter.entryId)).first()
            setDialog(
                Dialog.LockedChapter(
                    entry = entry,
                    owner = owner,
                    chapter = chapter,
                    lockTime = now,
                    showLanguage = inSeveralLanguages.isNotEmpty(),
                    isSingleTitle = item.history.isSingleTitle,
                ),
            )
            return EntryOpenResult.Opened
        }
        return entryOpenFeature.open(context, entry, chapter)
    }

    /** Notes that the person goes to a page of [owner]'s source to unlock a chapter; see [refreshVisitedEntry]. */
    fun visitSource(owner: Entry) {
        visitedEntry = owner
    }

    /** Reads the chapters of the entry visited at its source again, so a chapter unlocked there opens from History. */
    fun refreshVisitedEntry() {
        val entry = visitedEntry ?: return
        visitedEntry = null
        viewModelScope.launchIO {
            val _ = sourceRefreshFeature.refresh(
                EntrySourceRefreshRequest(entry = entry, fetchDetails = false, manual = true),
            )
        }
    }

    fun removeFromHistory(history: HistoryItem) {
        viewModelScope.launchIO { removeHistory.await(history.history.entryId) }
    }

    fun clearHistory(clearStatistics: Boolean) {
        viewModelScope.launchIO {
            if (removeHistory.awaitAll(clearStatistics)) {
                _events.send(Event.HistoryCleared)
            }
        }
    }

    fun updateSearchQuery(query: String?) {
        savedState[SEARCH_QUERY_KEY] = query
        searchQuery.value = query
        mutableState.update { it.copy(searchQuery = query) }
    }

    fun setDialog(dialog: Dialog?) {
        mutableState.update { it.copy(dialog = dialog) }
    }

    suspend fun getVisibleEntryId(entryId: Long): Long {
        val entry = getEntry.await(entryId) ?: return entryId
        return entryMergeNavigationFeature.resolveNavigation(EntryMergeSubject(entry.profileId, entryId)).visibleEntryId
    }

    @Immutable
    data class State(
        val searchQuery: String? = null,
        val list: List<HistoryUiModel>? = null,
        /** Records [list] leaves out because their source is turned off. */
        val fromHiddenSources: Int = 0,
        val dialog: Dialog? = null,
    )

    sealed interface Dialog {
        data object DeleteAll : Dialog
        data class Delete(val item: HistoryUiItem) : Dialog

        /** The sheet of [chapter] of [owner], listed under [entry] and locked at its source at [lockTime]. */
        data class LockedChapter(
            val entry: Entry,
            val owner: Entry,
            val chapter: EntryChapter,
            val lockTime: Long,
            val showLanguage: Boolean,
            val isSingleTitle: Boolean,
        ) : Dialog
    }

    sealed interface Event {
        data object InternalError : Event
        data object HistoryCleared : Event
    }

    private companion object {
        const val LAST_LOCAL_DATE = "9999-12-31"
    }
}

private const val SEARCH_QUERY_KEY = "searchQuery"
