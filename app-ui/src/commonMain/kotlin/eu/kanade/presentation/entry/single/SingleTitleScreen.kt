package eu.kanade.presentation.entry.single

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.layout.FramedScrollColumn
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.TwoPanes
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.sync.ui.entry.EntrySync
import app.katari.sync.ui.question.EntryQuestionBanner
import eu.kanade.presentation.entry.about.EntryAbout
import eu.kanade.presentation.entry.chapterwork.EntryChapterWorkUi
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.EntryActionRow
import eu.kanade.presentation.entry.components.EntryToolbar
import eu.kanade.presentation.entry.components.entryChapterLock
import eu.kanade.presentation.entry.components.entryChapterPlace
import eu.kanade.tachiyomi.ui.entry.EntryViewModel
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import eu.kanade.tachiyomi.ui.entry.mainaction.EntryMainAction
import eu.kanade.tachiyomi.ui.entry.related.RelatedEntriesUi
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.statistics.entry.EntryActivitySummary

/**
 * The page of a title that is always one chapter, such as a film or a gallery. The title itself takes the room a
 * series gives its chapters: its artwork leads, then how far the person got and all a series says under About, its first
 * pages included, with related titles last. The pages and related titles stand beside the rest where the window holds two
 * panes.
 */
@Composable
internal fun SingleTitleScreen(
    state: EntryViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    activity: EntryActivitySummary?,
    onActivityClicked: () -> Unit,
    sync: EntrySync,
    navigateUp: () -> Unit,
    mainAction: EntryMainAction?,
    onMainAction: (EntryMainAction) -> Unit,
    onStartOver: () -> Unit,
    onDownload: ((List<EntryChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    downloadFailureProvider: (chapterId: Long) -> String?,
    chapterWork: EntryChapterWorkUi,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onDuplicatesClicked: (() -> Unit)?,
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,
    onRefresh: () -> Unit,
    onSearch: (String) -> Unit,
    onSourceClicked: () -> Unit,
    onOtherNamesClicked: () -> Unit,
    onCoverClicked: () -> Unit,
    onArtClicked: () -> Unit,
    onShareClicked: (() -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditDisplayNameClicked: (() -> Unit)?,
    onEditNotesClicked: () -> Unit,
    onMergeWithClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onMarkAsReadClicked: ((List<EntryChapter>, markAsRead: Boolean) -> Unit)?,
    pages: SingleTitlePages?,
    relatedEntries: RelatedEntriesUi?,
) {
    val entry = state.entry
    val chapter = state.onlyChapter
    val lock = chapter?.let { entryChapterLock(it.chapter, state.lockTime) }
    val progress = chapter?.let { state.childProgressLabels[it.id] }
    val scrollState = rememberScrollState()
    var headerHeight by remember { mutableIntStateOf(0) }
    var titleCut by remember { mutableStateOf(false) }
    val shownPages = pages?.takeIf { it.hasContent }
    val shownRelated = relatedEntries?.takeIf { it.hasContent }
    val twoPanes = currentWindowLayout().usesTwoPanes && (shownPages != null || shownRelated != null)

    Scaffold(
        frame = if (twoPanes) ScreenFrame.ListDetail else ScreenFrame.Rows,
        topBar = {
            val titleScrolledAway by remember { derivedStateOf { scrollState.value > headerHeight } }
            val scrolled by remember { derivedStateOf { scrollState.value > 0 } }
            val titleAlpha by animateFloatAsState(
                if (titleScrolledAway) 1f else 0f,
                KatariTheme.motion.fade(),
                label = "Top Bar Title",
            )
            val backgroundAlpha by animateFloatAsState(
                if (scrolled) 1f else 0f,
                KatariTheme.motion.fade(),
                label = "Top Bar Background",
            )
            EntryToolbar(
                title = entry.displayTitle,
                navigateUp = navigateUp,
                onClickShare = onShareClicked,
                onClickDownload = null,
                bookmarkedDownloadsSupported = false,
                downloadElsewhere = null,
                onClickEditCategory = onEditCategoryClicked,
                onClickEditDisplayName = onEditDisplayNameClicked,
                onClickManageMerge = null,
                onClickRefresh = onRefresh,
                onClickMigrate = onMigrateClicked,
                onClickEditNotes = onEditNotesClicked,
                localTitle = sync.localTitle,
                entryType = entry.type,
                onClickMergeWith = onMergeWithClicked,
                isRead = chapter?.chapter?.read == true,
                onMarkRead = if (chapter != null && onMarkAsReadClicked != null) {
                    { read -> onMarkAsReadClicked(listOf(chapter.chapter), read) }
                } else {
                    null
                },
                titleAlphaProvider = { titleAlpha },
                backgroundAlphaProvider = { backgroundAlpha },
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            SingleTitleActions(
                entry = entry,
                chapter = chapter,
                progress = progress,
                action = mainAction,
                onAction = onMainAction,
                handOffNote = sync.handOffNoteFor(mainAction),
                loading = state.chapters.isEmpty() && state.isRefreshingData,
                expanded = scrollState.isAtRestOrScrollingBack(),
                onDownload = onDownload.takeIf { lock == null },
                downloadProgressProvider = downloadProgressProvider,
                downloadFailureProvider = downloadFailureProvider,
                chapterWork = chapterWork,
            )
        },
    ) { contentPadding ->
        val title = @Composable {
            SingleTitleColumn(scrollState, contentPadding.calculateBottomPadding()) { bleed ->
                SingleTitleHeader(
                    entry = entry,
                    chapter = chapter?.chapter,
                    note = chapter?.let { only ->
                        only.chapter.note ?: entryChapterPlace(only) { downloadProgressProvider(only.id) }
                    },
                    lock = lock,
                    progress = progress,
                    finishedAt = activity?.lastCompletionAtEpochMillis,
                    sourceName = state.sourceName,
                    isSourceMissing = state.isSourceMissing,
                    contentRating = state.contentRating,
                    topPadding = contentPadding.calculateTopPadding(),
                    bleed = bleed,
                    onCoverClicked = onCoverClicked,
                    onArtClicked = onArtClicked,
                    onSourceClicked = onSourceClicked,
                    onOtherNamesClicked = onOtherNamesClicked,
                    onSearch = onSearch,
                    onTitleCut = { titleCut = it },
                    onStartOver = onStartOver,
                    modifier = Modifier.onSizeChanged { headerHeight = it.height },
                )
                sync.question?.let { EntryQuestionBanner(it, sync.onChooseQuestion) }
                EntryActionRow(
                    favorite = entry.favorite,
                    mergedEntryTitle = null,
                    updatesLabel = null,
                    onAddToLibraryClicked = onAddToLibraryClicked,
                    onMergeWithClicked = null,
                    onWebViewClicked = onWebViewClicked,
                    onWebViewLongClicked = onWebViewLongClicked,
                    onDuplicatesClicked = onDuplicatesClicked,
                    onUpdatesClicked = null,
                    onEditCategory = onEditCategoryClicked,
                )
                EntryAbout(
                    entry = entry,
                    titleCut = titleCut,
                    activity = activity,
                    onSearch = onTagSearch,
                    onCopy = onCopyTagToClipboard,
                    onEditNotes = onEditNotesClicked,
                    // They stand on the page itself
                    onRelatedEntriesClicked = null,
                    onActivityClicked = onActivityClicked,
                    preview = shownPages?.takeIf { !twoPanes }?.let { { SingleTitlePagesStrip(it) } },
                )
                if (!twoPanes) shownRelated?.let { SingleTitleRelatedShelves(it) }
            }
        }
        LoadSingleTitlePages(pages, locked = lock != null)

        PullRefresh(
            refreshing = state.isRefreshingData,
            onRefresh = onRefresh,
            enabled = true,
            indicatorPadding = PaddingValues(top = contentPadding.calculateTopPadding()),
        ) {
            if (twoPanes) {
                TwoPanes(
                    start = { title() },
                    end = { SingleTitleSidePane(shownPages, shownRelated, contentPadding) },
                )
            } else {
                title()
            }
        }
    }
}

/** The page's column; [content] gets how far artwork in it can bleed out to the window's edges. */
@Composable
private fun SingleTitleColumn(
    scrollState: ScrollState,
    bottomPadding: Dp,
    content: @Composable (bleed: PaddingValues) -> Unit,
) {
    FramedScrollColumn(
        modifier = Modifier.fillMaxHeight(),
        state = scrollState,
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        val bleed = columnInset
        Column { content(bleed) }
    }
}

private fun ScrollState.isAtRestOrScrollingBack(): Boolean =
    lastScrolledBackward || !canScrollForward || !canScrollBackward
