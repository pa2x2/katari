package eu.kanade.presentation.updates

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.KeyboardArrowDown
import app.katari.icons.materialsymbols.rounded.KeyboardArrowUp
import app.katari.presentation.kit.button.DownloadedShare
import app.katari.presentation.kit.content.InlineIcon
import app.katari.presentation.kit.list.ChapterMarks
import app.katari.presentation.kit.list.ChapterState
import app.katari.presentation.kit.list.DetailLine
import app.katari.presentation.kit.selection.selectableItem
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.entry.InlineEntryTypeIndicator
import eu.kanade.presentation.entry.chapterStateLabels
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.EntryChapterDownloadIndicator
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.ui.updates.UpdatesItem
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * One row for an entry's updates of one day. Tapping it shows or hides them, which the chevron after the count tells;
 * selecting it, or downloading from it, acts on all of them.
 */
@Composable
internal fun UpdatesGroupUiItem(
    group: UpdatesUiModel.Group<UpdatesItem>,
    selectionMode: Boolean,
    onToggleExpanded: () -> Unit,
    onGroupSelected: (List<UpdatesItem>, Boolean) -> Unit,
    onClickCover: (UpdatesItem) -> Unit,
    onDownloadChapter: (List<UpdatesItem>, ChapterDownloadAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = group.items
    val first = items.first()
    val entryType = first.update.entryType
    val selected = items.all { it.selected }
    UpdatesBaseUiItem(
        title = first.visibleEntryTitle,
        // A merged entry's group can span members; name one only when all the updates belong to it.
        memberTitle = items.map { it.memberTitle }.distinct().singleOrNull(),
        coverData = first.visibleCoverData,
        selected = selected,
        read = items.all { it.update.consumed },
        onClick = {
            if (selectionMode) onGroupSelected(items, !selected) else onToggleExpanded()
        },
        onLongClick = { onGroupSelected(items, !selected) },
        // The row selects all its updates at once, so it has no range of its own for Shift+click
        modifier = modifier.selectableItem(
            selected = selected,
            onToggle = { onGroupSelected(items, !selected) },
            onSelectRange = null,
            onOpen = null,
        ),
        onClickCover = { onClickCover(first) }.takeIf { !selectionMode },
        subtitle = { tone ->
            val state = ChapterState(
                read = items.all { it.update.consumed },
                // One update not opened yet keeps the group new
                started = items.none { !it.update.consumed && !it.update.started },
                bookmark = false,
                labels = entryType.entryTypePresentation().chapterStateLabels(),
            )
            DetailLine(
                text = pluralStringResource(
                    entryType.entryTypePresentation().childCountPlural,
                    items.size,
                    items.size.toString(),
                ),
                tone = tone,
                state = state,
                leading = {
                    entryType.InlineEntryTypeIndicator()
                    ChapterMarks(state, role = TextRole.Supporting)
                },
                trailing = {
                    InlineIcon(
                        imageVector = if (group.expanded) {
                            MaterialSymbols.Rounded.KeyboardArrowUp
                        } else {
                            MaterialSymbols.Rounded.KeyboardArrowDown
                        },
                        contentDescription = stringResource(
                            if (group.expanded) MR.strings.action_collapse else MR.strings.action_expand,
                        ),
                        role = TextRole.Supporting,
                        tone = tone,
                    )
                },
            )
        },
        trailing = if (
            !selectionMode && items.all { it.downloadAvailable } &&
            items.any { it.downloadStateProvider() != EntryDownloadState.KEPT }
        ) {
            {
                val differentReasons = stringResource(MR.strings.download_failed_for_different_reasons)
                EntryChapterDownloadIndicator(
                    enabled = true,
                    modifier = Modifier.padding(start = KatariTheme.spacing.xs),
                    downloadStateProvider = { items.groupDownloadState() },
                    downloadProgressProvider = { items.groupDownloadProgress() },
                    downloadedShareProvider = {
                        val states = items.map { it.downloadStateProvider() }
                        DownloadedShare(
                            downloaded = states.count(EntryDownloadState::isOnDevice),
                            total = items.size,
                            failed = states.count { it == EntryDownloadState.ERROR },
                        )
                    },
                    downloadFailureProvider = {
                        val reasons = items.mapNotNull { it.downloadFailureProvider() }.distinct()
                        if (reasons.size > 1) differentReasons else reasons.singleOrNull()
                    },
                    onClick = { action ->
                        val targets = when (action) {
                            ChapterDownloadAction.START -> items.filter {
                                val state = it.downloadStateProvider()
                                state.canDownload && state != EntryDownloadState.ERROR
                            }
                            ChapterDownloadAction.RETRY -> items.filter {
                                it.downloadStateProvider() == EntryDownloadState.ERROR
                            }
                            ChapterDownloadAction.START_NOW -> items.filter {
                                !it.downloadStateProvider().isOnDevice
                            }
                            ChapterDownloadAction.DELETE -> items.filter {
                                it.downloadStateProvider().canDelete
                            }
                            ChapterDownloadAction.CANCEL -> items
                        }
                        onDownloadChapter(targets, action)
                    },
                    downloadElsewhere = updatesDownloadElsewhere(items),
                )
            }
        } else {
            null
        },
    )
}

/** Downloaded once all are; otherwise in progress while any is, so the group's downloads can be followed or cancelled. */
private fun List<UpdatesItem>.groupDownloadState(): EntryDownloadState {
    val states = map { it.downloadStateProvider() }
    return when {
        states.all(EntryDownloadState::isOnDevice) -> EntryDownloadState.DOWNLOADED
        EntryDownloadState.DOWNLOADING in states -> EntryDownloadState.DOWNLOADING
        EntryDownloadState.QUEUE in states -> EntryDownloadState.QUEUE
        EntryDownloadState.ERROR in states -> EntryDownloadState.ERROR
        else -> EntryDownloadState.NOT_DOWNLOADED
    }
}

/** The progress of the group's chapters being downloaded, 0–100 each, so the one under way fills its own piece. */
private fun List<UpdatesItem>.groupDownloadProgress(): Int = sumOf { item ->
    if (item.downloadStateProvider() == EntryDownloadState.DOWNLOADING) item.downloadProgressProvider() else 0
}
