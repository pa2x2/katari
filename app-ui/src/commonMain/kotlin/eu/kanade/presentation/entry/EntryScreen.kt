package eu.kanade.presentation.entry

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.layout.FramedColumnScope
import app.katari.presentation.kit.layout.FramedScrollColumn
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.TwoPanes
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.presentation.kit.selection.ItemSelection
import app.katari.presentation.kit.selection.SelectableItems
import app.katari.presentation.kit.sheet.PopoverAnchor
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.sync.ui.entry.EntrySync
import app.katari.sync.ui.question.EntryQuestionBanner
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.entry.about.EntryAbout
import eu.kanade.presentation.entry.chapters.entryChapterRows
import eu.kanade.presentation.entry.chapters.entryChapterSelectionActions
import eu.kanade.presentation.entry.chapterwork.EntryChapterWorkUi
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.EntryActionRow
import eu.kanade.presentation.entry.components.EntryBottomActionMenu
import eu.kanade.presentation.entry.components.EntryChapterFilterResets
import eu.kanade.presentation.entry.components.EntryChapterHeader
import eu.kanade.presentation.entry.components.EntryChapterSheet
import eu.kanade.presentation.entry.components.EntryChaptersFilteredOut
import eu.kanade.presentation.entry.components.EntryContinueActions
import eu.kanade.presentation.entry.components.EntryHeaderText
import eu.kanade.presentation.entry.components.EntryInfoBox
import eu.kanade.presentation.entry.components.EntryToolbar
import eu.kanade.presentation.entry.components.LocalChaptersMissing
import eu.kanade.presentation.entry.components.MergeVersionList
import eu.kanade.presentation.entry.components.MergedEntryRow
import eu.kanade.presentation.entry.components.continueMergeNote
import eu.kanade.presentation.entry.components.olderChaptersItem
import eu.kanade.presentation.entry.components.presentation
import eu.kanade.presentation.entry.components.preview.PreviewSizeUi
import eu.kanade.presentation.entry.components.preview.SharedEntryPreviewSection
import eu.kanade.presentation.entry.layout.EntryTab
import eu.kanade.presentation.entry.layout.EntryTabs
import eu.kanade.presentation.entry.layout.rememberEntryTabsState
import eu.kanade.presentation.entry.single.SingleTitlePages
import eu.kanade.presentation.entry.single.SingleTitleScreen
import eu.kanade.presentation.entry.updates.EntryUpdatesLabel
import eu.kanade.tachiyomi.ui.entry.EntryViewModel
import eu.kanade.tachiyomi.ui.entry.activity.EntryActivityViewModel
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import eu.kanade.tachiyomi.ui.entry.chapters.selected.SelectedChapter
import eu.kanade.tachiyomi.ui.entry.mainaction.EntryMainAction
import eu.kanade.tachiyomi.ui.entry.preview.EntryPreviewState
import eu.kanade.tachiyomi.ui.entry.related.RelatedEntriesUi
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.service.mergedTitleCount
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.*

