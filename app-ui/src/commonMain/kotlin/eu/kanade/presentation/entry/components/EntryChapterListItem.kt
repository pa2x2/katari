package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.BookmarkAdd
import app.katari.icons.materialsymbols.rounded.BookmarkRemove
import app.katari.icons.materialsymbols.rounded.Check
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.FileDownloadOff
import app.katari.icons.materialsymbols.rounded.RemoveDone
import app.katari.presentation.kit.list.ChapterCopies
import app.katari.presentation.kit.list.ChapterLock
import app.katari.presentation.kit.list.ChapterRow
import app.katari.presentation.kit.list.SwipeAction
import app.katari.presentation.kit.list.SwipeActionsRow
import app.katari.presentation.kit.selection.ItemAction
import app.katari.presentation.kit.selection.selectableItem
import app.katari.presentation.kit.surface.pulsingHighlight
import app.katari.sync.ui.download.DownloadElsewhereRequest
import eu.kanade.presentation.entry.EntryTypePresentation
import eu.kanade.presentation.entry.chapterStateLabels
import eu.kanade.presentation.entry.chapterwork.ChapterRowWork
import eu.kanade.presentation.entry.chapterwork.chapterWorkMarks
import eu.kanade.presentation.entry.entryTypePresentation
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun EntryChapterListItem(
    title: String,
    number: String?,
    date: String?,
    readProgress: String?,
    scanlator: String?,
    /** Null while the list is in one language. */
    language: String?,
    kind: String?,
    summary: String?,
    preview: (@Composable (Modifier) -> Unit)?,
    previewAspectRatio: Float?,
    previewSlotAspectRatio: Float?,
    onPreviewClick: (() -> Unit)?,
    read: Boolean,
    duration: String?,
    bookmark: Boolean,
    selected: Boolean,
    downloadIndicatorEnabled: Boolean,
    downloadStateProvider: () -> EntryDownloadState,
    downloadProgressProvider: () -> Int,
    downloadFailureProvider: () -> String?,
    modifier: Modifier = Modifier,
    presentation: EntryTypePresentation = null.entryTypePresentation(),
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
    onToggleSelection: () -> Unit,
    onSelectRange: () -> Unit,
    onOpen: (() -> Unit)?,
    onDownloadClick: ((ChapterDownloadAction) -> Unit)?,
    onChapterSwipe: (LibraryPreferences.ChapterSwipeAction) -> Unit,
    highlightTrigger: Int? = null,
    workProvider: () -> List<ChapterRowWork> = { emptyList() },
    downloadElsewhere: DownloadElsewhereRequest? = null,
    origin: String? = null,
    copies: ChapterCopies? = null,
    depth: Int = 0,
    hasMusic: Boolean = false,
    /** Null for a chapter that can be read; a locked one can't be downloaded, so it has no download swipe. */
    lock: ChapterLock? = null,
    note: String? = null,
) {
    val start = swipeAction(
        action = chapterSwipeStartAction,
        read = read,
        bookmark = bookmark,
        downloadState = downloadStateProvider(),
        presentation = presentation,
        onSwipe = { onChapterSwipe(chapterSwipeStartAction) },
    ).takeUnless { lock != null && chapterSwipeStartAction == LibraryPreferences.ChapterSwipeAction.Download }
    val end = swipeAction(
        action = chapterSwipeEndAction,
        read = read,
        bookmark = bookmark,
        downloadState = downloadStateProvider(),
        presentation = presentation,
        onSwipe = { onChapterSwipe(chapterSwipeEndAction) },
    ).takeUnless { lock != null && chapterSwipeEndAction == LibraryPreferences.ChapterSwipeAction.Download }

    val work = workProvider()
    SwipeActionsRow(start = start, end = end) {
        ChapterRow(
            title = title,
            read = read,
            bookmark = bookmark,
            onClick = onClick,
            modifier = modifier
                .selectableItem(
                    selected = selected,
                    onToggle = onToggleSelection,
                    onSelectRange = onSelectRange,
                    onOpen = onOpen,
                    actions = listOfNotNull(start, end).map { ItemAction(it.label, it.icon, it.onSwipe) },
                )
                .pulsingHighlight(
                    trigger = highlightTrigger,
                    visible = !selected,
                    iterations = 2,
                    highlightDurationMillis = 1_400L,
                ),
            number = number,
            date = date,
            duration = duration,
            progress = readProgress,
            scanlator = scanlator,
            language = language,
            kind = kind,
            summary = summary,
            preview = preview,
            previewAspectRatio = previewAspectRatio,
            previewSlotAspectRatio = previewSlotAspectRatio,
            onPreviewClick = onPreviewClick,
            stateLabels = presentation.chapterStateLabels(),
            selected = selected,
            depth = depth,
            origin = origin,
            copies = copies,
            onLongClick = onLongClick,
            workMarks = chapterWorkMarks(work, enabled = downloadIndicatorEnabled),
            hasMusic = hasMusic,
            lock = lock,
            note = note,
            trailing = {
                EntryChapterDownloadIndicator(
                    enabled = downloadIndicatorEnabled,
                    downloadStateProvider = downloadStateProvider,
                    downloadProgressProvider = downloadProgressProvider,
                    downloadFailureProvider = downloadFailureProvider,
                    onClick = onDownloadClick,
                    work = work,
                    downloadElsewhere = downloadElsewhere,
                )
            },
        )
    }
}

