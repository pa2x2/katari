package eu.kanade.tachiyomi.ui.entry

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.child.EntryRelatedEntriesAvailability
import app.katari.entry.interactions.child.EntryRelatedEntriesContext
import app.katari.entry.interactions.child.EntryScanlatorFilterStateResult
import app.katari.entry.interactions.download.EntryBulkDownloadAction
import app.katari.entry.interactions.download.EntryDownloadActionAvailability
import app.katari.entry.interactions.download.EntryDownloadActionRequest
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.media.EntryPreviewOpenTargetResult
import app.katari.entry.interactions.media.EntryPreviewSize
import app.katari.entry.interactions.navigation.EntryOpenFeature
import app.katari.entry.interactions.navigation.EntryOpenOptions
import app.katari.entry.interactions.navigation.EntryOpenResult
import app.katari.entry.interactions.source.EntryWebViewResolution
import app.katari.entry.ui.source.rememberSourceFixer
import app.katari.library.update.planning.NextAutomaticCheck
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.sheet.rememberPopoverAnchor
import app.katari.sourcemigration.config.MigrationConfigScreen
import app.katari.sync.ui.download.ProvideDownloadElsewhere
import app.katari.sync.ui.entry.rememberEntrySync
import app.katari.sync.ui.question.SyncQuestionsScreen
import app.katari.ui.di.LocalAppUiGraph
import app.katari.ui.telemetry.ReportEntryType
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.core.util.ifSourcesLoaded
import eu.kanade.presentation.entry.EntryChapterSettingsDialog
import eu.kanade.presentation.entry.EntryDownloadElsewhere
import eu.kanade.presentation.entry.EntryScreen
import eu.kanade.presentation.entry.activity.EntryActivitySheet
import eu.kanade.presentation.entry.chapterwork.ChapterWorkKindUi
import eu.kanade.presentation.entry.chapterwork.EntryChapterWorkUi
import eu.kanade.presentation.entry.chapterwork.toWorkItems
import eu.kanade.presentation.entry.components.EditDisplayNameDialog
import eu.kanade.presentation.entry.components.EntryChapterFilterResets
import eu.kanade.presentation.entry.components.EntryCoverPage
import eu.kanade.presentation.entry.components.EntryDownloadSettingsDialog
import eu.kanade.presentation.entry.components.LanguageFilterDialog
import eu.kanade.presentation.entry.components.OtherNamesSheet
import eu.kanade.presentation.entry.components.ScanlatorFilterDialog
import eu.kanade.presentation.entry.components.preview.PreviewSizeUi
import eu.kanade.presentation.entry.toRequest
import eu.kanade.presentation.entry.updates.EntryUpdatesPopover
import eu.kanade.presentation.entry.updates.entryUpdatesLabel
import eu.kanade.presentation.entry.updates.rememberDaysUntilRelease
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.entry.activity.EntryActivityViewModel
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import eu.kanade.tachiyomi.ui.entry.chapters.rememberChapterSourcePage
import eu.kanade.tachiyomi.ui.entry.chapters.selected.rememberSelectedChapter
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkStatuses
import eu.kanade.tachiyomi.ui.entry.cover.EntryCoverViewer
import eu.kanade.tachiyomi.ui.entry.library.EntryLibraryDialogs
import eu.kanade.tachiyomi.ui.entry.mainaction.EntryMainAction
import eu.kanade.tachiyomi.ui.entry.mainaction.mainAction
import eu.kanade.tachiyomi.ui.entry.mainaction.mainActionMemberId
import eu.kanade.tachiyomi.ui.entry.merge.EntryMergeSheets
import eu.kanade.tachiyomi.ui.entry.merge.MergeWithSheets
import eu.kanade.tachiyomi.ui.entry.missingsource.EntryMissingSourceSheet
import eu.kanade.tachiyomi.ui.entry.missingsource.MissingSourceViewModel
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpenMessages
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpener
import eu.kanade.tachiyomi.ui.entry.related.RelatedEntriesDialog
import eu.kanade.tachiyomi.ui.entry.related.RelatedEntriesViewModel
import eu.kanade.tachiyomi.ui.entry.related.relatedEntriesUi
import eu.kanade.tachiyomi.ui.entry.search.EntrySearchNavigation
import eu.kanade.tachiyomi.ui.entry.updates.EntryUpdatesViewModel
import eu.kanade.tachiyomi.ui.history.activity.HistoryActivityScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.webview.WebViewDestination
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.isLockedAt
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.*
import java.time.LocalDate
import kotlin.time.Clock

