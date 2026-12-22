package eu.kanade.presentation.entry

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastMap
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.resolve
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.layout.FramedScrollColumn
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.TwoPanes
import app.katari.presentation.kit.list.ChapterCopies
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.presentation.kit.selection.ItemAction
import app.katari.presentation.kit.selection.ItemSelection
import app.katari.presentation.kit.selection.SelectableItems
import app.katari.presentation.kit.selection.SelectionActions
import app.katari.presentation.kit.sheet.PopoverAnchor
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.sync.ui.entry.EntrySync
import app.katari.sync.ui.question.EntryQuestionBanner
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.entry.chapterwork.ChapterRowWork
import eu.kanade.presentation.entry.chapterwork.ChapterWorkAction
import eu.kanade.presentation.entry.chapterwork.EntryChapterWorkUi
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.ChapterGroupHeader
import eu.kanade.presentation.entry.components.EntryActionRow
import eu.kanade.presentation.entry.components.EntryBottomActionMenu
import eu.kanade.presentation.entry.components.EntryChapterHeader
import eu.kanade.presentation.entry.components.EntryChapterListItem
import eu.kanade.presentation.entry.components.EntryChapterSheet
import eu.kanade.presentation.entry.components.EntryContinueActions
import eu.kanade.presentation.entry.components.EntryInfoBox
import eu.kanade.presentation.entry.components.EntryToolbar
import eu.kanade.presentation.entry.components.ExpandableEntryDescription
import eu.kanade.presentation.entry.components.MergeVersionsHeader
import eu.kanade.presentation.entry.components.MergedEntryRow
import eu.kanade.presentation.entry.components.MergedMemberHeader
import eu.kanade.presentation.entry.components.MissingChapterCountListItem
import eu.kanade.presentation.entry.components.chapterPreview
import eu.kanade.presentation.entry.components.chapterSelectionActions
import eu.kanade.presentation.entry.components.continueMergeNote
import eu.kanade.presentation.entry.components.entryChapterDate
import eu.kanade.presentation.entry.components.entryChapterKindLabel
import eu.kanade.presentation.entry.components.entryChapterLock
import eu.kanade.presentation.entry.components.entryChapterTitle
import eu.kanade.presentation.entry.components.olderChaptersItem
import eu.kanade.presentation.entry.components.preview.PreviewSizeUi
import eu.kanade.presentation.entry.updates.EntryUpdatesLabel
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.tachiyomi.ui.entry.EntryViewModel
import eu.kanade.tachiyomi.ui.entry.activity.EntryActivityViewModel
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterVersionRow
import eu.kanade.tachiyomi.ui.entry.entrySelectionActionLabels
import eu.kanade.tachiyomi.ui.entry.preview.EntryPreviewState
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.plus
import kotlin.time.Instant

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
    onRefresh: () -> Unit,
    onContinueReading: (() -> Unit)?,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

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
    onMultiDeleteClicked: (List<EntryChapter>) -> Unit,

    // For chapter swipe
    onChapterSwipe: (EntryChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,
    onMemberHeaderClicked: (Long) -> Unit,
    onOpenTitleClicked: (Long) -> Unit,
    onGroupHeaderClicked: (ChapterGroupId) -> Unit,
    onGroupHeaderLongClicked: (ChapterGroupId) -> Unit,
    mergeListActions: EntryMergeListActions,
    memberHeadersToReveal: Flow<Long>,

    // Chapter selection
    onChapterSelected: (EntryChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    entryPreviewEnabled: Boolean,
    entryPreviewSize: PreviewSizeUi,
    entryPreviewState: EntryPreviewState,
    onPreviewExpandedChange: (Boolean) -> Unit,
    onPreviewRetry: () -> Unit,
    onPreviewPageLoad: (Int) -> Unit,
    onPreviewPageClick: ((Long, Int) -> Unit)?,
    onOlderChaptersRetry: () -> Unit,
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

    val windowLayout = currentWindowLayout()
    if (!windowLayout.usesTwoPanes) {
        EntryScreenSmallImpl(
            state = state,
            snackbarHostState = snackbarHostState,
            updatesLabel = updatesLabel,
            activity = activity,
            onActivityClicked = onActivityClicked,
            sync = sync,
            chapterSwipeStartAction = chapterSwipeStartAction,
            chapterSwipeEndAction = chapterSwipeEndAction,
            navigateUp = navigateUp,
            onChapterClicked = onChapterClicked,
            onDownloadChapter = onDownloadChapter,
            downloadProgressProvider = downloadProgressProvider,
            chapterWork = chapterWork,
            onAddToLibraryClicked = onAddToLibraryClicked,
            onMergeWithClicked = onMergeWithClicked,
            onWebViewClicked = onWebViewClicked,
            onWebViewLongClicked = onWebViewLongClicked,
            onDuplicatesClicked = onDuplicatesClicked,
            onTagSearch = onTagSearch,
            onCopyTagToClipboard = onCopyTagToClipboard,
            onFilterClicked = onFilterButtonClicked,
            onLanguagesClicked = onLanguagesClicked,
            onRefresh = onRefresh,
            onContinueReading = onContinueReading,
            onSearch = onSearch,
            onCoverClicked = onCoverClicked,
            onShareClicked = onShareClicked,
            onDownloadActionClicked = onDownloadActionClicked,
            bookmarkedDownloadsSupported = bookmarkedDownloadsSupported,
            downloadElsewhere = downloadElsewhere,
            onEditCategoryClicked = onEditCategoryClicked,
            onUpdatesClicked = onUpdatesClicked,
            updatesAnchor = updatesAnchor,
            onEditDisplayNameClicked = onEditDisplayNameClicked,
            onManageMergeClicked = onManageMergeClicked,
            onTitlesClicked = onTitlesClicked,
            onOtherNamesClicked = onOtherNamesClicked,
            onOpenMergedEntryClicked = onOpenMergedEntryClicked,
            onMigrateClicked = onMigrateClicked,
            onMissingSourceClicked = onMissingSourceClicked,
            onRelatedEntriesClicked = onRelatedEntriesClicked,
            onEditNotesClicked = onEditNotesClicked,
            onMultiBookmarkClicked = onMultiBookmarkClicked,
            onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
            onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
            onMultiDeleteClicked = onMultiDeleteClicked,
            onChapterSwipe = onChapterSwipe,
            onMemberHeaderClicked = onMemberHeaderClicked,
            onOpenTitleClicked = onOpenTitleClicked,
            onGroupHeaderClicked = onGroupHeaderClicked,
            onGroupHeaderLongClicked = onGroupHeaderLongClicked,
            mergeListActions = mergeListActions,
            memberHeadersToReveal = memberHeadersToReveal,
            onChapterPreviewClicked = onChapterPreviewClicked,
            onChapterSelected = onChapterSelected,
            onAllChapterSelected = onAllChapterSelected,
            onInvertSelection = onInvertSelection,
            entryPreviewEnabled = entryPreviewEnabled,
            entryPreviewSize = entryPreviewSize,
            entryPreviewState = entryPreviewState,
            onPreviewExpandedChange = onPreviewExpandedChange,
            onPreviewRetry = onPreviewRetry,
            onPreviewPageLoad = onPreviewPageLoad,
            onPreviewPageClick = onPreviewPageClick,
            onOlderChaptersRetry = onOlderChaptersRetry,
        )
    } else {
        EntryScreenLargeImpl(
            state = state,
            snackbarHostState = snackbarHostState,
            chapterSwipeStartAction = chapterSwipeStartAction,
            chapterSwipeEndAction = chapterSwipeEndAction,
            updatesLabel = updatesLabel,
            activity = activity,
            onActivityClicked = onActivityClicked,
            sync = sync,
            navigateUp = navigateUp,
            onChapterClicked = onChapterClicked,
            onDownloadChapter = onDownloadChapter,
            downloadProgressProvider = downloadProgressProvider,
            chapterWork = chapterWork,
            onAddToLibraryClicked = onAddToLibraryClicked,
            onMergeWithClicked = onMergeWithClicked,
            onWebViewClicked = onWebViewClicked,
            onWebViewLongClicked = onWebViewLongClicked,
            onDuplicatesClicked = onDuplicatesClicked,
            onTagSearch = onTagSearch,
            onCopyTagToClipboard = onCopyTagToClipboard,
            onFilterButtonClicked = onFilterButtonClicked,
            onLanguagesClicked = onLanguagesClicked,
            onRefresh = onRefresh,
            onContinueReading = onContinueReading,
            onSearch = onSearch,
            onCoverClicked = onCoverClicked,
            onShareClicked = onShareClicked,
            onDownloadActionClicked = onDownloadActionClicked,
            bookmarkedDownloadsSupported = bookmarkedDownloadsSupported,
            downloadElsewhere = downloadElsewhere,
            onEditCategoryClicked = onEditCategoryClicked,
            onUpdatesClicked = onUpdatesClicked,
            updatesAnchor = updatesAnchor,
            onEditDisplayNameClicked = onEditDisplayNameClicked,
            onManageMergeClicked = onManageMergeClicked,
            onTitlesClicked = onTitlesClicked,
            onOtherNamesClicked = onOtherNamesClicked,
            onOpenMergedEntryClicked = onOpenMergedEntryClicked,
            onMigrateClicked = onMigrateClicked,
            onMissingSourceClicked = onMissingSourceClicked,
            onRelatedEntriesClicked = onRelatedEntriesClicked,
            onEditNotesClicked = onEditNotesClicked,
            onMultiBookmarkClicked = onMultiBookmarkClicked,
            onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
            onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
            onMultiDeleteClicked = onMultiDeleteClicked,
            onChapterSwipe = onChapterSwipe,
            onMemberHeaderClicked = onMemberHeaderClicked,
            onOpenTitleClicked = onOpenTitleClicked,
            onGroupHeaderClicked = onGroupHeaderClicked,
            onGroupHeaderLongClicked = onGroupHeaderLongClicked,
            mergeListActions = mergeListActions,
            memberHeadersToReveal = memberHeadersToReveal,
            onChapterPreviewClicked = onChapterPreviewClicked,
            onChapterSelected = onChapterSelected,
            onAllChapterSelected = onAllChapterSelected,
            onInvertSelection = onInvertSelection,
            entryPreviewEnabled = entryPreviewEnabled,
            entryPreviewSize = entryPreviewSize,
            entryPreviewState = entryPreviewState,
            onPreviewExpandedChange = onPreviewExpandedChange,
            onPreviewRetry = onPreviewRetry,
            onPreviewPageLoad = onPreviewPageLoad,
            onPreviewPageClick = onPreviewPageClick,
            onOlderChaptersRetry = onOlderChaptersRetry,
        )
    }
}

@Composable
private fun EntryScreenSmallImpl(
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
    onDownloadChapter: ((List<EntryChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    chapterWork: EntryChapterWorkUi,
    onAddToLibraryClicked: () -> Unit,
    onMergeWithClicked: (() -> Unit)?,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onDuplicatesClicked: (() -> Unit)?,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterClicked: () -> Unit,
    onLanguagesClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueReading: (() -> Unit)?,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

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
    onMultiDeleteClicked: (List<EntryChapter>) -> Unit,

    // For chapter swipe
    onChapterSwipe: (EntryChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,
    onMemberHeaderClicked: (Long) -> Unit,
    onOpenTitleClicked: (Long) -> Unit,
    onGroupHeaderClicked: (ChapterGroupId) -> Unit,
    onGroupHeaderLongClicked: (ChapterGroupId) -> Unit,
    mergeListActions: EntryMergeListActions,
    memberHeadersToReveal: Flow<Long>,
    onChapterPreviewClicked: (EntryChapterList.Item) -> Unit,

    // Chapter selection
    onChapterSelected: (EntryChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    entryPreviewEnabled: Boolean,
    entryPreviewSize: PreviewSizeUi,
    entryPreviewState: EntryPreviewState,
    onPreviewExpandedChange: (Boolean) -> Unit,
    onPreviewRetry: () -> Unit,
    onPreviewPageLoad: (Int) -> Unit,
    onPreviewPageClick: ((Long, Int) -> Unit)?,
    onOlderChaptersRetry: () -> Unit,
) {
    val chapterListState = rememberLazyListState()
    // The rows the list shows above the chapters, one more on a title opened on its own that belongs to a merge.
    val rowsBeforeChapters = if (state.mergedEntry != null) 5 else 4
    var topBarHeight by remember { mutableIntStateOf(0) }
    RevealMemberHeaders(memberHeadersToReveal, state, chapterListState, rowsBeforeChapters, topBarHeight)
    var highlightedChapterId by remember { mutableStateOf<Long?>(null) }
    var chapterHighlightGeneration by remember { mutableIntStateOf(0) }

    val (chapters, listItem, isAnySelected) = remember(state) {
        Triple(
            first = state.processedChapters,
            second = state.chapterListItems,
            third = state.isAnySelected,
        )
    }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = isAnySelected,
        onBackCompleted = { onAllChapterSelected(false) },
    )

    val selectionActions = sharedChapterSelectionActions(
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
    )

    Scaffold(
        topBar = {
            val selectedChapterCount = state.selectedChapters.size
            val isFirstItemVisible by remember {
                derivedStateOf { chapterListState.firstVisibleItemIndex == 0 }
            }
            val isFirstItemScrolled by remember {
                derivedStateOf { chapterListState.firstVisibleItemScrollOffset > 0 }
            }
            val titleAlpha by animateFloatAsState(
                if (!isFirstItemVisible) 1f else 0f,
                label = "Top Bar Title",
            )
            val backgroundAlpha by animateFloatAsState(
                if (!isFirstItemVisible || isFirstItemScrolled) 1f else 0f,
                label = "Top Bar Background",
            )
            EntryToolbar(
                modifier = Modifier.onSizeChanged { topBarHeight = it.height },
                title = state.entry.displayTitle,
                hasFilters = state.filterActive,
                navigateUp = navigateUp,
                onClickFilter = onFilterClicked,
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
            SharedEntryBottomActionMenu(
                selected = state.selectedChapters,
                actions = selectionActions,
                fillFraction = 1f,
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            onContinueReading?.let { continueAction ->
                // Shown once progress is known, so it doesn't offer to start what is already being read.
                val isFABVisible = state.hasUnreadChapters && !isAnySelected && state.childProgressLoaded
                val targetListIndex = state.chapterListIndex(state.continueTargetChapterId)?.plus(rowsBeforeChapters)
                EntryContinueActions(
                    listState = chapterListState,
                    continueTargetListIndex = targetListIndex,
                    topOcclusionPx = topBarHeight,
                    isReading = state.hasStartedReading,
                    targetChapter = state.continueTargetChapter,
                    entryType = state.entry.type,
                    visible = isFABVisible,
                    onTargetReached = {
                        highlightedChapterId = state.continueTargetChapterId
                        chapterHighlightGeneration++
                    },
                    onContinueReading = continueAction,
                    handOffNote = sync.handOffNote,
                    mergeNote = continueMergeNote(
                        kind = state.mergeKind,
                        target = state.continueTargetChapter,
                        readingMemberId = state.readingMemberId,
                        memberIds = state.memberIds,
                        readMemberIds = state.readMemberIds,
                        memberNameById = state.memberNameById,
                        memberTitleById = state.memberTitleById,
                    ),
                )
            }
        },
    ) { contentPadding ->
        val topPadding = contentPadding.calculateTopPadding()

        PullRefresh(
            refreshing = state.isRefreshingData,
            onRefresh = onRefresh,
            enabled = !isAnySelected,
            indicatorPadding = PaddingValues(top = topPadding),
        ) {
            SelectableItems(selection = chapterSelection, actions = selectionActions) {
                RowList(
                    modifier = Modifier.fillMaxHeight(),
                    state = chapterListState,
                    contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                    fastScroll = true,
                    fastScrollTopPadding = topPadding,
                ) {
                    val backdropBleed = columnInset
                    item(
                        key = EntryScreenItem.INFO_BOX,
                        contentType = EntryScreenItem.INFO_BOX,
                    ) {
                        EntryInfoBox(
                            coverAbove = false,
                            appBarPadding = topPadding,
                            backdropBleed = backdropBleed,
                            entry = state.entry,
                            contentRating = state.contentRating,
                            sourceName = state.sourceName,
                            isStubSource = state.isSourceMissing,
                            titleCount = state.memberIds.size,
                            onCoverClick = onCoverClicked,
                            onSourceClick = sourceClickAction(
                                state,
                                onTitlesClicked,
                                onMissingSourceClicked,
                                onSearch,
                            ),
                            onTitlesClick = onTitlesClicked,
                            onOtherNamesClick = onOtherNamesClicked,
                            doSearch = onSearch,
                        )
                    }

                    state.mergedEntry?.let { mergedEntry ->
                        item(
                            key = EntryScreenItem.MERGED_ENTRY,
                            contentType = EntryScreenItem.MERGED_ENTRY,
                        ) {
                            MergedEntryRow(
                                mergedEntry = mergedEntry,
                                titleChapterCount = state.chapters.size,
                                onClick = onOpenMergedEntryClicked,
                            )
                        }
                    }

                    item(
                        key = EntryScreenItem.ACTION_ROW,
                        contentType = EntryScreenItem.ACTION_ROW,
                    ) {
                        Column {
                            sync.question?.let { EntryQuestionBanner(it, sync.onChooseQuestion) }
                            EntryActionRow(
                                favorite = state.entry.favorite,
                                mergedEntryTitle = state.mergedEntry?.entry?.displayTitle,
                                updatesLabel = updatesLabel,
                                onAddToLibraryClicked = onAddToLibraryClicked,
                                onMergeWithClicked = onMergeWithClicked,
                                onWebViewClicked = onWebViewClicked,
                                onWebViewLongClicked = onWebViewLongClicked,
                                onRelatedEntriesClicked = onRelatedEntriesClicked,
                                onDuplicatesClicked = onDuplicatesClicked,
                                onUpdatesClicked = onUpdatesClicked,
                                updatesAnchor = updatesAnchor,
                                onEditCategory = onEditCategoryClicked,
                                activity = activity.summary,
                                onActivityClicked = onActivityClicked,
                            )
                        }
                    }

                    item(
                        key = EntryScreenItem.DESCRIPTION_WITH_TAG,
                        contentType = EntryScreenItem.DESCRIPTION_WITH_TAG,
                    ) {
                        ExpandableEntryDescription(
                            defaultExpandState = false,
                            alwaysWrapTags = false,
                            description = state.entry.description,
                            tagsProvider = { state.entry.genre },
                            notes = state.entry.notes,
                            onTagSearch = onTagSearch,
                            onCopyTagToClipboard = onCopyTagToClipboard,
                            onEditNotes = onEditNotesClicked,
                            entryPreviewEnabled = entryPreviewEnabled,
                            entryPreviewSize = entryPreviewSize,
                            entryPreviewState = entryPreviewState,
                            onPreviewExpandedChange = onPreviewExpandedChange,
                            onPreviewRetry = onPreviewRetry,
                            onPreviewPageLoad = onPreviewPageLoad,
                            onPreviewPageClick = onPreviewPageClick,
                        )
                    }

                    if (state.childListApplicable) {
                        item(
                            key = EntryScreenItem.CHAPTER_HEADER,
                            contentType = EntryScreenItem.CHAPTER_HEADER,
                        ) {
                            EntryChapterHeader(
                                enabled = !isAnySelected,
                                entryType = state.entry.type,
                                chapterCount = chapters.size,
                                chapterCountSoFar = state.olderChapters != null,
                                missingChapterCount = state.missingChildCount,
                                unreadCount = state.chapterProgress.unreadCount,
                                catchUpMillis = remember(activity.catchUp, state.chapterProgress) {
                                    activity.catchUp.catchUpMillis(state.chapterProgress.unreadChapterIds)
                                },
                                languages = state.languages,
                                onLanguagesClick = onLanguagesClicked,
                                onClick = onFilterClicked,
                            )
                        }

                        // Older chapters arrive at the oldest end of the list
                        val olderChaptersFirst = !state.entry.sortDescending()
                        if (olderChaptersFirst) {
                            olderChaptersItem(
                                state.olderChapters,
                                beforeChapters = true,
                                onOlderChaptersRetry,
                            )
                        }

                        sharedChapterItems(
                            entry = state.entry,
                            chapters = listItem,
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
                            olderChaptersItem(
                                state.olderChapters,
                                beforeChapters = false,
                                onOlderChaptersRetry,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EntryScreenLargeImpl(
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
    onDownloadChapter: ((List<EntryChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    chapterWork: EntryChapterWorkUi,
    onAddToLibraryClicked: () -> Unit,
    onMergeWithClicked: (() -> Unit)?,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onDuplicatesClicked: (() -> Unit)?,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterButtonClicked: () -> Unit,
    onLanguagesClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueReading: (() -> Unit)?,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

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
    onMultiDeleteClicked: (List<EntryChapter>) -> Unit,

    // For swipe actions
    onChapterSwipe: (EntryChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,
    onMemberHeaderClicked: (Long) -> Unit,
    onOpenTitleClicked: (Long) -> Unit,
    onGroupHeaderClicked: (ChapterGroupId) -> Unit,
    onGroupHeaderLongClicked: (ChapterGroupId) -> Unit,
    mergeListActions: EntryMergeListActions,
    memberHeadersToReveal: Flow<Long>,
    onChapterPreviewClicked: (EntryChapterList.Item) -> Unit,

    // Chapter selection
    onChapterSelected: (EntryChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    entryPreviewEnabled: Boolean,
    entryPreviewSize: PreviewSizeUi,
    entryPreviewState: EntryPreviewState,
    onPreviewExpandedChange: (Boolean) -> Unit,
    onPreviewRetry: () -> Unit,
    onPreviewPageLoad: (Int) -> Unit,
    onPreviewPageClick: ((Long, Int) -> Unit)?,
    onOlderChaptersRetry: () -> Unit,
) {
    val density = LocalDensity.current

    val (chapters, listItem, isAnySelected) = remember(state) {
        Triple(
            first = state.processedChapters,
            second = state.chapterListItems,
            third = state.isAnySelected,
        )
    }

    val insetPadding = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
    var topBarHeight by remember { mutableIntStateOf(0) }

    val chapterListState = rememberLazyListState()
    RevealMemberHeaders(memberHeadersToReveal, state, chapterListState, rowsBeforeChapters = 1, topBarHeight)
    var highlightedChapterId by remember { mutableStateOf<Long?>(null) }
    var chapterHighlightGeneration by remember { mutableIntStateOf(0) }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = isAnySelected,
        onBackCompleted = { onAllChapterSelected(false) },
    )

    val selectionActions = sharedChapterSelectionActions(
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
    )

    Scaffold(
        frame = ScreenFrame.ListDetail,
        topBar = {
            val selectedChapterCount = state.selectedChapters.size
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
                entryType = state.entry.type,
                onCancelActionMode = { onAllChapterSelected(false) },
                actionModeCounter = selectedChapterCount,
                onSelectAll = { onAllChapterSelected(true) },
                onInvertSelection = { onInvertSelection() },
                titleAlphaProvider = { 1f },
                backgroundAlphaProvider = { 1f },
            )
        },
        bottomBar = {
            // Aligned by its own modifier: a wrapper would always be laid out, and the scaffold then drops the
            // navigation bar inset under the FAB
            SharedEntryBottomActionMenu(
                selected = state.selectedChapters,
                actions = selectionActions,
                fillFraction = 0.5f,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.End),
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            onContinueReading?.let { continueAction ->
                // Shown once progress is known, so it doesn't offer to start what is already being read.
                val isFABVisible = state.hasUnreadChapters && !isAnySelected && state.childProgressLoaded
                val targetListIndex = state.chapterListIndex(state.continueTargetChapterId)?.plus(1)
                EntryContinueActions(
                    listState = chapterListState,
                    continueTargetListIndex = targetListIndex,
                    topOcclusionPx = topBarHeight,
                    isReading = state.hasStartedReading,
                    targetChapter = state.continueTargetChapter,
                    entryType = state.entry.type,
                    visible = isFABVisible,
                    onTargetReached = {
                        highlightedChapterId = state.continueTargetChapterId
                        chapterHighlightGeneration++
                    },
                    onContinueReading = continueAction,
                    handOffNote = sync.handOffNote,
                    mergeNote = continueMergeNote(
                        kind = state.mergeKind,
                        target = state.continueTargetChapter,
                        readingMemberId = state.readingMemberId,
                        memberIds = state.memberIds,
                        readMemberIds = state.readMemberIds,
                        memberNameById = state.memberNameById,
                        memberTitleById = state.memberTitleById,
                    ),
                )
            }
        },
    ) { contentPadding ->
        PullRefresh(
            refreshing = state.isRefreshingData,
            onRefresh = onRefresh,
            enabled = !isAnySelected,
            indicatorPadding = insetPadding + PaddingValues(top = with(density) { topBarHeight.toDp() }),
        ) {
            TwoPanes(
                start = {
                    // The backdrop bleeds into the pane's side room, so it can still reach the window's edge
                    FramedScrollColumn(
                        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                    ) {
                        EntryInfoBox(
                            coverAbove = !currentWindowLayout().isShort,
                            appBarPadding = contentPadding.calculateTopPadding(),
                            backdropBleed = columnInset,
                            entry = state.entry,
                            contentRating = state.contentRating,
                            sourceName = state.sourceName,
                            isStubSource = state.isSourceMissing,
                            titleCount = state.memberIds.size,
                            onCoverClick = onCoverClicked,
                            onSourceClick = sourceClickAction(
                                state,
                                onTitlesClicked,
                                onMissingSourceClicked,
                                onSearch,
                            ),
                            onTitlesClick = onTitlesClicked,
                            onOtherNamesClick = onOtherNamesClicked,
                            doSearch = onSearch,
                        )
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
                            onRelatedEntriesClicked = onRelatedEntriesClicked,
                            onDuplicatesClicked = onDuplicatesClicked,
                            onUpdatesClicked = onUpdatesClicked,
                            updatesAnchor = updatesAnchor,
                            onEditCategory = onEditCategoryClicked,
                            activity = activity.summary,
                            onActivityClicked = onActivityClicked,
                        )
                        ExpandableEntryDescription(
                            defaultExpandState = true,
                            alwaysWrapTags = true,
                            description = state.entry.description,
                            tagsProvider = { state.entry.genre },
                            notes = state.entry.notes,
                            onTagSearch = onTagSearch,
                            onCopyTagToClipboard = onCopyTagToClipboard,
                            onEditNotes = onEditNotesClicked,
                            entryPreviewEnabled = entryPreviewEnabled,
                            entryPreviewSize = entryPreviewSize,
                            entryPreviewState = entryPreviewState,
                            onPreviewExpandedChange = onPreviewExpandedChange,
                            onPreviewRetry = onPreviewRetry,
                            onPreviewPageLoad = onPreviewPageLoad,
                            onPreviewPageClick = onPreviewPageClick,
                        )
                    }
                },
                end = {
                    SelectableItems(selection = chapterSelection, actions = selectionActions) {
                        RowList(
                            modifier = Modifier.fillMaxHeight(),
                            state = chapterListState,
                            contentPadding = PaddingValues(
                                top = contentPadding.calculateTopPadding(),
                                bottom = contentPadding.calculateBottomPadding(),
                            ),
                            fastScroll = true,
                        ) {
                            if (state.childListApplicable) {
                                item(
                                    key = EntryScreenItem.CHAPTER_HEADER,
                                    contentType = EntryScreenItem.CHAPTER_HEADER,
                                ) {
                                    EntryChapterHeader(
                                        enabled = !isAnySelected,
                                        entryType = state.entry.type,
                                        chapterCount = chapters.size,
                                        chapterCountSoFar = state.olderChapters != null,
                                        missingChapterCount = state.missingChildCount,
                                        unreadCount = state.chapterProgress.unreadCount,
                                        catchUpMillis = remember(activity.catchUp, state.chapterProgress) {
                                            activity.catchUp.catchUpMillis(state.chapterProgress.unreadChapterIds)
                                        },
                                        languages = state.languages,
                                        onLanguagesClick = onLanguagesClicked,
                                        onClick = onFilterButtonClicked,
                                    )
                                }

                                // Older chapters arrive at the oldest end of the list
                                val olderChaptersFirst = !state.entry.sortDescending()
                                if (olderChaptersFirst) {
                                    olderChaptersItem(
                                        state.olderChapters,
                                        beforeChapters = true,
                                        onOlderChaptersRetry,
                                    )
                                }

                                sharedChapterItems(
                                    entry = state.entry,
                                    chapters = listItem,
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
                                    olderChaptersItem(
                                        state.olderChapters,
                                        beforeChapters = false,
                                        onOlderChaptersRetry,
                                    )
                                }
                            }
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun SharedEntryBottomActionMenu(
    selected: List<EntryChapterList.Item>,
    actions: SelectionActions,
    fillFraction: Float,
    modifier: Modifier = Modifier,
) {
    EntryBottomActionMenu(
        visible = selected.isNotEmpty(),
        actions = actions,
        modifier = modifier.fillMaxWidth(fillFraction),
    )
}

/** The actions on the selected chapters, for their bar and for the chapter rows' right-click menus. */
@Composable
private fun sharedChapterSelectionActions(
    selected: List<EntryChapterList.Item>,
    childProgressLabels: Map<Long, EntryChildProgressLabel>,
    onMultiBookmarkClicked: ((List<EntryChapter>, bookmarked: Boolean) -> Unit)?,
    onMultiMarkAsReadClicked: ((List<EntryChapter>, markAsRead: Boolean) -> Unit)?,
    onMarkPreviousAsReadClicked: ((EntryChapter) -> Unit)?,
    onDownloadChapter: ((List<EntryChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    chapterWork: EntryChapterWorkUi,
    onMultiDeleteClicked: (List<EntryChapter>) -> Unit,
    onClearSelection: () -> Unit,
): SelectionActions {
    val presentationFeature = LocalAppUiGraph.current.entryTypePresentationFeature
    val selectionTypes = remember(selected) { selected.fastMap { it.entry.type } }
    val selectionPresentation = remember(selectionTypes) {
        selectionTypes.selectionEntryTypePresentation(presentationFeature)
    }
    val selectionActionLabels = remember(selectionTypes) {
        selectionTypes.entrySelectionActionLabels(presentationFeature)
    }
    return chapterSelectionActions(
        onBookmarkClicked = onMultiBookmarkClicked?.let { callback ->
            { callback(selected.fastMap { it.chapter }, true) }
        }?.takeIf { selected.fastAny { !it.chapter.bookmark } },
        onRemoveBookmarkClicked = onMultiBookmarkClicked?.let { callback ->
            { callback(selected.fastMap { it.chapter }, false) }
        }?.takeIf { selected.fastAll { it.chapter.bookmark } },
        bookmarkLabel = selectionPresentation.bookmarkChildLabel,
        removeBookmarkLabel = selectionPresentation.removeBookmarkChildLabel,
        onMarkAsReadClicked = onMultiMarkAsReadClicked?.let { callback ->
            { callback(selected.fastMap { it.chapter }, true) }
        }?.takeIf { selected.fastAny { !it.chapter.read } },
        onMarkAsUnreadClicked = onMultiMarkAsReadClicked?.let { callback ->
            { callback(selected.fastMap { it.chapter }, false) }
        }?.takeIf { selected.fastAny { it.chapter.read || it.chapter.id in childProgressLabels } },
        markAsReadLabel = selectionActionLabels.markAsReadLabel,
        markAsUnreadLabel = selectionActionLabels.markAsUnreadLabel,
        markPreviousAsReadLabel = selectionPresentation.markPreviousAsConsumedLabel,
        onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked?.let { callback ->
            { callback(selected[0].chapter) }
        }?.takeIf { selected.size == 1 },
        onDownloadClicked = {
            onDownloadChapter!!(selected.toList(), ChapterDownloadAction.START)
        }.takeIf {
            onDownloadChapter != null && selected.fastAny { it.downloadState != EntryDownloadState.DOWNLOADED }
        },
        onDeleteClicked = {
            onMultiDeleteClicked(selected.fastMap { it.chapter })
        }.takeIf {
            selected.fastAny { it.downloadState == EntryDownloadState.DOWNLOADED }
        },
        workActions = chapterWork.kinds.mapNotNull { kind ->
            ItemAction(
                label = stringResource(kind.presentation.actionLabel(ChapterWorkAction.START)),
                icon = kind.presentation.icon,
                onClick = { kind.onAction(selected.toList(), ChapterWorkAction.START) },
            ).takeIf {
                selected.fastAny { item ->
                    val status = kind.statuses[item.id]
                    status == null || status is EntryChapterWorkStatus.Failed
                }
            }
        },
        workOverflow = chapterWork.kinds.mapNotNull { kind ->
            ItemAction(
                label = stringResource(kind.presentation.actionLabel(ChapterWorkAction.DELETE_RESULTS)),
                icon = MaterialSymbols.Rounded.Delete,
                onClick = { kind.onAction(selected.toList(), ChapterWorkAction.DELETE_RESULTS) },
            ).takeIf { selected.fastAny { kind.statuses[it.id] == EntryChapterWorkStatus.Done } }
        },
        downloadElsewhere = if (onDownloadChapter != null && selected.isNotEmpty()) {
            entryChaptersElsewhere(selected)
        } else {
            null
        },
        onDownloadElsewhereOpened = onClearSelection,
    )
}

private fun LazyListScope.sharedChapterItems(
    entry: Entry,
    chapters: List<EntryChapterList>,
    versionRows: Map<Long, EntryChapterVersionRow>,
    previewSlotAspectRatio: Float?,
    /** The time the chapters' locks are read at; a locked chapter opens its sheet rather than itself. */
    lockTime: Long,
    /** Whether the chapters are in several languages, so each row says its own. */
    showLanguages: Boolean,
    childProgressLabels: Map<Long, EntryChildProgressLabel>,
    readChapterDurations: Map<Long, Long>,
    highlightedChapterId: Long?,
    chapterHighlightGeneration: Int,
    isAnyChapterSelected: Boolean,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    onChapterClicked: ((EntryChapter) -> Unit)?,
    onDownloadChapter: ((List<EntryChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    chapterWork: EntryChapterWorkUi,
    onChapterSelected: (EntryChapterList.Item, Boolean, Boolean) -> Unit,
    onChapterSwipe: (EntryChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,
    onMemberHeaderClicked: (Long) -> Unit,
    onOpenTitleClicked: (Long) -> Unit,
    onGroupHeaderClicked: (ChapterGroupId) -> Unit,
    onGroupHeaderLongClicked: (ChapterGroupId) -> Unit,
    mergeListActions: EntryMergeListActions,
    onChapterPreviewClicked: (EntryChapterList.Item) -> Unit,
) {
    // Member headers, and group headers outside a merge, split the list, so each member's or group's chapters are a
    // card of their own; a merged member's group headers are rows of its card.
    val positions = RowGroupPosition.ofRuns(chapters) {
        it !is EntryChapterList.MemberHeader &&
            it !is EntryChapterList.VersionsHeader &&
            (it !is EntryChapterList.GroupHeader || it.nested)
    }
    itemsIndexed(
        items = chapters,
        key = { _, item ->
            when (item) {
                is EntryChapterList.MemberHeader -> "member-header-${item.entryId}"
                is EntryChapterList.VersionsHeader -> "versions-header"
                is EntryChapterList.GroupHeader ->
                    "group-header-${item.group.entryId}-${item.group.storedKey}"
                is EntryChapterList.MissingCount -> "missing-count-${item.id}"
                is EntryChapterList.Item -> "chapter-${item.id}"
            }
        },
        contentType = { _, item ->
            when (item) {
                is EntryChapterList.MemberHeader,
                is EntryChapterList.VersionsHeader,
                is EntryChapterList.GroupHeader,
                -> EntryScreenItem.CHAPTER_GROUP_HEADER
                else -> EntryScreenItem.CHAPTER
            }
        },
    ) { index, item ->
        val haptic = LocalHapticFeedback.current
        val formatDuration = rememberStatisticsDurationFormatter()

        when (item) {
            is EntryChapterList.MemberHeader -> {
                MergedMemberHeader(
                    memberId = item.entryId,
                    title = item.title,
                    sourceName = item.sourceName,
                    childCount = item.childCount,
                    unreadCount = item.unreadCount,
                    lastNewAt = item.lastNewAt,
                    failure = item.failure,
                    expanded = item.expanded,
                    entryType = entry.type,
                    actions = mergeListActions,
                    onClick = { onMemberHeaderClicked(item.entryId) },
                    onOpen = { onOpenTitleClicked(item.entryId) },
                )
            }
            is EntryChapterList.VersionsHeader -> Column {
                MergeVersionsHeader(
                    entry = entry,
                    versions = item.versions,
                    expanded = item.expanded,
                    actions = mergeListActions,
                )
            }
            is EntryChapterList.GroupHeader -> {
                val header = @Composable {
                    ChapterGroupHeader(
                        title = item.title,
                        childCount = item.childCount,
                        unreadCount = item.unreadCount,
                        expanded = item.expanded,
                        nested = item.nested,
                        entryType = entry.type,
                        onClick = { onGroupHeaderClicked(item.group) },
                        onLongClick = {
                            onGroupHeaderLongClicked(item.group)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                    )
                }
                if (item.nested) {
                    RowGroupItem(position = positions[index] ?: RowGroupPosition.Alone, content = header)
                } else {
                    header()
                }
            }
            is EntryChapterList.MissingCount -> RowGroupItem(position = positions[index] ?: RowGroupPosition.Alone) {
                MissingChapterCountListItem(count = item.count, entryType = entry.type)
            }
            is EntryChapterList.Item -> RowGroupItem(position = positions[index] ?: RowGroupPosition.Alone) {
                val versionRow = versionRows[item.id]
                // An unfolded copy opens itself; selecting stays with the chapters' own rows
                val unfolded = versionRow?.unfolded == true
                val lock = entryChapterLock(item.chapter, lockTime)
                val onOpen = if (lock != null) {
                    { _: EntryChapter -> onChapterPreviewClicked(item) }
                } else {
                    onChapterClicked
                }
                EntryChapterListItem(
                    title = entryChapterTitle(entry, item.chapter),
                    date = entryChapterDate(item.chapter),
                    readProgress = childProgressLabels[item.chapter.id]
                        ?.resolve(currentPlatformContext()),
                    duration = readChapterDurations[item.chapter.id]
                        ?.takeIf { item.chapter.read }
                        ?.let(formatDuration),
                    scanlator = item.chapter.scanlator.takeIf { !it.isNullOrBlank() },
                    language = item.chapter.language.takeIf { showLanguages },
                    kind = entryChapterKindLabel(item.entry.type, item.chapter),
                    summary = item.chapter.summary.takeIf { entry.showsChapterPreviews },
                    preview = chapterPreview(item.entry.source, item.chapter.previewUrl).takeIf {
                        entry.showsChapterPreviews
                    },
                    previewAspectRatio = item.chapter.previewAspectRatio,
                    previewSlotAspectRatio = previewSlotAspectRatio,
                    onPreviewClick = { onChapterPreviewClicked(item) },
                    read = item.chapter.read,
                    bookmark = item.chapter.bookmark,
                    hasMusic = item.chapter.hasMusic,
                    selected = item.selected,
                    downloadIndicatorEnabled = !isAnyChapterSelected && onDownloadChapter != null,
                    downloadStateProvider = { item.downloadState },
                    downloadProgressProvider = { downloadProgressProvider(item.id) },
                    highlightTrigger = chapterHighlightGeneration.takeIf {
                        item.chapter.id == highlightedChapterId
                    },
                    presentation = item.entry.type.entryTypePresentation(),
                    chapterSwipeStartAction = chapterSwipeStartAction,
                    chapterSwipeEndAction = chapterSwipeEndAction,
                    onLongClick = {
                        if (unfolded) return@EntryChapterListItem
                        onChapterSelected(item, !item.selected, true)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onClick = {
                        if (unfolded) {
                            if (!isAnyChapterSelected) onOpen?.invoke(item.chapter)
                        } else {
                            onChapterItemClick(
                                chapterItem = item,
                                isAnyChapterSelected = isAnyChapterSelected,
                                onToggleSelection = { onChapterSelected(item, !item.selected, false) },
                                onChapterClicked = onOpen,
                            )
                        }
                    },
                    onToggleSelection = { if (!unfolded) onChapterSelected(item, !item.selected, false) },
                    onSelectRange = { if (!unfolded) onChapterSelected(item, true, true) },
                    onOpen = onOpen?.let { open -> { open(item.chapter) } },
                    onDownloadClick = if (onDownloadChapter != null) {
                        { onDownloadChapter(listOf(item), it) }
                    } else {
                        null
                    },
                    onChapterSwipe = {
                        onChapterSwipe(item, it)
                    },
                    workProvider = {
                        chapterWork.kinds.map { kind ->
                            ChapterRowWork(kind.presentation, kind.statuses[item.id]) { action ->
                                kind.onAction(listOf(item), action)
                            }
                        }
                    },
                    downloadElsewhere = if (onDownloadChapter != null) entryChaptersElsewhere(listOf(item)) else null,
                    origin = versionRow?.sourceName,
                    copies = versionRow?.takeIf { it.otherCount > 0 }?.let { row ->
                        ChapterCopies(row.otherCount, row.expanded) { mergeListActions.onToggleCopies(item.id) }
                    },
                    depth = if (unfolded) 1 else 0,
                    lock = lock,
                    note = item.chapter.note,
                )
            }
        }
    }
}

private fun onChapterItemClick(
    chapterItem: EntryChapterList.Item,
    isAnyChapterSelected: Boolean,
    onToggleSelection: (Boolean) -> Unit,
    onChapterClicked: ((EntryChapter) -> Unit)?,
) {
    when {
        chapterItem.selected -> onToggleSelection(false)
        isAnyChapterSelected -> onToggleSelection(true)
        else -> onChapterClicked?.invoke(chapterItem.chapter)
    }
}

/** Scrolls to the header of each member [memberHeadersToReveal] names, such as one whose refresh failed. */
@Composable
private fun RevealMemberHeaders(
    memberHeadersToReveal: Flow<Long>,
    state: EntryViewModel.State.Success,
    listState: LazyListState,
    rowsBeforeChapters: Int,
    /** How far the top bar covers the list, which the revealed header has to clear. */
    topOcclusionPx: Int,
) {
    val currentState by rememberUpdatedState(state)
    val currentTopOcclusionPx by rememberUpdatedState(topOcclusionPx)
    LaunchedEffect(memberHeadersToReveal, listState) {
        memberHeadersToReveal.collect { memberId ->
            currentState.memberHeaderListIndex(memberId)?.let {
                listState.animateScrollToItem(it + rowsBeforeChapters, scrollOffset = -currentTopOcclusionPx)
            }
        }
    }
}

/** Several sources have no single name to search for, so their line opens the titles, which name each one's. */
private fun sourceClickAction(
    state: EntryViewModel.State.Success,
    onTitlesClicked: (() -> Unit)?,
    onMissingSourceClicked: (() -> Unit)?,
    onSearch: (query: String, global: Boolean) -> Unit,
): () -> Unit {
    return onTitlesClicked?.takeIf { state.isMultiSource }
        ?: onMissingSourceClicked?.takeIf { state.isSourceMissing }
        ?: { onSearch(state.sourceSearchQuery, false) }
}