@Composable
private fun swipeAction(
    action: LibraryPreferences.ChapterSwipeAction,
    read: Boolean,
    bookmark: Boolean,
    downloadState: EntryDownloadState,
    presentation: EntryTypePresentation,
    onSwipe: () -> Unit,
): SwipeAction? {
    return when (action) {
        LibraryPreferences.ChapterSwipeAction.ToggleRead -> SwipeAction(
            label = stringResource(if (read) presentation.markAsUnconsumedLabel else presentation.markAsConsumedLabel),
            icon = if (!read) MaterialSymbols.Rounded.Check else MaterialSymbols.Rounded.RemoveDone,
            isUndo = read,
            onSwipe = onSwipe,
        )
        LibraryPreferences.ChapterSwipeAction.ToggleBookmark -> SwipeAction(
            label = stringResource(
                if (bookmark) presentation.removeBookmarkChildLabel else presentation.bookmarkChildLabel,
            ),
            icon = if (!bookmark) MaterialSymbols.Rounded.BookmarkAdd else MaterialSymbols.Rounded.BookmarkRemove,
            isUndo = bookmark,
            onSwipe = onSwipe,
        )
        LibraryPreferences.ChapterSwipeAction.Download -> SwipeAction(
            label = stringResource(
                when (downloadState) {
                    EntryDownloadState.NOT_DOWNLOADED, EntryDownloadState.ERROR, EntryDownloadState.DAMAGED ->
                        MR.strings.action_download
                    EntryDownloadState.QUEUE, EntryDownloadState.DOWNLOADING -> MR.strings.action_cancel_download
                    EntryDownloadState.DOWNLOADED -> MR.strings.action_delete
                    EntryDownloadState.KEPT -> return null
                },
            ),
            icon = when (downloadState) {
                EntryDownloadState.NOT_DOWNLOADED, EntryDownloadState.ERROR, EntryDownloadState.DAMAGED ->
                    MaterialSymbols.Rounded.Download
                EntryDownloadState.QUEUE, EntryDownloadState.DOWNLOADING -> MaterialSymbols.Rounded.FileDownloadOff
                EntryDownloadState.DOWNLOADED -> MaterialSymbols.Rounded.Delete
                EntryDownloadState.KEPT -> return null
            },
            onSwipe = onSwipe,
        )
        LibraryPreferences.ChapterSwipeAction.Disabled -> null
    }
}
