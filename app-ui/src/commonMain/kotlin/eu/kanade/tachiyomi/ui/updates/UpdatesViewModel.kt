package eu.kanade.tachiyomi.ui.updates

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryDownloadActionAvailability
import app.katari.entry.interactions.download.EntryDownloadActionFeature
import app.katari.entry.interactions.download.EntryDownloadActionRequest
import app.katari.entry.interactions.download.EntryDownloadCancellationResult
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import app.katari.entry.interactions.download.sampleProgress
import app.katari.entry.interactions.merge.EntryMergeNavigationFeature
import app.katari.entry.interactions.merge.EntryMergeSubject
import app.katari.entry.interactions.navigation.EntryOpenFeature
import app.katari.entry.interactions.navigation.EntryOpenResult
import app.katari.entry.interactions.state.EntryBookmarkAvailability
import app.katari.entry.interactions.state.EntryBookmarkFeature
import app.katari.entry.interactions.state.EntryBookmarkStatus
import app.katari.entry.interactions.state.EntryBookmarkTarget
import app.katari.entry.interactions.state.EntryConsumptionFeature
import app.katari.entry.interactions.state.EntryConsumptionStatus
import app.katari.library.update.pause.LibrarySourcePauses
import app.katari.library.update.pause.PausedLibrarySources
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.profiles.core.ProfileScopedStateEvent
import app.katari.profiles.core.observeProfileScopedState
import app.katari.sync.client.libraryupdate.OtherDeviceLibraryUpdate
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.core.util.addOrRemove
import eu.kanade.presentation.entry.chapterwork.ChapterWorkAction
import eu.kanade.presentation.entry.chapterwork.ChapterWorkItem
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.updates.UpdatesLibraryUpdateStatus
import eu.kanade.presentation.updates.UpdatesSelectionState
import eu.kanade.presentation.updates.UpdatesUiModel
import eu.kanade.presentation.updates.toUpdatesUiModels
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.visualName
import eu.kanade.tachiyomi.ui.base.viewmodel.GatedStateViewModel
import eu.kanade.tachiyomi.ui.collapseByVisibleEntry
import eu.kanade.tachiyomi.ui.countRowsLeftOut
import eu.kanade.tachiyomi.ui.download.DownloadFailureMessages
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWork
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkHost
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkStatuses
import eu.kanade.tachiyomi.ui.entry.deletion.ChapterDeletion
import eu.kanade.tachiyomi.ui.entry.marking.EntryChapters
import eu.kanade.tachiyomi.ui.entry.marking.EntryMarker
import eu.kanade.tachiyomi.ui.library.update.activeProfileState
import eu.kanade.tachiyomi.ui.library.update.report.NewerOtherDeviceUpdate
import eu.kanade.tachiyomi.util.lang.toLocalDate
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.minus
import logcat.LogPriority
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.pausedWhileUnsubscribed
import tachiyomi.core.common.util.lang.resubscribeOnFailure
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryCover
import tachiyomi.domain.entry.model.asEntryCover
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryLanguageRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.library.model.LibraryItemKey
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryUpdateQueue
import tachiyomi.domain.library.update.model.LibraryUpdateResultsSoFar
import tachiyomi.domain.library.update.model.LibraryUpdateRunSummary
import tachiyomi.domain.library.update.model.LibraryUpdateStart
import tachiyomi.domain.library.update.model.LibraryUpdateState
import tachiyomi.domain.library.update.model.subscribeLatestSummary
import tachiyomi.domain.library.update.model.subscribeResultsSince
import tachiyomi.domain.library.update.repository.LibraryUpdateReportRepository
import tachiyomi.domain.source.repository.SourceRepository
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.updates.interactor.GetUpdates
import tachiyomi.domain.updates.model.UpdateItem
import tachiyomi.domain.updates.model.UpdatesFeed
import tachiyomi.domain.updates.model.UpdatesFeedFilter
import tachiyomi.domain.updates.model.UpdatesFeedRow
import tachiyomi.domain.updates.model.UpdatesWithRelations
import tachiyomi.domain.updates.model.toUpdateItem
import tachiyomi.domain.updates.service.UpdatesPreferences
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class, binding = binding<ViewModel>())
class UpdatesViewModel(
    private val downloadRuntime: EntryDownloadRuntimeFeature,
    private val entryDownloadActionFeature: EntryDownloadActionFeature,
    private val entryConsumptionFeature: EntryConsumptionFeature,
    private val marker: EntryMarker,
    private val entryBookmarkFeature: EntryBookmarkFeature,
    private val getUpdates: GetUpdates,
    private val getEntry: GetEntry,
    private val languages: EntryLanguageRepository,
    private val entryMergeNavigationFeature: EntryMergeNavigationFeature,
    private val entryChapterRepository: EntryChapterRepository,
    private val entryRepository: EntryRepository,
    private val entryOpenFeature: EntryOpenFeature,
    private val libraryPreferences: LibraryPreferences,
    private val updatesPreferences: UpdatesPreferences,
    private val sourceManager: SourceManager,
    private val activeProfileProvider: ActiveProfileProvider,
    private val context: PlatformContext,
    private val failureMessages: DownloadFailureMessages,
    private val libraryUpdateQueue: LibraryUpdateQueue,
    reportRepository: LibraryUpdateReportRepository,
    newerOtherDeviceUpdate: NewerOtherDeviceUpdate,
    sourceRepository: SourceRepository,
    chapterWorkPresentations: Set<ChapterWorkPresentation>,
    deletionFactory: ChapterDeletion.Factory,
) : GatedStateViewModel<UpdatesViewModel.State>(State()) {

    val snackbarHostState = SnackbarHostState()

    private val deletion = deletionFactory.create(viewModelScope)

    /** Background work on listed chapters; chapters to work on that are not downloaded yet are downloaded. */
    val chapterWork = ChapterWork(
        host = ChapterWorkHost(
            scope = viewModelScope,
            context = context,
            snackbarHostState = snackbarHostState,
            deletion = deletion,
            download = { chapters ->
                viewModelScope.launch {
                    chapters.groupBy { it.entry }.forEach { (entry, group) ->
                        val _ = entryDownloadActionFeature.download(entry, group.map { it.chapter }, startNow = false)
                    }
                }
            },
        ),
        presentations = chapterWorkPresentations,
    )

    /**
     * Statuses of listed chapters that are done, queued or failed. Only downloaded chapters can be worked on, so only
     * their entries are looked at for stored results.
     */
    val workStatuses: StateFlow<ChapterWorkStatuses> = mutableState
        .map { state ->
            state.items
                .filter {
                    it.update is UpdateItem.EntryUpdate &&
                        it.downloadStateProvider() == EntryDownloadState.DOWNLOADED
                }
                .map { it.update.entryId }
                .distinct()
        }
        .distinctUntilChanged()
        .mapLatest { entryIds -> entryIds.mapNotNull { getEntry.await(it) } }
        .flatMapLatest { entries ->
            combine(chapterWork.statuses(entries), chapterWork.queueStatuses()) { done, queued -> done + queued }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChapterWorkStatuses.None)

    // Each source starts from a value of its own, so the header shows even while one of them, such as another device's
    // update over sync, hasn't answered yet.
    private val libraryUpdate: StateFlow<LibraryUpdateState?> = libraryUpdateQueue.activeProfileState(
        activeProfileProvider,
    )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val resultsSoFar: StateFlow<LibraryUpdateResultsSoFar?> = libraryUpdate
        .map { (it as? LibraryUpdateState.Running)?.progress?.startedAt }
        .distinctUntilChanged()
        .flatMapLatest { startedAt -> startedAt?.let(reportRepository::subscribeResultsSince) ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val latestUpdateSummary: StateFlow<LibraryUpdateRunSummary?> = reportRepository.subscribeLatestSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val otherDeviceUpdate: StateFlow<OtherDeviceLibraryUpdate?> = newerOtherDeviceUpdate.subscribe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val pausedSourceCount: StateFlow<Int> = PausedLibrarySources(
        sourcePauses = LibrarySourcePauses(libraryPreferences),
        sourceRepository = sourceRepository,
    )
        .subscribeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val libraryUpdateStatus: StateFlow<UpdatesLibraryUpdateStatus> = combine(
        libraryUpdate,
        resultsSoFar,
        latestUpdateSummary,
        otherDeviceUpdate,
        pausedSourceCount,
    ) { update, results, latest, otherDevice, pausedSources ->
        UpdatesLibraryUpdateStatus(
            update = update,
            resultsSoFar = results,
            lastUpdated = latest?.run?.takeIf { it.coversLibrary }?.endedAt ?: 0L,
            failed = latest?.counts?.failed ?: 0,
            otherDevice = otherDevice,
            pausedSources = pausedSources,
            hasReport = latest != null || otherDevice != null,
        )
    }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            UpdatesLibraryUpdateStatus(
                update = null,
                resultsSoFar = null,
                lastUpdated = 0L,
                failed = 0,
                otherDevice = null,
                pausedSources = 0,
                hasReport = false,
            ),
        )

    fun cancelLibraryUpdate() {
        viewModelScope.launchIO { libraryUpdateQueue.stop() }
    }

    private val selectionState = UpdatesSelectionState()
    private val selectedKeys: HashSet<LibraryItemKey> = HashSet()

    // Progress ticks often, so only the download indicators that read it recompose instead of every tick rebuilding
    // the list
    private val downloadProgress = mutableStateMapOf<Long, Int>()

    // Worded as it arrives, since the words can depend on the connection there was then
    private val downloadFailures = mutableStateMapOf<Long, String>()

    init {
        gatedScope.launchIO {
            // Set date limit for recent chapters/episodes
            val limit = Clock.System.now().minus(3, DateTimeUnit.MONTH, TimeZoneContext.System.currentTimeZone())

            observeProfileScopedState(activeProfileProvider.activeProfileIdFlow) { profileId ->
                val filters = updatesPreferences.feedFilterChanges()
                val durableDownloadChanges = filters
                    .distinctUntilChanged { old, new -> old.downloaded == new.downloaded }
                    .flatMapLatest { filter ->
                        if (filter.downloaded == TriState.DISABLED) {
                            emptyFlow<Unit>()
                        } else {
                            downloadRuntime.statusUpdates()
                                .filter { it.persistedContentChanged }
                                .map { Unit }
                        }
                    }
                combine(
                    getUpdates.subscribeFeed(profileId, limit).distinctUntilChanged().withSeriesInSeveralLanguages(),
                    // Only signals a recheck, so holding it back while hidden loses nothing
                    merge(downloadRuntime.changes, durableDownloadChanges).pausedWhileUnsubscribed(),
                    filters,
                ) { (feed, inSeveralLanguages), _, filter ->
                    UpdatesData(feed, inSeveralLanguages, filter)
                }
            }.collectLatest { event ->
                when (event) {
                    is ProfileScopedStateEvent.Reset -> {
                        selectedKeys.clear()
                        selectionState.reset()
                        deletion.dismiss()
                        mutableState.update {
                            it.copy(
                                isLoading = true,
                                list = it.list.copy(items = emptyList()),
                                feed = FeedSummary(),
                                dialog = null,
                            )
                        }
                    }
                    is ProfileScopedStateEvent.Value -> {
                        val (feed, inSeveralLanguages, filter) = event.value
                        val filterIgnoringDownloads = filter.copy(downloaded = TriState.DISABLED)
                        val resolvedUpdates = feed.rows
                            .filter { row -> filterIgnoringDownloads.matches(row) { true } }
                            .resolveUpdates(inSeveralLanguages)
                        val fromHiddenSources = entryMergeNavigationFeature.countRowsLeftOut(
                            profileId = event.profileId,
                            entryIds = feed.fromHiddenSources,
                            shownEntryIds = resolvedUpdates.mapTo(mutableSetOf()) { it.visibleEntryId },
                        )
                        mutableState.update {
                            // Download states are read here rather than while the rows resolve: a state that changed
                            // during those reads would overwrite the status update reporting it, and a download's last
                            // update has none after it to fix the row. A status update landing meanwhile reruns this.
                            val shownUpdates = resolvedUpdates.mapNotNull { resolved ->
                                val status = downloadStatus(resolved.row.update)
                                (resolved to status).takeIf {
                                    filter.matches(resolved.row) { status.state.isOnDevice }
                                }
                            }
                            val updateItems = shownUpdates
                                .collapseByVisibleEntry(
                                    actualEntryId = { (resolved) -> resolved.update.entryId },
                                    visibleEntryId = { (resolved) -> resolved.visibleEntryId },
                                )
                                .map { (resolved, status) -> resolved.toUpdatesItem(status) }
                                .toPersistentList()
                            it.copy(
                                isLoading = false,
                                list = it.list.copy(items = updateItems),
                                feed = FeedSummary(
                                    filter = filter,
                                    hiddenByFilters = feed.rows.size - shownUpdates.size,
                                    fromHiddenSources = fromHiddenSources,
                                    entryTypes = (feed.rows.map { row -> row.update.entryType } + filter.types.all)
                                        .distinct()
                                        .sorted(),
                                    sources = (feed.rows.map { row -> row.update.sourceId } + filter.sources.all)
                                        .distinct()
                                        .associateWith { sourceManager.getDisplayInfo(it).visualName() },
                                ),
                            )
                        }
                    }
                }
            }
        }

        viewModelScope.launchIO {
            downloadRuntime.statusUpdates()
                // Each tick scans the list for its row, and the progress shown needn't move more often than this
                .sampleProgress(200.milliseconds)
                .resubscribeOnFailure(this@UpdatesViewModel)
                .collect(this@UpdatesViewModel::updateDownloadState)
        }
    }

    /** Each feed with the entries whose updates say their language, those of series shown in several. */
    private fun Flow<UpdatesFeed>.withSeriesInSeveralLanguages(): Flow<Pair<UpdatesFeed, Set<Long>>> =
        flatMapLatest { feed ->
            val stated = feed.rows.map { it.update }.filter { it.chapterLanguage != null }
            languages.subscribeEntryIdsShowingSeveral(stated.map { it.entryId }).map { feed to it }
        }

    private suspend fun List<UpdatesFeedRow>.resolveUpdates(inSeveralLanguages: Set<Long>): List<ResolvedUpdate> {
        val visibleTargetCache = mutableMapOf<Long, Long>()
        val entryCache = mutableMapOf<Long, Entry?>()

        return map { row ->
            val updateWithRelations = row.update
            val update = updateWithRelations.toUpdateItem(updateWithRelations.entryType)
            val ownerEntry = entryCache.getOrPut(update.entryId) { getEntry.await(update.entryId) }
            val visibleEntryId = visibleTargetCache.getOrPut(update.entryId) {
                ownerEntry?.let { entry ->
                    entryMergeNavigationFeature.resolveNavigation(
                        EntryMergeSubject(entry.profileId, update.entryId),
                    ).visibleEntryId
                } ?: update.entryId
            }
            val entry = entryCache.getOrPut(visibleEntryId) {
                getEntry.await(visibleEntryId)
            }

            when (update) {
                is UpdateItem.EntryUpdate -> {
                    val visibleEntryTitle = entry?.displayTitle ?: updateWithRelations.entryTitle
                    ResolvedUpdate(
                        row = row,
                        update = update,
                        visibleEntryId = visibleEntryId,
                        visibleEntryTitle = visibleEntryTitle,
                        memberTitle = ownerEntry?.let { entryMergeNavigationFeature.ownTitle(it) }?.takeIf {
                            visibleEntryId != update.entryId && it != visibleEntryTitle
                        },
                        visibleCoverData = entry?.asEntryCover() ?: updateWithRelations.coverData,
                        chapterPreviewUrl = updateWithRelations.chapterPreviewUrl.takeIf { row.showsChapterPreviews },
                        chapterPreviewAspectRatio = updateWithRelations.chapterPreviewAspectRatio,
                        chapterLanguage = updateWithRelations.chapterLanguage
                            .takeIf { update.entryId in inSeveralLanguages },
                        downloadAvailable = entryDownloadActionFeature.individualAvailability(
                            downloadActionRequest(update.entryType, update.sourceId),
                        ) == EntryDownloadActionAvailability.Available,
                    )
                }
            }
        }
    }

    private fun ResolvedUpdate.toUpdatesItem(downloadStatus: EntryDownloadStatus): UpdatesItem {
        updateDownloadDetails(downloadStatus)
        val chapterId = update.update.chapterId
        return UpdatesItem(
            update = update,
            visibleEntryId = visibleEntryId,
            visibleEntryTitle = visibleEntryTitle,
            memberTitle = memberTitle,
            visibleCoverData = visibleCoverData,
            chapterPreviewUrl = chapterPreviewUrl,
            chapterPreviewAspectRatio = chapterPreviewAspectRatio,
            chapterLanguage = chapterLanguage,
            downloadStateProvider = { downloadStatus.state },
            downloadProgressProvider = { downloadProgress[chapterId] ?: 0 },
            downloadFailureProvider = { downloadFailures[chapterId] },
            downloadAvailable = downloadAvailable,
            selected = update.key in selectedKeys,
        )
    }

    /** A feed row with its entry resolved, waiting for the download state it is shown with. */
    private class ResolvedUpdate(
        val row: UpdatesFeedRow,
        val update: UpdateItem.EntryUpdate,
        val visibleEntryId: Long,
        val visibleEntryTitle: String,
        val memberTitle: String?,
        val visibleCoverData: EntryCover,
        val chapterPreviewUrl: String?,
        val chapterPreviewAspectRatio: Float?,
        val chapterLanguage: String?,
        val downloadAvailable: Boolean,
    )

    private fun downloadStatus(update: UpdatesWithRelations): EntryDownloadStatus {
        return downloadRuntime.status(
            type = update.entryType,
            childId = update.chapterId,
            childName = update.chapterName,
            childScanlator = update.scanlator,
            childUrl = update.chapterUrl,
            entryTitle = update.entryDownloadTitle,
            sourceId = update.sourceId,
        ) ?: EntryDownloadStatus(update.entryType, update.chapterId, EntryDownloadState.NOT_DOWNLOADED)
    }

    suspend fun updateLibrary(): LibraryUpdateStart = libraryUpdateQueue.startNow()

    /**
     * Update status of downloads.
     *
     * @param download download object containing progress.
     */
    private fun updateDownloadState(download: EntryDownloadStatus) {
        updateDownloadDetails(download)
        mutableState.update { state ->
            val modifiedIndex = state.items.indexOfFirst {
                it.update is UpdateItem.EntryUpdate &&
                    it.update.entryType == download.entryType &&
                    it.update.update.chapterId == download.chapterId
            }
            if (modifiedIndex < 0) return@update state
            val item = state.items[modifiedIndex]
            if (item.downloadStateProvider() == download.state) return@update state

            val newItems = state.items.toMutableList()
            newItems[modifiedIndex] = item.copy(downloadStateProvider = { download.state })
            state.copy(list = state.list.copy(items = newItems))
        }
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

    fun downloadChapters(items: List<UpdatesItem>, action: ChapterDownloadAction) {
        if (!canUseDownloadActions(items)) return
        val chapterItems = items.filter { it.update is UpdateItem.EntryUpdate }
        if (chapterItems.isEmpty()) return
        viewModelScope.launch {
            when (action) {
                ChapterDownloadAction.START, ChapterDownloadAction.RETRY -> {
                    downloadChapters(chapterItems)
                }
                ChapterDownloadAction.START_NOW -> downloadChapters(chapterItems, startNow = true)
                ChapterDownloadAction.CANCEL -> {
                    chapterItems.forEach { cancelDownload(it.update as UpdateItem.EntryUpdate) }
                }
                ChapterDownloadAction.DELETE -> {
                    deletion.deleteDownloads(chapterItems.toWorkItems())
                }
            }
            toggleAllSelection(false)
        }
    }

    fun isOpenApplicable(item: UpdatesItem): Boolean = entryOpenFeature.isApplicable(item.update.entryType)

    /** Opens the update's chapter; null when its entry or chapter is gone. */
    suspend fun openUpdate(context: PlatformContext, item: UpdatesItem): EntryOpenResult? {
        val entry = entryRepository.getEntryById(item.visibleEntryId) ?: return null
        val chapterId = when (val update = item.update) {
            is UpdateItem.EntryUpdate -> update.update.chapterId
        }
        val chapter = entryChapterRepository.getChapterById(chapterId) ?: return null
        return entryOpenFeature.open(context, entry, chapter)
    }

    fun runChapterWork(item: UpdatesItem, kind: ChapterWork.Kind, action: ChapterWorkAction) {
        viewModelScope.launch {
            val items = listOf(item).toWorkItems()
            if (items.isNotEmpty()) kind.run(items, action, workStatuses.value.of(kind.presentation.feature.kind))
        }
    }

    fun canUseDownloadActions(items: List<UpdatesItem>): Boolean {
        val requests = items.mapNotNull { item ->
            val update = item.update as? UpdateItem.EntryUpdate ?: return@mapNotNull null
            downloadActionRequest(update.entryType, update.sourceId)
        }
        if (requests.size != items.size) return false
        return entryDownloadActionFeature.individualSelectionAvailability(requests) ==
            EntryDownloadActionAvailability.Available
    }

    private fun cancelDownload(update: UpdateItem.EntryUpdate) {
        val result = entryDownloadActionFeature.cancel(
            request = downloadActionRequest(update.entryType, update.sourceId),
            chapterId = update.update.chapterId,
        )
        if (result is EntryDownloadCancellationResult.Cancelled) {
            updateDownloadState(result.status)
        }
    }

    fun markUpdatesConsumed(updates: List<UpdatesItem>, consumed: Boolean) {
        marker.markChapters(viewModelScope, snackbarHostState, consumed) { updates.entryChapterSelections() }
        toggleAllSelection(false)
    }

    /**
     * Bookmarks the given list of chapters.
     * @param updates the list of chapters to bookmark.
     */
    fun bookmarkUpdates(updates: List<UpdatesItem>, bookmark: Boolean) {
        viewModelScope.launchNonCancellable {
            updates.entryChapterSelections()
                .forEach { (entry, chapters) ->
                    val _ = entryBookmarkFeature.setBookmarked(entry, chapters, bookmark)
                }
        }
        toggleAllSelection(false)
    }

    fun hasBookmarkAction(updates: List<UpdatesItem>, bookmark: Boolean): Boolean {
        return updates.hasBookmarkAction(
            bookmark = bookmark,
            feature = entryBookmarkFeature,
        )
    }

    fun hasConsumedAction(updates: List<UpdatesItem>, consumed: Boolean): Boolean {
        return updates.hasConsumedAction(
            consumed = consumed,
            canSetConsumed = entryConsumptionFeature::canSetConsumed,
        )
    }

    /**
     * Downloads the given list of chapters with the manager.
     * @param updatesItem the list of chapters to download.
     */
    private fun downloadChapters(updatesItem: List<UpdatesItem>, startNow: Boolean = false) {
        viewModelScope.launchNonCancellable {
            val chapterUpdates = updatesItem.mapNotNull { it.update as? UpdateItem.EntryUpdate }
            val groupedUpdates = chapterUpdates.groupBy { it.update.entryId }.values
            for (updates in groupedUpdates) {
                val entryId = updates.first().update.entryId
                val entry = getEntry.await(entryId) ?: continue
                val chapters = updates.mapNotNull { entryChapterRepository.getChapterById(it.update.chapterId) }
                val _ = entryDownloadActionFeature.download(
                    entry = entry,
                    chapters = chapters,
                    startNow = startNow,
                )
            }
        }
    }

    fun askDeleteDownloads(items: List<UpdatesItem>) {
        viewModelScope.launch {
            deletion.askDownloads(items.toWorkItems(), onConfirm = { toggleAllSelection(false) })
        }
    }

    private suspend fun List<UpdatesItem>.toWorkItems(): List<ChapterWorkItem> = mapNotNull { item ->
        val update = item.update as? UpdateItem.EntryUpdate ?: return@mapNotNull null
        ChapterWorkItem(
            entry = getEntry.await(update.update.entryId) ?: return@mapNotNull null,
            chapter = entryChapterRepository.getChapterById(update.update.chapterId) ?: return@mapNotNull null,
            downloadState = item.downloadStateProvider(),
        )
    }

    fun toggleSelection(
        item: UpdatesItem,
        selected: Boolean,
        fromLongPress: Boolean = false,
    ) {
        mutableState.update { state ->
            val newItems = state.items.toMutableList().apply {
                val selectedIndex = indexOfFirst { it.update.key == item.update.key }
                if (selectedIndex < 0) return@apply

                val selectedItem = get(selectedIndex)
                if (selectedItem.selected == selected) return@apply

                val firstSelection = none { it.selected }
                set(selectedIndex, selectedItem.copy(selected = selected))
                selectedKeys.addOrRemove(item.update.key, selected)

                if (selected && fromLongPress) {
                    selectionState.updateRangeSelection(selectedIndex, firstSelection).forEach {
                        val inbetweenItem = get(it)
                        if (!inbetweenItem.selected) {
                            selectedKeys.add(inbetweenItem.update.key)
                            set(it, inbetweenItem.copy(selected = true))
                        }
                    }
                } else if (!fromLongPress) {
                    selectionState.updateSelectionBounds(
                        selectedIndex = selectedIndex,
                        selected = selected,
                        firstSelectedIndex = indexOfFirst { it.selected },
                        lastSelectedIndex = indexOfLast { it.selected },
                    )
                }
            }
            state.copy(list = state.list.copy(items = newItems))
        }
    }

    /** Selects or deselects the updates of a group together, as its single row stands for them all. */
    fun setGroupSelection(items: List<UpdatesItem>, selected: Boolean) {
        val keys = items.mapTo(mutableSetOf()) { it.update.key }
        mutableState.update { state ->
            val newItems = state.items.map {
                if (it.update.key !in keys) return@map it
                selectedKeys.addOrRemove(it.update.key, selected)
                it.copy(selected = selected)
            }
            state.copy(list = state.list.copy(items = newItems))
        }
        selectionState.reset()
    }

    fun toggleGroupExpanded(key: String) {
        mutableState.update {
            val groups = it.list.expandedGroups
            it.copy(list = it.list.copy(expandedGroups = if (key in groups) groups - key else groups + key))
        }
    }

    fun toggleAllSelection(selected: Boolean) {
        mutableState.update { state ->
            val newItems = state.items.map {
                selectedKeys.addOrRemove(it.update.key, selected)
                it.copy(selected = selected)
            }
            state.copy(list = state.list.copy(items = newItems))
        }

        selectionState.reset()
    }

    fun invertSelection() {
        mutableState.update { state ->
            val newItems = state.items.map {
                selectedKeys.addOrRemove(it.update.key, !it.selected)
                it.copy(selected = !it.selected)
            }
            state.copy(list = state.list.copy(items = newItems))
        }
        selectionState.reset()
    }

    fun setDialog(dialog: Dialog?) {
        mutableState.update { it.copy(dialog = dialog) }
    }

    fun resetNewUpdatesCount() {
        libraryPreferences.newUpdatesCount.set(0)
    }

    fun showFilterDialog() {
        mutableState.update { it.copy(dialog = Dialog.FilterSheet) }
    }

    private data class UpdatesData(
        val feed: UpdatesFeed,
        val inSeveralLanguages: Set<Long>,
        val filter: UpdatesFeedFilter,
    )

    /**
     * What the feed's filters left out, and what there is to filter by.
     *
     * @param entryTypes the types of the window's updates, so the sheet offers only types that can match, and of
     * the ones already filtered by, so they can be cleared.
     * @param sources names by id of the sources of the window's updates and of the ones already filtered by.
     */
    @Immutable
    data class FeedSummary(
        val filter: UpdatesFeedFilter = UpdatesFeedFilter(),
        val hiddenByFilters: Int = 0,
        val fromHiddenSources: Int = 0,
        val entryTypes: List<EntryType> = emptyList(),
        val sources: Map<Long, String> = emptyMap(),
    )

    /**
     * The updates and the rows they are shown as. The rows are made with the list, so those of a feed that arrives are
     * sorted into days where it is read instead of by the screen as it is drawn.
     */
    @Immutable
    data class UpdatesList(
        val items: List<UpdatesItem> = listOf(),
        val expandedGroups: Set<String> = emptySet(),
    ) {
        val uiModels: List<UpdatesUiModel<UpdatesItem>> = items.toUpdatesUiModels(
            dateProvider = { it.update.dateFetch.toLocalDate() },
            entryIdProvider = { it.visibleEntryId },
            expandedGroups = expandedGroups,
        )
    }

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val list: UpdatesList = UpdatesList(),
        val feed: FeedSummary = FeedSummary(),
        val dialog: Dialog? = null,
    ) {
        val items: List<UpdatesItem> get() = list.items
        val selected = items.filter { it.selected }
        val selectionMode = selected.isNotEmpty()
    }

    sealed interface Dialog {
        data object FilterSheet : Dialog
    }

    private suspend fun List<UpdatesItem>.entryChapterSelections(): List<EntryChapters> {
        return mapNotNull { it.update as? UpdateItem.EntryUpdate }
            .groupBy { it.update.entryId }
            .mapNotNull { (entryId, updates) ->
                val entry = getEntry.await(entryId) ?: return@mapNotNull null
                val chapters = updates.mapNotNull { entryChapterRepository.getChapterById(it.update.chapterId) }
                EntryChapters(entry, chapters)
            }
            .filter { it.chapters.isNotEmpty() }
    }

    private fun downloadActionRequest(type: EntryType, sourceId: Long): EntryDownloadActionRequest {
        return EntryDownloadActionRequest(type, setOf(sourceId))
    }
}

