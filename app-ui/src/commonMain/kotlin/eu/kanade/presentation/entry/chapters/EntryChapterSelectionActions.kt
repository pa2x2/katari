package eu.kanade.presentation.entry.chapters

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastMap
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.selection.ItemAction
import app.katari.presentation.kit.selection.SelectionActions
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.entry.chapterwork.ChapterWorkAction
import eu.kanade.presentation.entry.chapterwork.EntryChapterWorkUi
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.chapterSelectionActions
import eu.kanade.presentation.entry.entryChaptersElsewhere
import eu.kanade.presentation.entry.selectionEntryTypePresentation
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import eu.kanade.tachiyomi.ui.entry.entrySelectionActionLabels
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The actions on the selected chapters, for their bar and for the chapter rows' right-click menus. */
@Composable
internal fun entryChapterSelectionActions(
    selected: List<EntryChapterList.Item>,
    childProgressLabels: Map<Long, EntryChildProgressLabel>,
    onMultiBookmarkClicked: ((List<EntryChapter>, bookmarked: Boolean) -> Unit)?,
    onMultiMarkAsReadClicked: ((List<EntryChapter>, markAsRead: Boolean) -> Unit)?,
    onMarkPreviousAsReadClicked: ((EntryChapter) -> Unit)?,
    onDownloadChapter: ((List<EntryChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    chapterWork: EntryChapterWorkUi,
    onMultiDeleteClicked: (List<EntryChapterList.Item>) -> Unit,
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
            onMultiDeleteClicked(selected.toList())
        }.takeIf {
            selected.fastAny { it.downloadState == EntryDownloadState.DOWNLOADED }
        },
        deletesSeveral = selected.size > 1,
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