class EntryScreen(
    val entryId: Long,
    val fromSource: Boolean = false,
    private val bypassMerge: Boolean? = null,
) : Screen(), AssistContentScreen {

    private var assistUrl: String? = null

    override fun onProvideAssistUrl() = assistUrl

    @Composable
    override fun Content() {
        ProvideDownloadElsewhere { EntryContent() }
    }

    @Composable
    private fun EntryContent() {
        if (!ifSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val navigator = LocalNavigator.currentOrThrow
        val context = currentPlatformContext()
        val haptic = LocalHapticFeedback.current
        val scope = rememberCoroutineScope()
        val graph = LocalAppUiGraph.current
        val entryOpenFeature = remember { graph.entryOpenFeature }
        val openMessages = rememberEntryOpenMessages()
        val opener = rememberEntryOpener()
        val entryConsumptionFeature = remember { graph.entryConsumptionFeature }
        val entryDownloadActionFeature = remember { graph.entryDownloadActionFeature }
        val entryBookmarkFeature = remember { graph.entryBookmarkFeature }
        val entryRelatedEntriesFeature = remember { graph.entryRelatedEntriesFeature }
        val entryWebViewFeature = remember { graph.entryWebViewFeature }
        val entryCatalogueFeature = remember { graph.entryCatalogueFeature }
        val webViewDestination = remember { graph.webViewDestination }
        val textClipboard = remember { graph.textClipboard }
        val linkSharing = remember { graph.linkSharing }
        val viewModel = assistedMetroViewModel<EntryViewModel, EntryViewModel.Factory> {
            create(
                context = context,
                entryId = entryId,
                isFromSource = fromSource,
                bypassMerge = bypassMerge ?: false,
            )
        }
        val relatedEntriesViewModel = assistedMetroViewModel<RelatedEntriesViewModel, RelatedEntriesViewModel.Factory>(
            key = "related-entries-$entryId",
        ) {
            create(entryId)
        }

        // The merged entry shows under its main title's id, so after another title became the main one the screen
        // opens it under that id; a title opened on its own stays itself
        LaunchedEffect(viewModel) {
            val mainId = viewModel.merge.mergedEntryMoved.first()
            if (bypassMerge != true) navigator.replace(EntryScreen(mainId))
        }

        // Before the entry loads, so its progress is asked of the other devices at once
        val sync = rememberEntrySync(
            entryId,
            onChooseQuestion = { navigator.push(SyncQuestionsScreen()) },
            onTitleGone = navigator::pop,
        )
        val state by viewModel.state.collectAsStateWithLifecycle()

        if (state is EntryViewModel.State.Loading) {
            LoadingScreen()
            return
        }

        if (state is EntryViewModel.State.Error) {
            navigator.pop()
            return
        }

        val successState = state as EntryViewModel.State.Success
        ReportEntryType(this, successState.entry.type)
        val downloadRequest = remember(successState.entry.type, successState.downloadSourceIds) {
            EntryDownloadActionRequest(
                type = successState.entry.type,
                sourceIds = successState.downloadSourceIds + successState.entry.source,
            )
        }
        val hasDownloads = remember(successState.chapters) {
            successState.chapters.isEmpty() ||
                successState.chapters.any { it.downloadState != EntryDownloadState.KEPT }
        }
        // Availability also turns on whether the source is installed, which can change while the entry is open, and for
        // a local title on what the sync server has, which is known a moment after the page opens
        val downloadCapabilities = remember(downloadRequest, successState.source, hasDownloads) {
            Triple(
                entryDownloadActionFeature.individualAvailability(downloadRequest) ==
                    EntryDownloadActionAvailability.Available,
                entryDownloadActionFeature.bulkAvailability(
                    requests = listOf(downloadRequest),
                    action = EntryBulkDownloadAction.unread,
                ) == EntryDownloadActionAvailability.Available,
                entryDownloadActionFeature.bulkAvailability(
                    requests = listOf(downloadRequest),
                    action = EntryBulkDownloadAction.bookmarked,
                ) == EntryDownloadActionAvailability.Available,
            )
        }
        val downloadsAvailable = hasDownloads && downloadCapabilities.first
        val bulkDownloadsAvailable = hasDownloads && downloadCapabilities.second
        val bookmarksSupported = entryBookmarkFeature.isApplicable(successState.entry.type)
        val bookmarkedDownloadsSupported = downloadCapabilities.third
        val entrySearch = remember(navigator, successState.source) {
            val catalogueSource = successState.source?.takeIf {
                fromSource && entryCatalogueFeature.description(it.id).catalogue != null
            }
            EntrySearchNavigation(navigator, catalogueSource?.id)
        }
        val chapterEntries = remember(successState.chapters.map { it.entry.id }.distinct()) {
            successState.chapters.map { it.entry }.distinctBy { it.id }
        }
        val workStatuses by remember(chapterEntries) {
            viewModel.chapterWork.statuses(chapterEntries)
        }.collectAsStateWithLifecycle(ChapterWorkStatuses.None)
        val chapterWorkUi = remember(workStatuses, chapterEntries, downloadsAvailable) {
            val kinds = viewModel.chapterWork.kinds.filter { kind ->
                downloadsAvailable && chapterEntries.any { kind.presentation.feature.isApplicable(it.type, it.source) }
            }
            EntryChapterWorkUi(
                kinds.map { kind ->
                    val statuses = workStatuses.of(kind.presentation.feature.kind)
                    ChapterWorkKindUi(kind.presentation, statuses) { items, action ->
                        kind.run(items.toWorkItems(), action, statuses)
                    }
                },
            )
        }
        val downloadOptions by viewModel.downloads.optionsSheet.collectAsStateWithLifecycle()
        val previewConfig by viewModel.preview.config.collectAsStateWithLifecycle()
        val previewState by viewModel.preview.previewState.collectAsStateWithLifecycle()
        val webView = remember(successState.entry, successState.source) {
            entryWebViewFeature.resolveEntry(successState.entry)
        }
        val availableWebView = webView as? EntryWebViewResolution.Available
        val relatedEntriesAvailability = remember(successState.entry, successState.source) {
            entryRelatedEntriesFeature.availability(
                EntryRelatedEntriesContext(
                    entry = successState.entry,
                    source = successState.source,
                ),
            )
        }
        var showRelatedEntriesDialog by rememberSaveable(successState.entry.id) { mutableStateOf(false) }
        val openApplicable = entryOpenFeature.isApplicable(successState.entry.type)
        val consumptionApplicable = entryConsumptionFeature.isApplicable(successState.entry.type)

        val updatesViewModel = assistedMetroViewModel<EntryUpdatesViewModel, EntryUpdatesViewModel.Factory>(
            key = "updates-${successState.entry.id}",
        ) {
            create(successState.entry.id, successState.memberIds)
        }
        val updatesState by updatesViewModel.state.collectAsStateWithLifecycle()
        var showUpdatesSheet by rememberSaveable(successState.entry.id) { mutableStateOf(false) }
        val updatesAnchor = rememberPopoverAnchor()
        val onMigrate = {
            viewModel.migrationSubject()?.let { navigator.push(MigrationConfigScreen(listOf(it))) }
            Unit
        }.takeIf { viewModel.migrationAvailable() }
        val fixedMemberId = successState.mainActionMemberId
        val fixedSourceId = successState.missingSourceByMemberId[fixedMemberId] ?: successState.entry.source
        val missingSource = assistedMetroViewModel<MissingSourceViewModel, MissingSourceViewModel.Factory>(
            key = "missing-source-$fixedSourceId",
        ) {
            create(fixedSourceId)
        }
        val missingSourceCause by missingSource.cause.collectAsStateWithLifecycle()
        val updatesLabel = entryUpdatesLabel(
            mode = updatesState.mode,
            status = updatesState.status,
            nextUpdateDays = rememberDaysUntilRelease(updatesState.expectedRelease).takeIf {
                updatesState.nextCheck.let { it != null && it != NextAutomaticCheck.Off }
            },
            isUserInterval = successState.entry.fetchInterval < 0,
        )
        if (showUpdatesSheet) {
            EntryUpdatesPopover(
                anchor = updatesAnchor,
                entry = successState.entry,
                mode = updatesState.mode,
                status = updatesState.status,
                categories = updatesState.categories,
                pausedSources = updatesState.pausedSources,
                nextCheck = updatesState.nextCheck,
                expectedRelease = updatesState.expectedRelease,
                newChapters = updatesState.newChapters,
                downloadSetNote = updatesState.downloadSetNote,
                chapterWork = updatesViewModel::chapterWork,
                newChapterSetups = updatesViewModel.newChapterSetups,
                onSetUpWork = updatesViewModel::setUpNewChapterWork,
                onModeSelected = updatesViewModel::setMode,
                onNewChapterModeSelected = updatesViewModel::setNewChapterMode,
                onResumeSource = updatesViewModel::resumeSource,
                onNextCheckClicked = {
                    showUpdatesSheet = false
                    navigator.push(SettingsScreen(SettingsScreen.Destination.LibraryUpdates))
                },
                onReleaseEstimateClicked = {
                    showUpdatesSheet = false
                    viewModel.library.showSetFetchIntervalDialog()
                }.takeIf {
                    graph.entryUpdateIntervalAvailability.isOffered && viewModel.library.isUpdateIntervalEnabled
                },
                onDismissRequest = { showUpdatesSheet = false },
            )
        }

        val activityViewModel = assistedMetroViewModel<EntryActivityViewModel, EntryActivityViewModel.Factory>(
            key = "activity-${successState.entry.id}-${successState.memberIds.joinToString(",")}",
        ) {
            create(successState.entry.type, successState.memberIds)
        }
        val activityState by activityViewModel.state.collectAsStateWithLifecycle()
        var showActivitySheet by rememberSaveable(successState.entry.id) { mutableStateOf(false) }
        val activitySummary = activityState.summary
        if (showActivitySheet && activitySummary != null) {
            EntryActivitySheet(
                summary = activitySummary,
                isSingleTitle = successState.isSingleTitle,
                progress = successState.chapterProgress,
                consumedUnitLabel = activityViewModel.consumedUnitLabel,
                paceMillis = activityState.catchUp.typicalChapterMillis,
                onOpenActivity = activitySummary.days.firstOrNull()?.let { firstDay ->
                    {
                        showActivitySheet = false
                        navigator.push(
                            HistoryActivityScreen(
                                startLocalDate = firstDay.localDate,
                                endLocalDate = LocalDate.now().toString(),
                                entryIds = successState.memberIds.toList(),
                                entryTitle = successState.entry.displayTitle,
                            ),
                        )
                    }
                },
                onDismissRequest = { showActivitySheet = false },
            )
        }

        LaunchedEffect(webView) {
            assistUrl = availableWebView?.url
            if (webView is EntryWebViewResolution.Failed) {
                logcat(LogPriority.ERROR, webView.cause) { "Failed to get entry URL" }
            }
        }

        val sourceFixer = rememberSourceFixer { viewModel.sourceRefresh.fetchAll() }
        // A chapter unlocked at its source opens once its list is read again
        val openChapterPage = rememberChapterSourcePage { viewModel.sourceRefresh.fetchAll() }
        LaunchedEffect(viewModel.sourceRefresh) {
            viewModel.sourceRefresh.webViewOpenings.collect {
                openEntryInWebView(navigator, webViewDestination, it.entry, it.webView)
            }
        }
        LaunchedEffect(viewModel.sourceRefresh, sourceFixer) {
            viewModel.sourceRefresh.fixOpenings.collect(sourceFixer.open)
        }

        // The library holds a title opened on its own as part of its merged entry, so its library choices are made there.
        // Opened from that merged entry, the title goes back to it rather than stacking a second copy.
        val onOpenMergedEntry = {
            successState.mergedEntry?.let { mergedEntry ->
                val below = navigator.items.getOrNull(navigator.items.lastIndex - 1)
                if (below is EntryScreen && below.showsMergedEntry(mergedEntry.entry.id)) {
                    navigator.pop()
                } else {
                    navigator.push(EntryScreen(mergedEntry.entry.id))
                }
            }
            Unit
        }
        var showLanguagesDialog by rememberSaveable { mutableStateOf(false) }
        var showScanlatorsDialog by rememberSaveable { mutableStateOf(false) }
        val libraryChoicesHere = successState.entry.favorite && successState.mergedEntry == null

        val openOnlyChapter = { startsOver: Boolean ->
            scope.launch {
                val chapter = viewModel.awaitOnlyChapter() ?: return@launch
                // The page says so once it knows, and its button then leads to where it unlocks
                if (chapter.isLockedAt(Clock.System.now().toEpochMilliseconds())) return@launch
                if (startsOver) viewModel.marks.startOver(chapter)
                val result = openChapter(context, entryOpenFeature, successState.entry, chapter)
                openMessages.report(successState.entry.type, result)
            }
            Unit
        }

        EntryScreen(
            state = successState,
            snackbarHostState = viewModel.snackbarHostState,
            updatesLabel = updatesLabel,
            activity = activityState,
            onActivityClicked = { showActivitySheet = true },
            sync = sync,
            chapterSwipeStartAction = viewModel.chapterSwipeStartAction.availableFor(
                downloadsSupported = downloadsAvailable,
                bookmarksSupported = bookmarksSupported,
                consumptionSupported = consumptionApplicable,
            ),
            chapterSwipeEndAction = viewModel.chapterSwipeEndAction.availableFor(
                downloadsSupported = downloadsAvailable,
                bookmarksSupported = bookmarksSupported,
                consumptionSupported = consumptionApplicable,
            ),
            navigateUp = navigator::pop,
            onChapterClicked = { chapter: EntryChapter ->
                scope.launch {
                    val result = openChapter(context, entryOpenFeature, successState.entry, chapter)
                    openMessages.report(successState.entry.type, result)
                }
                Unit
            }.takeIf { openApplicable },
            onChapterWebViewClicked = openChapterPage?.let { open ->
                { item: EntryChapterList.Item -> open(item.entry, item.chapter) }
            },
            onDownloadChapter = viewModel.downloads::runChapterActions.takeIf { downloadsAvailable },
            downloadProgressProvider = viewModel.downloads::progress,
            downloadFailureProvider = viewModel.downloads::failure,
            chapterWork = chapterWorkUi,
            onAddToLibraryClicked = if (successState.mergedEntry != null) {
                onOpenMergedEntry
            } else {
                {
                    viewModel.library.toggleFavorite()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            },
            onMergeWithClicked = { viewModel.mergeWith.start(successState.entry) }.takeIf {
                !successState.isPartOfMerge &&
                    (successState.isFromSource || successState.entry.favorite)
            },
            onWebViewClicked = {
                openEntryInWebView(navigator, webViewDestination, successState.entry, checkNotNull(availableWebView))
            }.takeIf { availableWebView != null && webViewDestination.isAvailable },
            onWebViewLongClicked = {
                val url = checkNotNull(availableWebView).url
                textClipboard.copy(url, url)
            }.takeIf { availableWebView != null },
            onDuplicatesClicked = viewModel.library::showDuplicateDialog.takeIf {
                successState.isFromSource &&
                    successState.entry.initialized &&
                    successState.duplicateCandidates.isNotEmpty()
            },
            onTagSearch = {
                scope.launch { entrySearch.searchWhereFound(it) }
            },
            onFilterButtonClicked = viewModel::showSettingsDialog,
            onLanguagesClicked = { showLanguagesDialog = true },
            onHiddenChaptersClicked = { showScanlatorsDialog = true },
            onRefresh = viewModel.sourceRefresh::fetchAll,
            mainAction = successState
                .mainAction(
                    missingSourceAction = missingSourceCause?.mainAction?.takeIf { missingSource.isOffered },
                    opensWebView = openChapterPage != null,
                )
                .takeIf { viewModel.isContinueApplicable(successState.entry) },
            onMainAction = { action ->
                when (action) {
                    EntryMainAction.Start, EntryMainAction.Resume, EntryMainAction.Again -> if (
                        successState.isSingleTitle
                    ) {
                        openOnlyChapter(false)
                    } else {
                        scope.launch {
                            val result = viewModel.continueEntry(context, successState.entry)
                            openMessages.report(successState.entry.type, result)
                        }
                    }
                    EntryMainAction.SignIn, EntryMainAction.SourceSettings ->
                        viewModel.sourceRefresh.openFix(successState.mainActionMemberId)
                    EntryMainAction.Retry -> viewModel.sourceRefresh.fetchAll()
                    EntryMainAction.InstallExtension,
                    EntryMainAction.TrustExtension,
                    EntryMainAction.ExplainNotLoaded,
                    -> missingSource.showSheet()
                    EntryMainAction.OpenInWebView -> successState.onlyChapter?.let {
                        openChapterPage?.invoke(it.entry, it.chapter)
                    }
                }
            },
            onSearch = { entrySearch.searchEverySource(it, successState.entry.type) },
            onSourceClicked = {
                scope.launch { entrySearch.showSourceTitles(successState.sourceSearchQuery) }
            },
            onCoverClicked = { viewModel.showCoverDialog(EntryCoverPage.Cover) },
            onArtClicked = { viewModel.showCoverDialog(EntryCoverPage.Art) },
            onShareClicked = { linkSharing.share(context, checkNotNull(availableWebView).url) }.takeIf {
                availableWebView != null && linkSharing.isAvailable
            },
            onDownloadActionClicked = viewModel.downloads::runBulkAction
                .takeIf { bulkDownloadsAvailable },
            bookmarkedDownloadsSupported = bookmarkedDownloadsSupported,
            downloadElsewhere = EntryDownloadElsewhere(
                entryIds = successState.memberIds.toSet() + successState.entry.id,
                sourceId = successState.entry.source.takeIf { successState.memberIds.size <= 1 },
                title = successState.entry.displayTitle,
                chapters = { action ->
                    viewModel.downloads.chaptersElsewhere(action).map(EntryChapterList.Item::toRequest)
                },
            ).takeIf { bulkDownloadsAvailable },
            onEditCategoryClicked = viewModel.library::showChangeCategoryDialog.takeIf { libraryChoicesHere },
            onUpdatesClicked = { showUpdatesSheet = true }.takeIf { successState.entry.favorite },
            updatesAnchor = updatesAnchor,
            onEditDisplayNameClicked = viewModel::showEditDisplayNameDialog.takeIf { libraryChoicesHere },
            onManageMergeClicked = viewModel.merge::showManageSheet.takeIf { successState.isPartOfMerge },
            onOtherNamesClicked = viewModel::showOtherNames,
            onTitlesClicked = viewModel.merge::showTitlesSheet.takeIf { successState.isMerged },
            onOpenMergedEntryClicked = onOpenMergedEntry,
            onMigrateClicked = onMigrate,
            // A merged entry's sources are managed from its merge sheet instead
            onMissingSourceClicked = missingSource::showSheet.takeIf {
                !successState.isMultiSource && missingSource.isOffered
            },
            onRelatedEntriesClicked = {
                showRelatedEntriesDialog = true
            }.takeIf { relatedEntriesAvailability is EntryRelatedEntriesAvailability.Available },
            onEditNotesClicked = {
                navigator.push(eu.kanade.tachiyomi.ui.entry.notes.EntryNotesScreen(entry = successState.entry))
            },
            onMultiBookmarkClicked = viewModel.marks::bookmark.takeIf { bookmarksSupported },
            onMultiMarkAsReadClicked = viewModel.marks::markRead.takeIf { consumptionApplicable },
            onMarkPreviousAsReadClicked = viewModel.marks::markPreviousRead.takeIf { consumptionApplicable },
            onMultiDeleteClicked = viewModel::askDeleteDownloads,
            onChapterSwipe = viewModel::chapterSwipe,
            onMemberHeaderClicked = viewModel::toggleMemberExpanded,
            onOpenTitleClicked = { titleId -> navigator.push(EntryScreen(titleId, bypassMerge = true)) },
            onGroupHeaderClicked = viewModel::toggleGroupExpanded,
            onGroupHeaderLongClicked = viewModel::toggleGroupSelection,
            mergeListActions = viewModel.mergeListActions,
            titlesToReveal = viewModel.titlesToReveal,
            onChapterSelected = viewModel.selection::toggle,
            onAllChapterSelected = viewModel.selection::setAll,
            onInvertSelection = viewModel.selection::invert,
            selectedChapter = rememberSelectedChapter(
                chapterId = successState.selectedChapters.singleOrNull()?.id,
                entryId = successState.entry.id,
            ),
            entryPreviewEnabled = viewModel.preview.isEnabled(successState.entry),
            entryPreviewSize = when (previewConfig.size) {
                EntryPreviewSize.SMALL -> PreviewSizeUi.SMALL
                EntryPreviewSize.MEDIUM -> PreviewSizeUi.MEDIUM
                EntryPreviewSize.LARGE -> PreviewSizeUi.LARGE
                EntryPreviewSize.EXTRA_LARGE -> PreviewSizeUi.EXTRA_LARGE
            },
            entryPreviewState = previewState,
            onPreviewExpandedChange = viewModel.preview::setExpanded,
            onPreviewRetry = viewModel.preview::retry,
            onPreviewPageLoad = viewModel.preview::loadPage,
            onPreviewPageClick = (
                { _: Long, pageIndex: Int ->
                    val target = viewModel.preview.openTarget(pageIndex)
                    if (target is EntryPreviewOpenTargetResult.Available) {
                        scope.launch {
                            val result = openChapter(
                                context,
                                entryOpenFeature,
                                successState.entry,
                                successState.chapters.first {
                                    it.chapter.id == target.childId
                                }.chapter,
                                target.pageIndex,
                            )
                            openMessages.report(successState.entry.type, result)
                        }
                    }
                }
                ).takeIf { viewModel.preview.isOpenApplicable(successState.entry.type) },
            onOlderChaptersRetry = viewModel::retryOlderChapters,
            chapterFilterResets = remember(viewModel) {
                EntryChapterFilterResets(
                    onClearFilters = viewModel.displaySettings::clearFilters,
                    onTurnOffDownloadedOnly = viewModel::turnOffDownloadedOnly,
                    onShowEveryGroupAndLanguage = viewModel.displaySettings::showEveryGroupAndLanguage,
                )
            },
            onStartOver = { openOnlyChapter(true) },
            relatedEntries = if (
                successState.isSingleTitle &&
                relatedEntriesAvailability is EntryRelatedEntriesAvailability.Available
            ) {
                relatedEntriesUi(
                    viewModel = relatedEntriesViewModel,
                    source = successState.source,
                    sourceId = successState.entry.source,
                    isReady = !successState.isRefreshingData,
                    onEntryClick = { opener.open(it, fromSource = true) },
                )
            } else {
                null
            },
        )

        viewModel.chapterWork.Overlays()

        if (showRelatedEntriesDialog) {
            RelatedEntriesDialog(
                viewModel = relatedEntriesViewModel,
                source = successState.source,
                sourceId = successState.entry.source,
                sourceName = successState.sourceName,
                onDismissRequest = { showRelatedEntriesDialog = false },
                onEntryClick = { relatedEntry ->
                    showRelatedEntriesDialog = false
                    opener.open(relatedEntry, fromSource = true)
                },
            )
        }

        val onDismissRequest = { viewModel.dismissDialog() }
        when (val dialog = successState.dialog) {
            null -> {}
            is EntryViewModel.Dialog.EditDisplayName -> {
                EditDisplayNameDialog(
                    initialValue = dialog.initialValue,
                    onDismissRequest = onDismissRequest,
                    onConfirm = viewModel::updateDisplayName,
                )
            }
            EntryViewModel.Dialog.OtherNames -> OtherNamesSheet(
                entryTitle = successState.entry.displayTitle,
                names = successState.entry.otherNames,
                onSearch = { name ->
                    onDismissRequest()
                    entrySearch.searchEverySource(name, successState.entry.type)
                },
                onCopy = { name -> textClipboard.copy(name, name) },
                onSetAsDisplayName = viewModel::updateDisplayName.takeIf { libraryChoicesHere },
                onDismissRequest = onDismissRequest,
            )
            EntryViewModel.Dialog.SettingsSheet -> EntryChapterSettingsDialog(
                onDismissRequest = onDismissRequest,
                entry = successState.entry,
                mergeKind = successState.mergeKind.takeIf { successState.canChooseMergeKind },
                onMergeKindChanged = viewModel.displaySettings::setMergeKind,
                onDownloadFilterChanged = viewModel.displaySettings::setDownloadedFilter,
                onUnreadFilterChanged = viewModel.displaySettings::setUnreadFilter,
                onBookmarkedFilterChanged = viewModel.displaySettings::setBookmarkedFilter,
                onFillerFilterChanged = viewModel.displaySettings::setFillerFilter.takeIf { successState.hasFiller },
                onLockedFilterChanged = viewModel.displaySettings::setLockedFilter
                    .takeIf { successState.hasLockedChapters },
                onSortModeChanged = viewModel.displaySettings::setSorting,
                onDisplayModeChanged = viewModel.displaySettings::setDisplayMode,
                onShowChapterPreviewsChanged = viewModel.displaySettings::setShowChapterPreviews
                    .takeIf { successState.hasChapterPreviews },
                onSetAsDefault = viewModel.displaySettings::setCurrentSettingsAsDefault,
                onResetToDefault = viewModel.displaySettings::resetToDefaultSettings,
                hiddenScanlatorCount = successState.hiddenScanlatorCount,
                onScanlatorFilterClicked = {
                    showScanlatorsDialog = true
                }.takeIf { successState.scanlatorFilterApplicable },
                languageFilterActive = successState.languages.hidden.isNotEmpty(),
                onLanguageFilterClicked = {
                    showLanguagesDialog = true
                }.takeIf { successState.languages.languages.size > 1 },
            )
            is EntryViewModel.Dialog.FullCover -> EntryCoverViewer(
                entryId = successState.entry.id,
                initialPage = dialog.page,
                onDismissRequest = onDismissRequest,
            )
        }

        downloadOptions?.let { sheet ->
            EntryDownloadSettingsDialog(
                entryType = successState.entry.type,
                selectedCount = sheet.items.size,
                choices = sheet.choices,
                onSelect = viewModel.downloads::selectOption,
                onDismissRequest = viewModel.downloads::dismissOptions,
                onConfirm = viewModel.downloads::confirmOptions,
            )
        }

        EntryLibraryDialogs(
            model = viewModel.library,
            expectedRelease = updatesState.expectedRelease,
            onOpenEntry = { navigator.push(EntryScreen(it)) },
            onEditCategories = { navigator.push(CategoryScreen()) },
            onMerge = viewModel.mergeWith::startWith,
        )

        EntryMergeSheets(
            model = viewModel.merge,
            onOpenEntry = { memberId, bypass -> navigator.push(EntryScreen(memberId, bypassMerge = bypass)) },
        )
        MergeWithSheets(viewModel.mergeWith, viewModel.snackbarHostState)

        EntryMissingSourceSheet(
            model = missingSource,
            sourceName = successState.memberSourceNameById[fixedMemberId] ?: successState.sourceName,
            onAddStore = { navigator.push(ExtensionStoresScreen()) },
            onMigrate = onMigrate,
        )

        val scanlatorFilterState = (
            successState.scanlatorFilterState as? EntryScanlatorFilterStateResult.Available
            )?.state
        if (showScanlatorsDialog && scanlatorFilterState != null) {
            ScanlatorFilterDialog(
                entryType = successState.entry.type,
                availableScanlators = scanlatorFilterState.availableScanlators,
                excludedScanlators = scanlatorFilterState.excludedScanlators,
                onDismissRequest = { showScanlatorsDialog = false },
                onConfirm = viewModel.displaySettings::setExcludedScanlators,
            )
        }
        if (showLanguagesDialog) {
            LanguageFilterDialog(
                entryType = successState.entry.type,
                languages = successState.languages,
                onDismissRequest = { showLanguagesDialog = false },
                onConfirm = viewModel.displaySettings::setHiddenLanguages,
            )
        }
    }

    private fun showsMergedEntry(mergedEntryId: Long): Boolean = entryId == mergedEntryId && bypassMerge != true

    private fun openChapter(
        context: PlatformContext,
        entryOpenFeature: EntryOpenFeature,
        entry: Entry,
        chapter: EntryChapter,
        pageIndex: Int? = null,
    ): EntryOpenResult = entryOpenFeature.open(
        context = context,
        entry = entry,
        chapter = chapter,
        options = EntryOpenOptions(pageIndex = pageIndex),
    )

    private fun openEntryInWebView(
        navigator: Navigator,
        webViewDestination: WebViewDestination,
        entry: Entry,
        webView: EntryWebViewResolution.Available,
    ) {
        navigator.push(
            webViewDestination.screen(
                url = webView.url,
                title = entry.title,
                sourceId = webView.sourceId,
                headers = webView.headers,
            ),
        )
    }
}

private fun LibraryPreferences.ChapterSwipeAction.availableFor(
    downloadsSupported: Boolean,
    bookmarksSupported: Boolean,
    consumptionSupported: Boolean,
): LibraryPreferences.ChapterSwipeAction {
    return when (this) {
        LibraryPreferences.ChapterSwipeAction.Download -> takeIf { downloadsSupported }
        LibraryPreferences.ChapterSwipeAction.ToggleBookmark -> takeIf { bookmarksSupported }
        LibraryPreferences.ChapterSwipeAction.ToggleRead -> takeIf { consumptionSupported }
        else -> this
    } ?: LibraryPreferences.ChapterSwipeAction.Disabled
}
