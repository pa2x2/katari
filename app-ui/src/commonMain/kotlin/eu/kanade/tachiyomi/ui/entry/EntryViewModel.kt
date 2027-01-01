package eu.kanade.tachiyomi.ui.entry

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.child.EntryChildOrderResult
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.EntryChildProgressRequest
import app.katari.entry.interactions.child.EntryChildProgressResult
import app.katari.entry.interactions.child.EntryScanlatorFilterFeature
import app.katari.entry.interactions.child.EntryScanlatorFilterObservationResult
import app.katari.entry.interactions.child.EntryScanlatorFilterScope
import app.katari.entry.interactions.child.EntryScanlatorFilterStateResult
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import app.katari.entry.interactions.merge.EntryMergeCandidateFeature
import app.katari.entry.interactions.migration.EntryMigrationAvailability
import app.katari.entry.interactions.migration.EntryMigrationFeature
import app.katari.entry.interactions.migration.EntryMigrationSelectionResult
import app.katari.entry.interactions.migration.EntryMigrationSubject
import app.katari.entry.interactions.navigation.EntryContinueFeature
import app.katari.entry.interactions.navigation.EntryContinueResult
import app.katari.entry.interactions.navigation.EntryContinueTargetResult
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.presentation.entry.EntryMergeListActions
import eu.kanade.presentation.entry.chapterwork.toWorkItems
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.EntryCoverPage
import eu.kanade.tachiyomi.source.entry.ChapterAccess
import eu.kanade.tachiyomi.source.entry.ChapterKind
import eu.kanade.tachiyomi.source.entry.EntryContentRating
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.ui.base.viewmodel.GatedStateViewModel
import eu.kanade.tachiyomi.ui.entry.chapters.ChapterListEmptiedBy
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterDisplaySettings
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterMarks
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterPresentation
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterSelection
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterVersionRow
import eu.kanade.tachiyomi.ui.entry.chapters.EntryMergeVersion
import eu.kanade.tachiyomi.ui.entry.chapters.EntryMergeVersionFailure
import eu.kanade.tachiyomi.ui.entry.chapters.buildChapterPresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWork
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkHost
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.deletion.ChapterDeletion
import eu.kanade.tachiyomi.ui.entry.downloads.EntryChapterDownloads
import eu.kanade.tachiyomi.ui.entry.library.EntryLibraryModel
import eu.kanade.tachiyomi.ui.entry.members.EntryMembers
import eu.kanade.tachiyomi.ui.entry.members.MergedEntrySummary
import eu.kanade.tachiyomi.ui.entry.merge.EntryMergeModel
import eu.kanade.tachiyomi.ui.entry.merge.MergeWithFlow
import eu.kanade.tachiyomi.ui.entry.olderchapters.EntryOlderChapters
import eu.kanade.tachiyomi.ui.entry.olderchapters.OlderChaptersStatus
import eu.kanade.tachiyomi.ui.entry.preview.EntryPreviewModel
import eu.kanade.tachiyomi.ui.entry.refresh.EntryRefreshFailure
import eu.kanade.tachiyomi.ui.entry.refresh.EntrySourceRefresh
import eu.kanade.tachiyomi.ui.entry.refresh.withFixes
import eu.kanade.tachiyomi.util.lang.toStoredDisplayName
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.pausedWhileUnsubscribed
import tachiyomi.core.common.util.lang.resubscribeOnFailure
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.SetEntryDefaultChapterFlags
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.DuplicateEntryCandidate
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryChapterGroup
import tachiyomi.domain.entry.model.EntryLanguages
import tachiyomi.domain.entry.model.isLockedAt
import tachiyomi.domain.entry.repository.ChapterGroupExpansionRepository
import tachiyomi.domain.entry.repository.EntryChapterGroupRepository
import tachiyomi.domain.entry.repository.EntryLanguageRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.repository.MergedMemberExpansionRepository
import tachiyomi.domain.entry.service.EntryChapterFilters
import tachiyomi.domain.entry.service.EntryChapterProgress
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.SectionExpansion
import tachiyomi.domain.entry.service.canChooseMergeKind
import tachiyomi.domain.entry.service.expansionSession
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.update.model.EntryUpdateOutcome
import tachiyomi.domain.library.update.repository.LibraryUpdateReportRepository
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import kotlin.math.ceil
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