@Immutable
data class UpdatesItem(
    val update: UpdateItem,
    val visibleEntryId: Long,
    val visibleEntryTitle: String,
    /** The merged member's own title; null unless it differs from [visibleEntryTitle]. */
    val memberTitle: String?,
    val visibleCoverData: EntryCover,
    /** The chapter's still; null when its source gave none or the series shown hides chapter previews. */
    val chapterPreviewUrl: String?,
    /** The still's width divided by its height; null when its source didn't say. */
    val chapterPreviewAspectRatio: Float?,
    /** The language the chapter is in, while its series shows several. */
    val chapterLanguage: String?,
    val downloadStateProvider: () -> EntryDownloadState,
    val downloadProgressProvider: () -> Int,
    /** Why the chapter's download failed; null unless it did. */
    val downloadFailureProvider: () -> String?,
    val downloadAvailable: Boolean = true,
    val selected: Boolean = false,
)

internal fun List<UpdatesItem>.hasBookmarkAction(
    bookmark: Boolean,
    feature: EntryBookmarkFeature,
): Boolean {
    val entryUpdates = mapNotNull { it.update as? UpdateItem.EntryUpdate }
    if (entryUpdates.size != size) return false
    val targets = entryUpdates.map { EntryBookmarkTarget(it.entryType, it.bookmarkStatus()) }
    return feature.selectionAvailability(targets, bookmark) == EntryBookmarkAvailability.Available
}

internal fun List<UpdatesItem>.hasConsumedAction(
    consumed: Boolean,
    canSetConsumed: (entryType: EntryType, status: EntryConsumptionStatus, consumed: Boolean) -> Boolean,
): Boolean {
    return mapNotNull { it.update as? UpdateItem.EntryUpdate }
        .any { canSetConsumed(it.entryType, it.consumptionStatus(), consumed) }
}

private fun UpdateItem.EntryUpdate.consumptionStatus(): EntryConsumptionStatus {
    return EntryConsumptionStatus(
        consumed = update.read,
        hasPartialProgress = !update.read && update.started,
    )
}

private fun UpdateItem.EntryUpdate.bookmarkStatus(): EntryBookmarkStatus {
    return EntryBookmarkStatus(bookmarked = update.bookmark)
}