@Composable
fun EntryScreen(
    state: EntryViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    updatesLabel: EntryUpdatesLabel,
    activity: EntryActivityViewModel.State,
    onActivityClicked: () -> Unit,
    sync: EntrySync,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: ((EntryChapter) -> Unit)?,
    /** Opens a chapter's page at its source, such as to unlock it there; null where the app has no web view. */
    onChapterWebViewClicked: ((EntryChapterList.Item) -> Unit)?,
    onDownloadChapter: ((List<EntryChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    downloadFailureProvider: (chapterId: Long) -> String?,
    chapterWork: EntryChapterWorkUi,
    onAddToLibraryClicked: () -> Unit,
    onMergeWithClicked: (() -> Unit)?,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onDuplicatesClicked: (() -> Unit)?,

    // For tags menu
    onTagSearch: (String) -> Unit,

    onFilterButtonClicked: () -> Unit,
    onLanguagesClicked: () -> Unit,
    onHiddenChaptersClicked: () -> Unit,
    onRefresh: () -> Unit,
    mainAction: EntryMainAction?,
    onMainAction: (EntryMainAction) -> Unit,
    onSearch: (String) -> Unit,
    onSourceClicked: () -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,
    onArtClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    bookmarkedDownloadsSupported: Boolean,
    downloadElsewhere: EntryDownloadElsewhere?,
    onEditCategoryClicked: (() -> Unit)?,
    onUpdatesClicked: (() -> Unit)?,
    updatesAnchor: PopoverAnchor,
    onEditDisplayNameClicked: (() -> Unit)?,
    onManageMergeClicked: (() -> Unit)?,
    onTitlesClicked: (() -> Unit)?,
    onOtherNamesClicked: () -> Unit,
    onOpenMergedEntryClicked: () -> Unit,
    onMigrateClicked: (() -> Unit)?,
    onMissingSourceClicked: (() -> Unit)?,
    onRelatedEntriesClicked: (() -> Unit)?,
    onEditNotesClicked: () -> Unit,

    // For bottom action menu
    onMultiBookmarkClicked: ((List<EntryChapter>, bookmarked: Boolean) -> Unit)?,
    onMultiMarkAsReadClicked: ((List<EntryChapter>, markAsRead: Boolean) -> Unit)?,
    onMarkPreviousAsReadClicked: ((EntryChapter) -> Unit)?,
    onMultiDeleteClicked: (List<EntryChapterList.Item>) -> Unit,

    // For chapter swipe
    onChapterSwipe: (EntryChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,
    onMemberHeaderClicked: (Long) -> Unit,
    onOpenTitleClicked: (Long) -> Unit,
    onGroupHeaderClicked: (ChapterGroupId) -> Unit,
    onGroupHeaderLongClicked: (ChapterGroupId) -> Unit,
    mergeListActions: EntryMergeListActions,
    titlesToReveal: Flow<Long>,

    // Chapter selection
    onChapterSelected: (EntryChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    /** The one chapter selected, once looked up; null while none or several are. */
    selectedChapter: SelectedChapter?,
    entryPreviewEnabled: Boolean,
    entryPreviewSize: PreviewSizeUi,
    entryPreviewState: EntryPreviewState,
    onPreviewExpandedChange: (Boolean) -> Unit,
    onPreviewRetry: () -> Unit,
    onPreviewPageLoad: (Int) -> Unit,
    onPreviewPageClick: ((Long, Int) -> Unit)?,
    onOlderChaptersRetry: () -> Unit,
    chapterFilterResets: EntryChapterFilterResets,

    // For a title that is always one chapter
    onStartOver: () -> Unit,
    relatedEntries: RelatedEntriesUi?,
) {
    val textClipboard = LocalAppUiGraph.current.textClipboard
    var previewSheetChapterId by rememberSaveable { mutableStateOf<Long?>(null) }
    val onChapterPreviewClicked: (EntryChapterList.Item) -> Unit = { previewSheetChapterId = it.id }
    previewSheetChapterId?.let { chapterId ->
        val item = state.processedChapters.find { it.id == chapterId }
        if (item == null) {
            previewSheetChapterId = null
        } else {
            EntryChapterSheet(
                entry = state.entry,
                owner = item.entry,
                chapter = item.chapter,
                lockTime = state.lockTime,
                showLanguage = state.languages.showsSeveral,
                isSingleTitle = false,
                onDismissRequest = { previewSheetChapterId = null },
                onOpen = onChapterClicked?.let { open -> { open(item.chapter) } },
                onOpenInWebView = onChapterWebViewClicked?.let { open -> { open(item) } },
            )
        }
    }
    val onCopyTagToClipboard: (tag: String) -> Unit = {
        if (it.isNotEmpty()) {
            textClipboard.copy(it, it)
        }
    }

    if (state.isSingleTitle) {
        SingleTitleScreen(
            state = state,
            snackbarHostState = snackbarHostState,
            activity = activity.summary,
            onActivityClicked = onActivityClicked,
            sync = sync,
            navigateUp = navigateUp,
            mainAction = mainAction,
            onMainAction = onMainAction,
            onStartOver = onStartOver,
            onDownload = onDownloadChapter,
            downloadProgressProvider = downloadProgressProvider,
            downloadFailureProvider = downloadFailureProvider,
            chapterWork = chapterWork,
            onAddToLibraryClicked = onAddToLibraryClicked,
            onWebViewClicked = onWebViewClicked,
            onWebViewLongClicked = onWebViewLongClicked,
            onDuplicatesClicked = onDuplicatesClicked,
            onTagSearch = onTagSearch,
            onCopyTagToClipboard = onCopyTagToClipboard,
            onRefresh = onRefresh,
            onSearch = onSearch,
            onSourceClicked = sourceClickAction(state, onTitlesClicked, onMissingSourceClicked, onSourceClicked),
            onOtherNamesClicked = onOtherNamesClicked,
            onCoverClicked = onCoverClicked,
            onArtClicked = onArtClicked,
            onShareClicked = onShareClicked,
            onEditCategoryClicked = onEditCategoryClicked,
            onEditDisplayNameClicked = onEditDisplayNameClicked,
            onEditNotesClicked = onEditNotesClicked,
            onMergeWithClicked = onMergeWithClicked,
            onMigrateClicked = onMigrateClicked,
            onMarkAsReadClicked = onMultiMarkAsReadClicked,
            pages = SingleTitlePages(
                state = entryPreviewState,
                size = entryPreviewSize,
                onLoad = { onPreviewExpandedChange(true) },
                onRetry = onPreviewRetry,
                onPageLoad = onPreviewPageLoad,
                onPageClick = onPreviewPageClick,
            ).takeIf { entryPreviewEnabled },
            relatedEntries = relatedEntries,
        )
        return
    }

    val twoPanes = currentWindowLayout().usesTwoPanes
    val isAnySelected = state.isAnySelected
    val scope = rememberCoroutineScope()
    val chapterListState = rememberLazyListState()
    val tabs = rememberEntryTabsState(
        hasChapters = state.childListApplicable,
        // What a series not in the library is about comes before its chapters. A title opened on its own from a merge
        // is in the library as part of it.
        initial = if (state.entry.favorite || state.mergedEntry != null) EntryTab.Chapters else EntryTab.About,
        chapters = chapterListState,
    )
    // The rows the list shows above the chapters: the heading, the versions, older chapters still on their way and what
    // the filters hide
    val olderChaptersFirst = state.olderChapters != null && !state.entry.sortDescending()
    val showsVersions = state.versionsExpanded && state.versions.isNotEmpty()
    val rowsBeforeChapters = 1 + listOf(
        showsVersions,
        olderChaptersFirst,
        state.chaptersEmptiedBy != null,
        state.lacksLocalChapters,
    ).count { it }
    var topBarHeight by remember { mutableIntStateOf(0) }
    var titleBottom by remember { mutableIntStateOf(0) }
    var titleCut by remember { mutableStateOf(false) }
    RevealTitles(titlesToReveal, state, rowsBeforeChapters) { index ->
        if (twoPanes) {
            // The list runs under the bar here, which the revealed row has to clear
            chapterListState.animateScrollToItem(index, scrollOffset = -topBarHeight)
        } else {
            tabs.scrollChapters { animateScrollToItem(index) }
        }
    }
    var highlightedChapterId by remember { mutableStateOf<Long?>(null) }
    var chapterHighlightGeneration by remember { mutableIntStateOf(0) }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = isAnySelected,
        onBackCompleted = { onAllChapterSelected(false) },
    )

    val selectionActions = entryChapterSelectionActions(
        selected = state.selectedChapters,
        childProgressLabels = state.childProgressLabels,
        onMultiBookmarkClicked = onMultiBookmarkClicked,
        onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
        onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
        onDownloadChapter = onDownloadChapter,
        chapterWork = chapterWork,
        onMultiDeleteClicked = onMultiDeleteClicked,
        onClearSelection = { onAllChapterSelected(false) },
    )
    val chapterSelection = ItemSelection(
        active = isAnySelected,
        onSelectAll = { onAllChapterSelected(true) },
        onClear = { onAllChapterSelected(false) },
        keepsInView = selectedChapter != null,
    )

    Scaffold(
        frame = if (twoPanes) ScreenFrame.ListDetail else ScreenFrame.Rows,
        topBar = {
            val selectedChapterCount = state.selectedChapters.size
            val headerTitleGone by remember(tabs) {
                derivedStateOf { titleBottom > 0 && tabs.headerCollapsedPx > titleBottom - topBarHeight }
            }
            val headerScrolled by remember(tabs) { derivedStateOf { tabs.headerCollapsedPx > 0f } }
            val titleAlpha by animateFloatAsState(
                if (twoPanes || headerTitleGone) 1f else 0f,
                KatariTheme.motion.fade(),
                label = "Top Bar Title",
            )
            val backgroundAlpha by animateFloatAsState(
                if (twoPanes || headerScrolled) 1f else 0f,
                KatariTheme.motion.fade(),
                label = "Top Bar Background",
            )
            EntryToolbar(
                modifier = Modifier.onSizeChanged { topBarHeight = it.height },
                title = state.entry.displayTitle,
                hasFilters = state.filterActive,
                navigateUp = navigateUp,
                onClickFilter = onFilterButtonClicked,
                onClickShare = onShareClicked,
                onClickDownload = onDownloadActionClicked,
                bookmarkedDownloadsSupported = bookmarkedDownloadsSupported,
                downloadElsewhere = downloadElsewhere,
                onClickEditCategory = onEditCategoryClicked,
                onClickEditDisplayName = onEditDisplayNameClicked,
                onClickManageMerge = onManageMergeClicked,
                onClickRefresh = onRefresh,
                onClickMigrate = onMigrateClicked,
                onClickEditNotes = onEditNotesClicked,
                // A merged entry is several titles, each kept where it was chosen on its own screen
                localTitle = sync.localTitle.takeUnless { state.isMerged },
                entryType = state.entry.type,
                actionModeCounter = selectedChapterCount,
                onCancelActionMode = { onAllChapterSelected(false) },
                onSelectAll = { onAllChapterSelected(true) },
                onInvertSelection = { onInvertSelection() },
                titleAlphaProvider = { titleAlpha },
                backgroundAlphaProvider = { backgroundAlpha },
            )
        },
        bottomBar = {
            EntryBottomActionMenu(
                visible = isAnySelected,
                actions = selectionActions,
                modifier = Modifier.fillMaxWidth(),
                overEndPane = twoPanes,
                selected = selectedChapter,
                onOpenDetails = { previewSheetChapterId = selectedChapter?.chapter?.id },
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            val targetListIndex = state.chapterListIndex(state.continueTargetChapterId)
                ?.plus(rowsBeforeChapters)
                ?.takeIf { twoPanes || tabs.current == EntryTab.Chapters }
            EntryContinueActions(
                listState = chapterListState,
                continueTargetListIndex = targetListIndex,
                topOcclusionPx = if (twoPanes) topBarHeight else 0,
                bottomOcclusionPx = { if (twoPanes) 0f else tabs.chaptersHiddenBelowPx },
                scrollList = { scroll ->
                    if (twoPanes) chapterListState.scroll() else tabs.scrollChapters(scroll)
                },
                action = mainAction.takeIf { !isAnySelected },
                targetChapter = state.continueTargetChapter,
                targetProgress = state.childProgressLabels[state.continueTargetChapterId]?.fraction,
                entryType = state.entry.type,
                onTargetReached = {
                    highlightedChapterId = state.continueTargetChapterId
                    chapterHighlightGeneration++
                },
                onAction = onMainAction,
                handOffNote = sync.handOffNoteFor(mainAction),
                mergeNote = continueMergeNote(
                    kind = state.mergeKind,
                    entry = state.entry,
                    chapters = state.chapters,
                    target = state.continueTargetChapter,
                    readingMemberId = state.readingMemberId,
                    memberIds = state.memberIds,
                    memberNameById = state.memberNameById,
                ),
            )
        },
    ) { contentPadding ->
        val header: @Composable FramedColumnScope.() -> Unit = {
            EntryInfoBox(
                appBarPadding = contentPadding.calculateTopPadding(),
                backdropBleed = columnInset,
                entry = state.entry,
                onCoverClick = onCoverClicked,
                modifier = Modifier.onSizeChanged { titleBottom = it.height },
            ) {
                EntryHeaderText(
                    entry = state.entry,
                    facts = listOf(state.entry.status.presentation().label),
                    sourceName = state.sourceName,
                    isSourceMissing = state.isSourceMissing,
                    contentRating = state.contentRating,
                    onSourceClick = sourceClickAction(state, onTitlesClicked, onMissingSourceClicked, onSourceClicked),
                    onOtherNamesClick = onOtherNamesClicked,
                    onSearch = onSearch,
                    onTitleCut = { titleCut = it },
                    titleCount = state.entry.mergedTitleCount(state.memberIds.size),
                    onTitlesClick = onTitlesClicked,
                )
            }
            state.mergedEntry?.let { mergedEntry ->
                MergedEntryRow(
                    mergedEntry = mergedEntry,
                    titleChapterCount = state.chapters.size,
                    onClick = onOpenMergedEntryClicked,
                )
            }
            sync.question?.let { EntryQuestionBanner(it, sync.onChooseQuestion) }
            EntryActionRow(
                favorite = state.entry.favorite,
                mergedEntryTitle = state.mergedEntry?.entry?.displayTitle,
                updatesLabel = updatesLabel,
                onAddToLibraryClicked = onAddToLibraryClicked,
                onMergeWithClicked = onMergeWithClicked,
                onWebViewClicked = onWebViewClicked,
                onWebViewLongClicked = onWebViewLongClicked,
                onDuplicatesClicked = onDuplicatesClicked,
                onUpdatesClicked = onUpdatesClicked,
                updatesAnchor = updatesAnchor,
                onEditCategory = onEditCategoryClicked,
            )
        }
        val about = @Composable {
            EntryAbout(
                entry = state.entry,
                titleCut = titleCut,
                activity = activity.summary,
                onSearch = onTagSearch,
                onCopy = onCopyTagToClipboard,
                onEditNotes = onEditNotesClicked,
                onRelatedEntriesClicked = onRelatedEntriesClicked,
                onActivityClicked = onActivityClicked,
                preview = if (entryPreviewEnabled) {
                    @Composable {
                        SharedEntryPreviewSection(
                            state = entryPreviewState,
                            size = entryPreviewSize,
                            onExpandedChange = onPreviewExpandedChange,
                            onRetry = onPreviewRetry,
                            onPageLoad = onPreviewPageLoad,
                            onPageClick = onPreviewPageClick,
                        )
                    }
                } else {
                    null
                },
            )
        }
        val chapterList = @Composable { padding: PaddingValues ->
            SelectableItems(selection = chapterSelection, actions = selectionActions) {
                RowList(
                    modifier = Modifier.fillMaxHeight(),
                    state = chapterListState,
                    contentPadding = padding,
                    fastScroll = true,
                ) {
                    if (!state.childListApplicable) return@RowList
                    item(key = EntryScreenItem.CHAPTER_HEADER, contentType = EntryScreenItem.CHAPTER_HEADER) {
                        EntryChapterHeader(
                            enabled = !isAnySelected,
                            entryType = state.entry.type,
                            chapterCount = state.processedChapters.size,
                            chapterCountBeforeFilters = state.chapterCountBeforeFilters,
                            chapterCountSoFar = state.olderChapters != null,
                            missingChapterCount = state.missingChildCount,
                            unreadCount = state.chapterProgress.unreadCount,
                            catchUpMillis = remember(activity.catchUp, state.chapterProgress) {
                                activity.catchUp.catchUpMillis(state.chapterProgress.unreadChapterIds)
                            },
                            languages = state.languages,
                            onLanguagesClick = onLanguagesClicked,
                            hiddenCount = state.hiddenByScanlatorCount,
                            onHiddenClick = onHiddenChaptersClicked,
                            versions = state.versions,
                            versionsExpanded = state.versionsExpanded,
                            onToggleVersions = mergeListActions.onToggleVersions,
                            onClick = onFilterButtonClicked,
                        )
                    }
                    if (showsVersions) {
                        item(key = EntryScreenItem.VERSIONS, contentType = EntryScreenItem.VERSIONS) {
                            MergeVersionList(state.entry, state.versions, mergeListActions)
                        }
                    }
                    // Older chapters arrive at the oldest end of the list
                    if (olderChaptersFirst) {
                        olderChaptersItem(state.olderChapters, beforeChapters = true, onOlderChaptersRetry)
                    }
                    state.chaptersEmptiedBy?.let { emptiedBy ->
                        item(key = EntryScreenItem.FILTERED_OUT, contentType = EntryScreenItem.FILTERED_OUT) {
                            EntryChaptersFilteredOut(state, emptiedBy, chapterFilterResets)
                        }
                    }
                    if (state.lacksLocalChapters) {
                        item(
                            key = EntryScreenItem.LOCAL_NO_CHAPTERS,
                            contentType = EntryScreenItem.LOCAL_NO_CHAPTERS,
                        ) {
                            LocalChaptersMissing(state.entry.type)
                        }
                    }
                    entryChapterRows(
                        entry = state.entry,
                        chapters = state.chapterListItems,
                        versionRows = state.versionRows,
                        previewSlotAspectRatio = state.chapterPreviewSlotAspectRatio,
                        lockTime = state.lockTime,
                        showLanguages = state.languages.showsSeveral,
                        childProgressLabels = state.childProgressLabels,
                        readChapterDurations = activity.readChapterDurations,
                        highlightedChapterId = highlightedChapterId,
                        chapterHighlightGeneration = chapterHighlightGeneration,
                        isAnyChapterSelected = isAnySelected,
                        chapterSwipeStartAction = chapterSwipeStartAction,
                        chapterSwipeEndAction = chapterSwipeEndAction,
                        onChapterClicked = onChapterClicked,
                        onDownloadChapter = onDownloadChapter,
                        downloadProgressProvider = downloadProgressProvider,
                        downloadFailureProvider = downloadFailureProvider,
                        chapterWork = chapterWork,
                        onChapterSelected = onChapterSelected,
                        onChapterSwipe = onChapterSwipe,
                        onMemberHeaderClicked = onMemberHeaderClicked,
                        onOpenTitleClicked = onOpenTitleClicked,
                        onGroupHeaderClicked = onGroupHeaderClicked,
                        onGroupHeaderLongClicked = onGroupHeaderLongClicked,
                        mergeListActions = mergeListActions,
                        onChapterPreviewClicked = onChapterPreviewClicked,
                    )
                    if (!olderChaptersFirst) {
                        olderChaptersItem(state.olderChapters, beforeChapters = false, onOlderChaptersRetry)
                    }
                }
            }
        }

        val bottomPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding())
        PullRefresh(
            refreshing = state.isRefreshingData,
            onRefresh = onRefresh,
            enabled = !isAnySelected,
            indicatorPadding = PaddingValues(top = contentPadding.calculateTopPadding()),
        ) {
            if (twoPanes) {
                TwoPanes(
                    start = {
                        // The backdrop bleeds into the pane's side room, so it can still reach the window's edge
                        FramedScrollColumn(Modifier.fillMaxHeight(), contentPadding = bottomPadding) {
                            header()
                            about()
                        }
                    },
                    end = { chapterList(contentPadding) },
                )
            } else {
                EntryTabs(
                    state = tabs,
                    chaptersTitle = state.entry.type.entryTypePresentation().childListTitle,
                    selecting = isAnySelected,
                    onEndSelection = { onAllChapterSelected(false) },
                    topPadding = contentPadding.calculateTopPadding(),
                    bottomPadding = contentPadding.calculateBottomPadding(),
                    header = header,
                    chapters = { chapterList(bottomPadding) },
                    about = {
                        FramedScrollColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = tabs.about,
                            contentPadding = bottomPadding,
                        ) {
                            about()
                        }
                    },
                )
            }
        }
    }
}

/**
 * Hands [scrollTo] the row to show for each title [titlesToReveal] names, such as one whose refresh failed: its header
 * in a merge of parts, or the heading the versions are listed under.
 */
@Composable
private fun RevealTitles(
    titlesToReveal: Flow<Long>,
    state: EntryViewModel.State.Success,
    rowsBeforeChapters: Int,
    scrollTo: suspend (index: Int) -> Unit,
) {
    val currentState by rememberUpdatedState(state)
    val currentRowsBeforeChapters by rememberUpdatedState(rowsBeforeChapters)
    val currentScrollTo by rememberUpdatedState(scrollTo)
    LaunchedEffect(titlesToReveal) {
        titlesToReveal.collect { titleId ->
            currentScrollTo(currentState.memberHeaderListIndex(titleId)?.plus(currentRowsBeforeChapters) ?: 0)
        }
    }
}

/** Several sources have no single one to show more of, so their line opens the titles, which name each one's. */
private fun sourceClickAction(
    state: EntryViewModel.State.Success,
    onTitlesClicked: (() -> Unit)?,
    onMissingSourceClicked: (() -> Unit)?,
    onSourceClicked: () -> Unit,
): () -> Unit {
    return onTitlesClicked?.takeIf { state.isMultiSource }
        ?: onMissingSourceClicked?.takeIf { state.isSourceMissing }
        ?: onSourceClicked
}