@AssistedInject
class EntryViewModel(
    @Assisted private val context: PlatformContext,
    @Assisted private val entryId: Long,
    @Assisted private val isFromSource: Boolean,
    @Assisted bypassMerge: Boolean,
    private val libraryPreferences: LibraryPreferences,
    private val downloadRuntime: EntryDownloadRuntimeFeature,
    private val entryMigrationFeature: EntryMigrationFeature,
    private val entryContinueFeature: EntryContinueFeature,
    private val entryChildListFeature: EntryChildListFeature,
    private val entryScanlatorFilterFeature: EntryScanlatorFilterFeature,
    private val entryLanguageRepository: EntryLanguageRepository,
    private val entryMergeCandidateFeature: EntryMergeCandidateFeature,
    private val getEntry: GetEntry,
    private val setEntryDefaultChapterFlags: SetEntryDefaultChapterFlags,
    private val entryRepository: EntryRepository,
    private val entryProgressRepository: EntryProgressRepository,
    private val updateReportRepository: LibraryUpdateReportRepository,
    mergedMemberExpansionRepository: MergedMemberExpansionRepository,
    private val entryChapterGroupRepository: EntryChapterGroupRepository,
    chapterGroupExpansionRepository: ChapterGroupExpansionRepository,
    private val sourceManager: SourceManager,
    membersFactory: EntryMembers.Factory,
    sourceRefreshFactory: EntrySourceRefresh.Factory,
    previewFactory: EntryPreviewModel.Factory,
    mergeFactory: EntryMergeModel.Factory,
    mergeWithFactory: MergeWithFlow.Factory,
    libraryFactory: EntryLibraryModel.Factory,
    displaySettingsFactory: EntryChapterDisplaySettings.Factory,
    marksFactory: EntryChapterMarks.Factory,
    downloadsFactory: EntryChapterDownloads.Factory,
    private val olderChapters: EntryOlderChapters,
    chapterWorkPresentations: Set<ChapterWorkPresentation>,
    deletionFactory: ChapterDeletion.Factory,
) : GatedStateViewModel<EntryViewModel.State>(State.Loading) {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(context: PlatformContext, entryId: Long, isFromSource: Boolean, bypassMerge: Boolean): EntryViewModel
    }

    val snackbarHostState = SnackbarHostState()

    private val deletion = deletionFactory.create(viewModelScope)

    /** Background work on the listed chapters; chapters to work on that are not downloaded yet are downloaded. */
    val chapterWork = ChapterWork(
        host = ChapterWorkHost(
            scope = viewModelScope,
            context = context,
            snackbarHostState = snackbarHostState,
            deletion = deletion,
            download = { chapters ->
                val ids = chapters.mapTo(HashSet()) { it.id }
                downloads.start(successState?.chapters.orEmpty().filter { it.id in ids }, startNow = false)
            },
        ),
        presentations = chapterWorkPresentations,
    )

    private val successState: State.Success?
        get() = mutableState.value as? State.Success

    private val stateAccess = object : EntryStateAccess {
        override val loaded: State.Success?
            get() = successState

        override fun update(transform: (State.Success) -> State.Success) = updateSuccessState(transform)
    }

    private val members = membersFactory.create(entryId, bypassMerge)

    val sourceRefresh: EntrySourceRefresh = sourceRefreshFactory.create(
        viewModelScope,
        context,
        snackbarHostState,
        stateAccess,
        members,
    )

    val preview: EntryPreviewModel = previewFactory.create(
        scope = viewModelScope,
        gatedScope = gatedScope,
        context = context,
        entryId = entryId,
        state = stateAccess,
        members = members,
        sourceRefresh = sourceRefresh,
        chapterItems = { entry -> downloads.chapterItems(members.displayedChapters(), entry) },
    )

    val mergeWith: MergeWithFlow = mergeWithFactory.create(viewModelScope, onMerged = {})

    val merge: EntryMergeModel = mergeFactory.create(
        viewModelScope,
        context,
        stateAccess,
        members,
        snackbarHostState,
        mergeWith,
    )

    val library: EntryLibraryModel = libraryFactory.create(
        viewModelScope,
        context,
        snackbarHostState,
        stateAccess,
        members,
    )

    val selection = EntryChapterSelection(stateAccess)

    val displaySettings: EntryChapterDisplaySettings = displaySettingsFactory.create(
        viewModelScope,
        context,
        snackbarHostState,
        stateAccess,
        members,
    )

    val marks: EntryChapterMarks = marksFactory.create(
        viewModelScope,
        stateAccess,
        selection,
        snackbarHostState,
    )

    val downloads: EntryChapterDownloads = downloadsFactory.create(
        scope = viewModelScope,
        context = context,
        snackbarHostState = snackbarHostState,
        state = stateAccess,
        members = members,
        selection = selection,
        library = library,
        deletion = deletion,
    )

    private val memberExpansion = mergedMemberExpansionRepository.expansionSession(
        scope = viewModelScope,
        memberIds = mutableState.filterIsInstance<State.Success>().map { it.memberIds },
    )

    private val groupExpansion = chapterGroupExpansionRepository.expansionSession(
        scope = viewModelScope,
        entryIds = mutableState.filterIsInstance<State.Success>().map { it.memberIds },
    )

    val chapterSwipeStartAction = libraryPreferences.swipeToEndAction.get()
    val chapterSwipeEndAction = libraryPreferences.swipeToStartAction.get()

    private var duplicateObservationJob: Job? = null

    /**
     * Helper function to update the UI state only if it's currently in success state
     */
    private inline fun updateSuccessState(func: (State.Success) -> State.Success) {
        mutableState.update {
            when (it) {
                State.Loading -> it
                State.Error -> it
                is State.Success -> func(it)
            }
        }
    }

    init {
        observeChildProgressLabels()
        observeReading()
        observeMemberFailures()
        observeScanlatorFilter()
        observeLanguages()
        observeDownloadedOnly()
        observeContinueTarget()
        observeUnlocks()
        observeExpandedMembers()
        observeChapterGroups()
        observeOlderChapters()
        observeExpandedGroups()
        observeMergedEntry()

        gatedScope.launchIO {
            // Chapter items read their download states when built, so a change to the downloads builds them again
            val downloadChanges = downloadRuntime.changes.pausedWhileUnsubscribed()
            // A source installed while the entry is open, such as from its missing-source sheet, replaces the stub
            combine(members.entryAndChapters(), downloadChanges, sourceManager.sources) { entryAndChapters, _, _ ->
                entryAndChapters
            }
                .collectLatest { (entry, chapters) ->
                    preview.observeConfig(entry)
                    val mergePresentation = members.presentation(entry)
                    updateSuccessState {
                        it.copy(
                            entry = entry,
                            source = sourceManager.getOrStub(entry.source),
                            sourceName = mergePresentation.sourceName,
                            sourceSearchQuery = mergePresentation.sourceSearchQuery,
                            isMultiSource = mergePresentation.isMultiSource,
                            missingSourceByMemberId = mergePresentation.missingSourceByMemberId,
                            contentRating = mergePresentation.contentRating,
                            memberIds = mergePresentation.memberIds,
                            memberTitleById = mergePresentation.memberTitleById,
                            memberSourceNameById = mergePresentation.memberSourceNameById,
                            mergeTargetId = mergePresentation.mergeTargetId,
                            mergeGroupMemberIds = mergePresentation.mergeGroupMemberIds,
                            mergeKind = mergePresentation.mergeKind,
                            chapters = downloads.chapterItems(chapters, entry),
                            duplicateCandidates = if (it.isFromSource && !entry.favorite) {
                                it.duplicateCandidates
                            } else {
                                emptyList()
                            },
                        ).rebuildChapterPresentation()
                    }
                }
        }

        viewModelScope.launchIO {
            val entry = getEntry.await(entryId)
            if (entry == null) {
                mutableState.update { State.Error }
                return@launchIO
            }

            val mergePresentation = members.presentation(entry)
            val chapters = downloads.chapterItems(members.displayedChapters(), entry)
            val scanlatorFilterState = entryScanlatorFilterFeature.state(
                EntryScanlatorFilterScope(entry, mergePresentation.memberIds),
            )
            val languages = EntryLanguages(entryLanguageRepository.getByEntryIds(mergePresentation.memberIds))

            if (!entry.favorite) {
                setEntryDefaultChapterFlags.await(listOf(entry.id))
            }

            val membersNeedingRefresh = members.needingRefresh(current = null)
            val needRefreshInfo = if (mergePresentation.memberIds.size > 1) {
                membersNeedingRefresh.any { !it.initialized }
            } else {
                !entry.initialized
            }
            val needRefreshChapter = if (mergePresentation.memberIds.size > 1) {
                membersNeedingRefresh.isNotEmpty()
            } else {
                // An entry never fetched here, such as one that arrived by sync with only the chapters read elsewhere,
                // lists its source's chapters as a merge member does
                chapters.isEmpty() || !entry.initialized
            }

            // Show what we have earlier
            preview.observeConfig(entry)
            mutableState.update {
                State.Success(
                    entry = entry,
                    source = sourceManager.getOrStub(entry.source),
                    sourceName = mergePresentation.sourceName,
                    sourceSearchQuery = mergePresentation.sourceSearchQuery,
                    isMultiSource = mergePresentation.isMultiSource,
                    missingSourceByMemberId = mergePresentation.missingSourceByMemberId,
                    contentRating = mergePresentation.contentRating,
                    memberIds = mergePresentation.memberIds,
                    memberTitleById = mergePresentation.memberTitleById,
                    memberSourceNameById = mergePresentation.memberSourceNameById,
                    mergeTargetId = mergePresentation.mergeTargetId,
                    mergeGroupMemberIds = mergePresentation.mergeGroupMemberIds,
                    mergeKind = mergePresentation.mergeKind,
                    isFromSource = isFromSource,
                    chapters = chapters,
                    childListFeature = entryChildListFeature,
                    scanlatorFilterFeature = entryScanlatorFilterFeature,
                    scanlatorFilterState = scanlatorFilterState,
                    languages = languages,
                    duplicateCandidates = emptyList(),
                    isRefreshingData = needRefreshInfo || needRefreshChapter,
                    dialog = null,
                    hideMissingChapters = libraryPreferences.hideMissingChapters.get(),
                    downloadedOnly = libraryPreferences.downloadedOnly.get(),
                )
            }

            observeDuplicateCandidates()

            // Fetch info-chapters when needed
            if (viewModelScope.isActive && (needRefreshInfo || needRefreshChapter)) {
                sourceRefresh.launch(
                    manualFetch = false,
                    fetchInfo = needRefreshInfo,
                    fetchChapters = needRefreshChapter,
                ).join()
            }
        }
    }

    /** Reads the chapters' locks again when a scheduled chapter's time comes, so it shows and counts as open. */
    private fun observeUnlocks() {
        gatedScope.launchIO {
            mutableState
                .filterIsInstance<State.Success>()
                .map { it.nextUnlockAt }
                .distinctUntilChanged()
                .collectLatest { unlockAt ->
                    if (unlockAt == null) return@collectLatest
                    // Continue's query tells the time in whole seconds, so it reads the chapter as locked until the next one
                    val opensAt = ceil(unlockAt / 1000.0).toLong() * 1000
                    delay((opensAt - Clock.System.now().toEpochMilliseconds()).milliseconds)
                    updateSuccessState {
                        it.copy(lockTime = Clock.System.now().toEpochMilliseconds()).rebuildChapterPresentation()
                    }
                }
        }
    }

    /** Follows what the pick reads: the chapters and where each was left, as Continue itself picks anew when pressed. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeContinueTarget() {
        gatedScope.launchIO {
            mutableState
                .filterIsInstance<State.Success>()
                .map { successState ->
                    ContinueTargetRequest(
                        entry = successState.entry,
                        memberIds = successState.memberIds,
                        downloadedOnly = successState.downloadedOnly,
                        scanlatorFilterState = successState.scanlatorFilterState,
                        languages = successState.languages,
                        chapters = successState.chapters.map { item ->
                            ContinueTargetChapter(
                                id = item.chapter.id,
                                read = item.chapter.read,
                                bookmark = item.chapter.bookmark,
                                kind = item.chapter.kind,
                                isDownloaded = item.isDownloaded,
                                locked = item.chapter.isLockedAt(successState.lockTime),
                            )
                        },
                    )
                }
                .distinctUntilChanged()
                .flatMapLatest { request ->
                    combine(request.memberIds.map(entryProgressRepository::getByEntryIdAsFlow)) { it.toList() }
                        .distinctUntilChanged()
                        .map { request }
                }
                .map { request ->
                    when (val result = entryContinueFeature.nextTarget(request.entry)) {
                        is EntryContinueTargetResult.Available -> result.chapter.id
                        EntryContinueTargetResult.Inapplicable,
                        EntryContinueTargetResult.NoNext,
                        -> null
                    }
                }
                .collectLatest { chapterId ->
                    updateSuccessState {
                        val currentChapterId = chapterId ?: it.chapterToWaitAt()?.id
                        if (it.continueTargetChapterId == chapterId && it.currentChapterId == currentChapterId) {
                            return@updateSuccessState it
                        }
                        it.copy(continueTargetChapterId = chapterId, currentChapterId = currentChapterId)
                            .rebuildChapterPresentation()
                    }
                }
        }
    }

    private fun observeExpandedMembers() {
        gatedScope.launchIO {
            memberExpansion.state
                .collectLatest { expansion ->
                    updateSuccessState { it.copy(memberExpansion = expansion).rebuildChapterPresentation() }
                }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeChapterGroups() {
        gatedScope.launchIO {
            mutableState
                .filterIsInstance<State.Success>()
                .map { it.memberIds }
                .distinctUntilChanged()
                .flatMapLatest(entryChapterGroupRepository::subscribe)
                .collectLatest { groups ->
                    updateSuccessState { it.copy(chapterGroups = groups).rebuildChapterPresentation() }
                }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeOlderChapters() {
        gatedScope.launchIO {
            mutableState
                .filterIsInstance<State.Success>()
                .map { it.memberIds }
                .distinctUntilChanged()
                .flatMapLatest(olderChapters::subscribe)
                .collectLatest { status -> updateSuccessState { it.copy(olderChapters = status) } }
        }
    }

    fun retryOlderChapters() {
        val memberIds = successState?.memberIds ?: return
        viewModelScope.launchIO { olderChapters.retry(memberIds) }
    }

    private fun observeMergedEntry() {
        gatedScope.launchIO {
            mutableState.first { it is State.Success }
            members.mergedEntryChanges().collectLatest { merged ->
                updateSuccessState { it.copy(mergedEntry = merged) }
            }
        }
    }

    private fun observeExpandedGroups() {
        gatedScope.launchIO {
            groupExpansion.state
                .collectLatest { expansion ->
                    updateSuccessState { it.copy(groupExpansion = expansion).rebuildChapterPresentation() }
                }
        }
    }

    fun toggleGroupExpanded(group: ChapterGroupId) {
        val successState = successState ?: return
        if (group in successState.expandedGroupIds) selection.deselect { successState.groupOf(it.id) == group }
        groupExpansion.toggle(group, successState.currentGroupId)
    }

    /** Selects the chapters of [group] the filters show, opening it so they're in sight, or clears them if all are. */
    fun toggleGroupSelection(group: ChapterGroupId) {
        val successState = successState ?: return
        val groupItems = successState.processedChapters.filter { successState.groupOf(it.id) == group }
        if (groupItems.isEmpty()) return
        if (groupItems.all(EntryChapterList.Item::selected)) {
            selection.deselect { successState.groupOf(it.id) == group }
            return
        }
        if (group !in successState.expandedGroupIds) groupExpansion.toggle(group, successState.currentGroupId)
        selection.selectShown { successState.groupOf(it.id) == group }
    }

    /** Unfolds or folds the other titles' copies of [chapterId]'s chapter in a versions merge. */
    fun toggleVersionsExpanded(chapterId: Long) {
        updateSuccessState { state ->
            val expanded = state.expandedVersionIds
            state.copy(
                expandedVersionIds = if (chapterId in expanded) expanded - chapterId else expanded + chapterId,
            ).rebuildChapterPresentation()
        }
    }

    /** Selects the chapters of a parts merge's [memberId] the filters show, opening it, or clears them if all are. */
    fun toggleMemberSelection(memberId: Long) {
        val successState = successState ?: return
        val memberItems = successState.processedChapters.filter { it.chapter.entryId == memberId }
        if (memberItems.isEmpty()) return
        if (memberItems.all(EntryChapterList.Item::selected)) {
            selection.deselect { it.entryId == memberId }
            return
        }
        if (memberId !in successState.expandedMemberIds) memberExpansion.toggle(memberId, successState.currentMemberId)
        selection.selectShown { it.entryId == memberId }
    }

    fun toggleMemberExpanded(memberId: Long) {
        val successState = successState ?: return
        // Chapters hidden by collapsing stay out of the selection, so selection actions only reach chapters in sight.
        if (memberId in successState.expandedMemberIds) selection.deselect { it.entryId == memberId }
        memberExpansion.toggle(memberId, successState.currentMemberId)
    }

    /** A merge's header lists each member whose last refresh or update failed, so it follows their update status. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeMemberFailures() {
        gatedScope.launchIO {
            mutableState
                .filterIsInstance<State.Success>()
                .map { it.memberIds.takeIf { ids -> ids.size > 1 }.orEmpty() }
                .distinctUntilChanged()
                .flatMapLatest { memberIds ->
                    if (memberIds.isEmpty()) {
                        flowOf(emptyMap())
                    } else {
                        combine(memberIds.map(updateReportRepository::subscribeStatus)) { statuses ->
                            statuses.filterNotNull()
                                .filter { it.outcome == EntryUpdateOutcome.FAILED }
                                .associate { it.entryId to EntryMergeVersionFailure(it.error, it.decidedAt) }
                        }
                    }
                }
                .distinctUntilChanged()
                .collectLatest { failures ->
                    updateSuccessState { it.copy(memberFailures = failures).rebuildChapterPresentation() }
                }
        }
        gatedScope.launchIO {
            sourceRefresh.failuresToReveal.collect(::revealFailures)
        }
    }

    private val titleReveals = Channel<Long>(Channel.CONFLATED)

    /** A title of the merge to show in the chapters' tab, such as one that failed to refresh. */
    val titlesToReveal: Flow<Long> = titleReveals.receiveAsFlow()

    /** Shows where the first of the [memberIds]' failures is listed: among the versions, or in its title's header. */
    private fun revealFailures(memberIds: List<Long>) {
        val loaded = successState ?: return
        if (loaded.mergeKind == MergeKind.VERSIONS) updateSuccessState { it.copy(versionsExpanded = true) }
        loaded.memberIds.firstOrNull { it in memberIds }?.let(titleReveals::trySend)
    }

    val mergeListActions = EntryMergeListActions(
        onToggleCopies = ::toggleVersionsExpanded,
        onToggleVersions = { updateSuccessState { it.copy(versionsExpanded = !it.versionsExpanded) } },
        onSelectTitle = ::toggleMemberSelection,
        onRetryTitle = { sourceRefresh.retry(it) },
        onFixTitle = { sourceRefresh.openFix(it) },
        onOpenTitleWebView = { memberId: Long -> sourceRefresh.openWebView(memberId) }
            .takeIf { sourceRefresh.opensWebView },
    )

    /**
     * A versions merge lists and continues from the title last read from, and chapters in several languages go on in
     * the one last read, so both follow the progress.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeReading() {
        gatedScope.launchIO {
            mutableState
                .filterIsInstance<State.Success>()
                .map { state ->
                    val follows = state.mergeKind == MergeKind.VERSIONS || state.languages.showsSeveral
                    state.mergeKind to state.memberIds.takeIf { follows }.orEmpty()
                }
                .distinctUntilChanged()
                .flatMapLatest { (mergeKind, memberIds) ->
                    if (memberIds.isEmpty()) {
                        flowOf(MergedReading(mergeKind, readingMemberId = null))
                    } else {
                        // Which copies another title has too follows the chapters, so it is decided again as they change
                        val chapters = mutableState.filterIsInstance<State.Success>()
                            .map { state -> state.entry to state.chapters.map(EntryChapterList.Item::chapter) }
                            .distinctUntilChanged()
                        combine(memberIds.map(entryProgressRepository::getByEntryIdAsFlow)) { states ->
                            states.flatMap { it }
                        }
                            .combine(chapters) { progress, (entry, chapters) ->
                                MergedReading.fromProgress(mergeKind, entry, chapters, progress)
                            }
                    }
                }
                .distinctUntilChanged()
                .collectLatest { reading ->
                    updateSuccessState {
                        it.copy(readingMemberId = reading.readingMemberId, readingLanguage = reading.language)
                            .rebuildChapterPresentation()
                    }
                }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeChildProgressLabels() {
        gatedScope.launchIO {
            mutableState
                .filterIsInstance<State.Success>()
                .map { successState ->
                    // Every chapter, not only those the filters show: whether reading has started counts hidden ones.
                    EntryChildProgressRequest(
                        entry = successState.entry,
                        chapters = successState.chapters.map { it.chapter },
                        memberIds = successState.memberIds,
                    )
                }
                .distinctUntilChanged()
                .flatMapLatest { request ->
                    // Labels of the previous request stay until these arrive; clearing them would flash every
                    // chapter as unstarted.
                    when (val result = entryChildListFeature.progressLabels(request)) {
                        is EntryChildProgressResult.Available -> result.labels
                        is EntryChildProgressResult.Inapplicable -> flowOf(emptyMap())
                    }
                        .resubscribeOnFailure(this@EntryViewModel) {
                            emit(emptyMap())
                        }
                }
                .collectLatest { labels ->
                    updateSuccessState {
                        it.copy(childProgressLabels = labels, childProgressLoaded = true)
                    }
                }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeScanlatorFilter() {
        gatedScope.launchIO {
            members.displayedIdChanges()
                .flatMapLatest { (entry, memberIds) ->
                    val scope = EntryScanlatorFilterScope(entry, memberIds)
                    when (val observation = entryScanlatorFilterFeature.observe(scope)) {
                        is EntryScanlatorFilterObservationResult.Available -> observation.states.map {
                            EntryScanlatorFilterStateResult.Available(it)
                        }
                        is EntryScanlatorFilterObservationResult.Inapplicable -> flowOf(
                            EntryScanlatorFilterStateResult.Inapplicable(observation.type),
                        )
                    }
                }
                .collectLatest { scanlatorFilterState ->
                    updateSuccessState {
                        it.copy(scanlatorFilterState = scanlatorFilterState).rebuildChapterPresentation()
                    }
                }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeLanguages() {
        gatedScope.launchIO {
            members.displayedIdChanges()
                .flatMapLatest { (_, memberIds) -> entryLanguageRepository.subscribeByEntryIds(memberIds) }
                .collectLatest { languages ->
                    updateSuccessState { it.copy(languages = EntryLanguages(languages)).rebuildChapterPresentation() }
                }
        }
    }

    private fun observeDownloadedOnly() {
        gatedScope.launchIO {
            libraryPreferences.downloadedOnly.changes().collectLatest { downloadedOnly ->
                updateSuccessState { it.copy(downloadedOnly = downloadedOnly).rebuildChapterPresentation() }
            }
        }
    }

    fun turnOffDownloadedOnly() {
        libraryPreferences.downloadedOnly.set(false)
    }

    override fun onCleared() {
        super.onCleared()
        duplicateObservationJob?.cancel()
        preview.release()
    }

    /**
     * @throws IllegalStateException if the swipe action is [LibraryPreferences.ChapterSwipeAction.Disabled]
     */
    fun chapterSwipe(chapterItem: EntryChapterList.Item, swipeAction: LibraryPreferences.ChapterSwipeAction) {
        viewModelScope.launch {
            executeChapterSwipeAction(chapterItem, swipeAction)
        }
    }

    /**
     * @throws IllegalStateException if the swipe action is [LibraryPreferences.ChapterSwipeAction.Disabled]
     */
    private fun executeChapterSwipeAction(
        chapterItem: EntryChapterList.Item,
        swipeAction: LibraryPreferences.ChapterSwipeAction,
    ) {
        val chapter = chapterItem.chapter
        when (swipeAction) {
            LibraryPreferences.ChapterSwipeAction.ToggleRead -> {
                marks.markRead(listOf(chapter), !chapter.read)
            }
            LibraryPreferences.ChapterSwipeAction.ToggleBookmark -> {
                marks.bookmark(listOf(chapter), !chapter.bookmark)
            }
            LibraryPreferences.ChapterSwipeAction.Download -> {
                val downloadAction: ChapterDownloadAction = when (chapterItem.downloadState) {
                    EntryDownloadState.ERROR,
                    EntryDownloadState.DAMAGED,
                    EntryDownloadState.NOT_DOWNLOADED,
                    -> ChapterDownloadAction.START_NOW
                    EntryDownloadState.QUEUE,
                    EntryDownloadState.DOWNLOADING,
                    -> ChapterDownloadAction.CANCEL
                    EntryDownloadState.DOWNLOADED -> ChapterDownloadAction.DELETE
                    // Its row offers no such swipe
                    EntryDownloadState.KEPT -> return
                }
                downloads.runChapterActions(
                    items = listOf(chapterItem),
                    action = downloadAction,
                )
            }
            LibraryPreferences.ChapterSwipeAction.Disabled -> throw IllegalStateException()
        }
    }

    suspend fun continueEntry(context: PlatformContext, entry: Entry): EntryContinueResult =
        entryContinueFeature.continueEntry(context, entry)

    /** A single title's chapter, waiting for its source to give it while the page is still asking. */
    suspend fun awaitOnlyChapter(): EntryChapter? {
        successState?.onlyChapter?.let { return it.chapter }
        sourceRefresh.await()
        return members.displayedChapters().firstOrNull()
    }

    fun isContinueApplicable(entry: Entry): Boolean = entryContinueFeature.isApplicable(entry.type)

    fun migrationAvailable(): Boolean {
        return successState?.entry?.let(entryMigrationFeature::availability) is EntryMigrationAvailability.Available
    }

    fun migrationSubject(): EntryMigrationSubject? {
        val entry = successState?.entry ?: return null
        return (entryMigrationFeature.prepareSelection(listOf(entry)) as? EntryMigrationSelectionResult.Ready)
            ?.subjects
            ?.singleOrNull()
    }

    private fun observeDuplicateCandidates() {
        val state = successState ?: return
        if (!state.isFromSource || state.entry.favorite) return

        duplicateObservationJob?.cancel()
        duplicateObservationJob = gatedScope.launchIO {
            entryMergeCandidateFeature.observeCandidates(
                mutableState
                    .filter { it is State.Success }
                    .map { (it as State.Success).entry }
                    .distinctUntilChanged(),
            )
                .collectLatest { duplicates ->
                    updateSuccessState {
                        if (!it.isFromSource || it.entry.favorite) {
                            it.copy(duplicateCandidates = emptyList())
                        } else {
                            it.copy(duplicateCandidates = duplicates)
                        }
                    }
                }
        }
    }

    sealed interface Dialog {
        data class EditDisplayName(val entry: Entry, val initialValue: String) : Dialog
        data object OtherNames : Dialog
        data object SettingsSheet : Dialog
        data class FullCover(val page: EntryCoverPage) : Dialog
    }

    fun dismissDialog() {
        updateSuccessState { it.copy(dialog = null) }
    }

    fun askDeleteDownloads(chapters: List<EntryChapterList.Item>) {
        deletion.askDownloads(chapters.toWorkItems(), onConfirm = { selection.setAll(false) })
    }

    fun showSettingsDialog() {
        updateSuccessState { it.copy(dialog = Dialog.SettingsSheet) }
    }

    fun showCoverDialog(page: EntryCoverPage) {
        updateSuccessState { it.copy(dialog = Dialog.FullCover(page)) }
    }

    fun showOtherNames() {
        updateSuccessState { it.copy(dialog = Dialog.OtherNames) }
    }

    fun showEditDisplayNameDialog() {
        val state = successState ?: return
        updateSuccessState {
            it.copy(
                dialog = Dialog.EditDisplayName(
                    entry = state.entry,
                    initialValue = state.entry.displayTitle,
                ),
            )
        }
    }

    fun updateDisplayName(displayName: String) {
        val entry = successState?.entry ?: return
        viewModelScope.launchIO {
            val _ = entryRepository.updateDisplayName(entry.id, displayName.toStoredDisplayName(entry.title))
            dismissDialog()
        }
    }

    private data class ContinueTargetRequest(
        val entry: Entry,
        val memberIds: List<Long>,
        val downloadedOnly: Boolean,
        val scanlatorFilterState: EntryScanlatorFilterStateResult,
        val languages: EntryLanguages,
        val chapters: List<ContinueTargetChapter>,
    )

    /** What Continue's pick and the list's filters read from a chapter, so a change to any of them picks again. */
    private data class ContinueTargetChapter(
        val id: Long,
        val read: Boolean,
        val bookmark: Boolean,
        val kind: ChapterKind,
        val isDownloaded: Boolean,
        val locked: Boolean,
    )

    sealed interface State {
        @Immutable
        data object Loading : State

        @Immutable
        data object Error : State

        @Immutable
        data class Success(
            val entry: Entry,
            val source: UnifiedSource?,
            /** See [EntryMembersPresentation.sourceName]. */
            val sourceName: String,
            /** What tapping the source line searches the library for. */
            val sourceSearchQuery: String,
            val isMultiSource: Boolean,
            /** See [EntryMembersPresentation.missingSourceByMemberId]. */
            val missingSourceByMemberId: Map<Long, Long>,
            /** The highest rating among the titles shown. */
            val contentRating: EntryContentRating?,
            val memberIds: ImmutableList<Long>,
            val memberTitleById: Map<Long, String>,
            val memberSourceNameById: Map<Long, String>,
            val mergeTargetId: Long,
            val mergeGroupMemberIds: ImmutableList<Long>,
            val mergeKind: MergeKind,
            /** In a versions merge, the title last read from, whose copies the list shows first. */
            val readingMemberId: Long? = null,
            /** See [MergedReading.language]. */
            val readingLanguage: String? = null,
            /** The chapters of a versions merge whose other titles' copies are unfolded. */
            val expandedVersionIds: Set<Long> = emptySet(),
            /** Whether a versions merge's titles are listed above its chapters. */
            val versionsExpanded: Boolean = false,
            /** The members whose last refresh failed, until one succeeds. */
            val memberFailures: Map<Long, EntryMergeVersionFailure> = emptyMap(),
            /** On a title opened on its own, the merged entry it belongs to. */
            val mergedEntry: MergedEntrySummary? = null,
            val isFromSource: Boolean,
            val chapters: List<EntryChapterList.Item>,
            val continueTargetChapterId: Long? = null,
            /**
             * The chapter whose member and group open expanded: the continue target, or [chapterToWaitAt] when there is
             * none. Null until the target is known, so no section opens only to close again.
             */
            val currentChapterId: Long? = null,
            val childProgressLabels: Map<Long, EntryChildProgressLabel> = emptyMap(),
            /** Until the labels first load, whether reading has started is unknown. */
            val childProgressLoaded: Boolean = false,
            val childListFeature: EntryChildListFeature,
            val scanlatorFilterFeature: EntryScanlatorFilterFeature,
            val scanlatorFilterState: EntryScanlatorFilterStateResult,
            val languages: EntryLanguages = EntryLanguages.None,
            val duplicateCandidates: List<DuplicateEntryCandidate> = emptyList(),
            val isRefreshingData: Boolean = false,
            /** Why each member's last refresh from this screen failed, until one succeeds. */
            val refreshFailures: Map<Long, EntryRefreshFailure> = emptyMap(),
            val dialog: Dialog? = null,
            val hasPromptedToAddBefore: Boolean = false,
            val hideMissingChapters: Boolean = false,
            val downloadedOnly: Boolean = false,
            val memberExpansion: SectionExpansion<Long> = SectionExpansion(),
            val chapterGroups: List<EntryChapterGroup> = emptyList(),
            /** Null once every chapter list is complete. */
            val olderChapters: OlderChaptersStatus? = null,
            val groupExpansion: SectionExpansion<ChapterGroupId> = SectionExpansion(),
            /** The time the chapters' locks are read at, moved on when a scheduled chapter's time comes. */
            val lockTime: Long = Clock.System.now().toEpochMilliseconds(),
            private val chapterPresentation: EntryChapterPresentation = buildChapterPresentation(
                entry = entry,
                chapters = chapters,
                memberIds = memberIds,
                reading = MergedReading(mergeKind, readingMemberId, language = readingLanguage),
                memberTitleById = memberTitleById,
                memberSourceNameById = memberSourceNameById,
                expandedMemberIds = memberExpansion.shown(chapters.memberOf(currentChapterId)),
                expandedVersionIds = expandedVersionIds,
                memberFailures = memberFailures.withFixes(refreshFailures),
                chapterGroups = chapterGroups,
                groupExpansion = groupExpansion,
                currentChapterId = currentChapterId,
                childListFeature = childListFeature,
                scanlatorFilterFeature = scanlatorFilterFeature,
                scanlatorFilterState = scanlatorFilterState,
                languages = languages,
                hideMissingChapters = hideMissingChapters,
                downloadedOnly = downloadedOnly,
                now = lockTime,
            ),
        ) : State {
            fun containsChapter(download: EntryDownloadStatus): Boolean =
                chapter(download) != null

            fun chapter(download: EntryDownloadStatus): EntryChapterList.Item? {
                val item = chapterPresentation.rawIndexOf(download.chapterId)?.let(chapters::get) ?: return null
                return item.takeIf { it.entry.type == download.entryType }
            }

            fun updateChapterItems(
                items: Collection<EntryChapterList.Item>,
                rebuildPresentation: Boolean = false,
            ): Success {
                if (items.isEmpty()) return this
                var updatedChapters: PersistentList<EntryChapterList.Item> = chapters.toPersistentList()
                items.forEach { item ->
                    chapterPresentation.rawIndexOf(item.id)?.let { index ->
                        updatedChapters = updatedChapters.replacingAt(index, item)
                    }
                }
                return if (rebuildPresentation) {
                    copy(chapters = updatedChapters).rebuildChapterPresentation()
                } else {
                    copy(
                        chapters = updatedChapters,
                        chapterPresentation = chapterPresentation.updateItems(items),
                    )
                }
            }

            val processedChapters: List<EntryChapterList.Item>
                get() = chapterPresentation.processedChapters

            /** Whether a Local source folder was read and holds nothing that can be a chapter. */
            val lacksLocalChapters: Boolean
                get() = entry.source == LOCAL_SOURCE_ID && chapters.isEmpty() && !isRefreshingData

            val chaptersEmptiedBy: ChapterListEmptiedBy?
                get() = chapterPresentation.emptiedBy

            /** How many chapters the list has with its filters off; [processedChapters] are what they leave. */
            val chapterCountBeforeFilters: Int
                get() = if (chaptersEmptiedBy == ChapterListEmptiedBy.GroupsOrLanguages) {
                    chapters.size
                } else {
                    chapterProgress.totalCount
                }

            val reading: MergedReading
                get() = MergedReading(mergeKind, readingMemberId, language = readingLanguage)

            /** Each listed copy's place among its chapter's copies in a versions merge, by chapter ID. */
            val versionRows: Map<Long, EntryChapterVersionRow>
                get() = chapterPresentation.versionRows

            /** The listed chapters in the order someone reading [chapter] reads them. */
            fun readingChaptersAround(chapter: EntryChapter): List<EntryChapterList.Item> =
                processedChapters.sortedForReading(
                    entry,
                    memberIds,
                    reading.copy(language = chapter.language ?: reading.language),
                    childListFeature,
                )

            /**
             * Where reading stands while Continue has nothing to open: the listed chapter after the last one read, such
             * as one still locked, or the last chapter once all are read.
             */
            fun chapterToWaitAt(): EntryChapter? {
                val order = childListFeature.readingOrder(
                    entry = entry,
                    chapters = processedChapters.map(EntryChapterList.Item::chapter),
                    memberIds = memberIds,
                    reading = reading,
                )
                val ordered = (order as? EntryChildOrderResult.Available)?.chapters.orEmpty()
                return ordered.getOrNull(ordered.indexOfLast(EntryChapter::read) + 1) ?: ordered.lastOrNull()
            }

            val unfilteredChapters: List<EntryChapter>
                get() = chapterPresentation.unfilteredChapters

            val isAnySelected: Boolean
                get() = chapterPresentation.isAnySelected

            val selectedChapters: List<EntryChapterList.Item>
                get() = chapterPresentation.selectedChapters

            val hasUnreadChapters: Boolean
                get() = chapterPresentation.hasUnreadChapters

            val hasReadChapters: Boolean
                get() = chapterPresentation.hasReadChapters

            /** A chapter is finished or holds a position partway through, like a single-file book being read. */
            val hasStartedReading: Boolean
                get() = hasReadChapters || childProgressLabels.isNotEmpty()

            val chapterProgress: EntryChapterProgress
                get() = chapterPresentation.progress

            val hasFiller: Boolean
                get() = chapterPresentation.hasFiller

            val hasLockedChapters: Boolean
                get() = chapterPresentation.hasLocked

            val hasChapterPreviews: Boolean
                get() = chapterPresentation.hasPreviews

            val chapterPreviewSlotAspectRatio: Float?
                get() = chapterPresentation.previewSlotAspectRatio

            /** Whether the source of any title shown is missing. */
            val isSourceMissing: Boolean
                get() = missingSourceByMemberId.isNotEmpty()

            /** The chapter the continue action opens, if there is one. */
            val continueTarget: EntryChapterList.Item?
                get() = continueTargetChapterId?.let { id -> chapters.firstOrNull { it.chapter.id == id } }

            val continueTargetChapter: EntryChapter?
                get() = continueTarget?.chapter

            /** A title that is always one chapter; merged with others, it is a series as any other. */
            val isSingleTitle: Boolean
                get() = entry.singleChapter && !isPartOfMerge

            /** A single title's only chapter, once its source has given it. */
            val onlyChapter: EntryChapterList.Item?
                get() = chapters.firstOrNull().takeIf { isSingleTitle }

            /** Whether the user can pick how this merge's titles relate: a merge its source supplies holds parts. */
            val canChooseMergeKind: Boolean
                get() = memberIds.size > 1 && entry.canChooseMergeKind

            /** Each member's source, or its own title when every member comes from one source. */
            val memberNameById: Map<Long, String>
                get() = memberIds.associateWith { memberSourceNameById[it] ?: memberTitleById[it].orEmpty() }

            fun chapterListIndex(chapterId: Long?): Int? =
                chapterId?.let(chapterPresentation::rowIndexOf)

            fun memberHeaderListIndex(memberId: Long): Int? =
                chapterListItems.indexOfFirst { it is EntryChapterList.MemberHeader && it.entryId == memberId }
                    .takeIf { it >= 0 }

            fun processedChapterIndex(chapterId: Long): Int? =
                chapterPresentation.processedIndexOf(chapterId)

            val chapterListItems: List<EntryChapterList>
                get() = chapterPresentation.rows

            /** The titles of a versions merge; empty for any other entry. */
            val versions: List<EntryMergeVersion>
                get() = chapterPresentation.versions

            val missingChildCount: Int
                get() = chapterPresentation.aggregateMissingCount

            val hiddenByScanlatorCount: Int
                get() = chapterPresentation.hiddenByScanlatorCount

            val downloadSourceIds: Set<Long>
                get() = chapterPresentation.sourceIds

            /** The merged member holding [currentChapterId], which opens expanded. */
            val currentMemberId: Long?
                get() = chapters.memberOf(currentChapterId)

            val expandedMemberIds: Set<Long>
                get() = memberExpansion.shown(currentMemberId)

            /** The group holding [currentChapterId], which opens expanded. */
            val currentGroupId: ChapterGroupId?
                get() = currentChapterId?.let(::groupOf)

            val expandedGroupIds: Set<ChapterGroupId>
                get() = groupExpansion.shown(currentGroupId)

            /** The section of the chapter list [chapterId] is in, whether the filters show it or not. */
            fun groupOf(chapterId: Long): ChapterGroupId? = chapterPresentation.groupByChapterId[chapterId]

            fun rebuildChapterPresentation(): Success {
                return copy(
                    chapterPresentation = buildChapterPresentation(
                        entry = entry,
                        chapters = chapters,
                        memberIds = memberIds,
                        reading = reading,
                        memberTitleById = memberTitleById,
                        memberSourceNameById = memberSourceNameById,
                        expandedMemberIds = expandedMemberIds,
                        expandedVersionIds = expandedVersionIds,
                        memberFailures = memberFailures.withFixes(refreshFailures),
                        chapterGroups = chapterGroups,
                        groupExpansion = groupExpansion,
                        currentChapterId = currentChapterId,
                        childListFeature = childListFeature,
                        scanlatorFilterFeature = scanlatorFilterFeature,
                        scanlatorFilterState = scanlatorFilterState,
                        languages = languages,
                        hideMissingChapters = hideMissingChapters,
                        downloadedOnly = downloadedOnly,
                        now = lockTime,
                    ),
                )
            }

            /** When the next scheduled chapter opens; null when none is waiting to. */
            val nextUnlockAt: Long?
                get() = chapters.mapNotNull { (it.chapter.access as? ChapterAccess.Scheduled)?.unlockAt }
                    .filter { it > lockTime }
                    .minOrNull()

            val childListApplicable: Boolean
                get() = childListFeature.isApplicable(entry.type)

            val hiddenScanlatorCount: Int
                get() = (scanlatorFilterState as? EntryScanlatorFilterStateResult.Available)?.state?.hiddenCount ?: 0

            val scanlatorFilterApplicable: Boolean
                get() = scanlatorFilterState is EntryScanlatorFilterStateResult.Available

            val filterActive: Boolean
                get() = hiddenScanlatorCount > 0 || languages.hidden.isNotEmpty() ||
                    EntryChapterFilters(entry, downloadedOnly).active

            val isPartOfMerge: Boolean
                get() = mergeGroupMemberIds.size > 1

            val isMerged: Boolean
                get() = memberIds.size > 1
        }
    }
}

private fun List<EntryChapterList.Item>.sortedForReading(
    entry: Entry,
    memberIds: List<Long>,
    reading: MergedReading,
    childListFeature: EntryChildListFeature,
): List<EntryChapterList.Item> {
    return when (
        val result = childListFeature.readingOrder(
            entry = entry,
            chapters = map(EntryChapterList.Item::chapter),
            memberIds = memberIds,
            reading = reading,
        )
    ) {
        is EntryChildOrderResult.Available -> sortedWithChapterOrder(result.chapters)
        is EntryChildOrderResult.Inapplicable -> emptyList()
    }
}

private fun List<EntryChapterList.Item>.sortedWithChapterOrder(
    chapters: List<EntryChapter>,
): List<EntryChapterList.Item> {
    val orderedIds = chapters.mapIndexed { index, chapter -> chapter.id to index }.toMap()
    return sortedBy { item ->
        orderedIds[item.chapter.id] ?: Int.MAX_VALUE
    }
}

private fun List<EntryChapterList.Item>.memberOf(chapterId: Long?): Long? {
    return chapterId?.let { id -> firstOrNull { it.id == id }?.chapter?.entryId }
}
