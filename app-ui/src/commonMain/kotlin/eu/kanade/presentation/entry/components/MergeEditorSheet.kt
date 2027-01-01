package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.ui.cover.EntryCover
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.CallMerge
import app.katari.icons.materialsymbols.automirroredrounded.OpenInNew
import app.katari.icons.materialsymbols.automirroredrounded.Undo
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.Lock
import app.katari.icons.materialsymbols.rounded.LockOpen
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.layout.RowListScope
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.list.InfoRow
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.ReorderMenuItems
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.ReorderableRowGroupItem
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.RowGroupSubheader
import app.katari.presentation.kit.list.SelectRow
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.dragsWithMouse
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.menu.OverflowMenu
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.sheet.SheetSummaryList
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.components.GuideButton
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.ui.entry.merge.MergeEdit
import eu.kanade.tachiyomi.ui.entry.merge.MergeEditNotice
import eu.kanade.tachiyomi.ui.entry.merge.MergeEditTitle
import eu.kanade.tachiyomi.ui.entry.merge.MergeLeaving
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Edits a merge before it is saved, as the Merge and Manage merge sheets: the merged entry it makes on a card, where
 * its main title is picked, above its titles in the order the chapter list shows them, moved by dragging, the keyboard
 * or their ⋮ menu. A title leaves by its remove button, and the library with it by the checkbox that then shows under
 * it. A large window's sheet shows the merged chapter list beside the titles as it will be.
 *
 * Every change comes back through [onEditChange]. Once the edit differs from the merge it opened, the sheet no longer
 * closes by a swipe, a tap outside or back, and those and Cancel ask before dropping the changes. [confirmLabel] names
 * saving, which reads Unmerge when only the main title would be left. An edit that couldn't be saved says why above its
 * titles ([MergeEdit.notice]). [onUnmerge] adds Unmerge at the start of the buttons.
 *
 * In a merged entry's merge, the members its source supplies are locked: they show a lock in place of the grip and have
 * no menu, and nothing can be moved above the locked main title. The titles another merge holds are listed greyed in a
 * card of their own, each naming its merged entry; their ⋮ menu moves one here on save, or with [onOpenHolder] opens
 * its merged entry.
 */
@Composable
fun MergeEditorSheet(
    title: String,
    confirmLabel: String,
    edit: MergeEdit,
    onEditChange: (MergeEdit) -> Unit,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    onUnmerge: (() -> Unit)? = null,
    onOpenTitle: ((Long) -> Unit)? = null,
    onOpenHolder: ((Long) -> Unit)? = null,
) {
    var askingToDiscard by rememberSaveable { mutableStateOf(false) }
    val vocabulary = edit.main.entry.entry.type.entryTypePresentation().merge
    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(listState, PaddingValues()) { from, to ->
        val fromIndex = edit.titles.indexOfFirst { it.id == from.key }
        val toIndex = edit.titles.indexOfFirst { it.id == to.key }
        if (fromIndex == -1 || toIndex == -1) return@rememberReorderableLazyListState
        onEditChange(edit.moved(fromIndex, toIndex))
    }
    val close = { if (edit.edited) askingToDiscard = true else onDismissRequest() }

    Sheet(
        onDismissRequest = onDismissRequest,
        frame = ScreenFrame.Wide,
        modifier = modifier,
        enableImplicitDismiss = !edit.edited,
        onBlockedDismiss = { askingToDiscard = true },
    ) {
        Column {
            SheetHeader(title = title, actions = { GuideButton(page = "merged-entries/") })
            edit.notice?.let { NoticeCard(it.message(edit, confirmLabel), NoticeTone.Warning) }
            // Above the list and the summary both, so the two start level beside each other
            RowGroupNote(
                stringResource(
                    when (edit.kind) {
                        MergeKind.PARTS -> vocabulary.partsExplanation
                        MergeKind.VERSIONS -> vocabulary.versionsExplanation
                    },
                ),
            )
            SheetSummaryList(
                modifier = Modifier.weight(1f, fill = false),
                state = listState,
                summary = { mergedEntryCard(edit, onEditChange) },
                preview = { chapterListPreview(edit) },
                list = {
                    val mainListed = edit.titles.any { it.id == edit.mainId }
                    edit.titles.forEachIndexed { index, mergeTitle ->
                        item(key = mergeTitle.id) {
                            val reorder = edit.movableRange(mergeTitle.id)?.let {
                                ReorderPosition(index - it.first, it.last - it.first + 1) { to ->
                                    onEditChange(edit.moved(index, to + it.first))
                                }
                            }
                            ReorderableRowGroupItem(
                                state = reorderableState,
                                key = mergeTitle.id,
                                position = RowGroupPosition.of(index, edit.titles.size),
                                reorder = reorder,
                                enabled = reorder != null,
                                selected = mergeTitle.id == edit.mainId,
                                inSelectedCard = mainListed,
                            ) {
                                MergeEditorRow(
                                    edit = edit,
                                    mergeTitle = mergeTitle,
                                    position = reorder,
                                    onEditChange = onEditChange,
                                    onOpenTitle = onOpenTitle,
                                )
                            }
                        }
                    }
                    takenTitles(edit, onEditChange, onOpenHolder)
                },
            )
            val notes = listOfNotNull(
                stringResource(MR.strings.merge_editor_too_few).takeIf { edit.tooFewToMerge },
                edit.leavingMergeCount.takeIf { it > 0 }?.let {
                    pluralStringResource(MR.plurals.merge_editor_leaving, it, it)
                },
                edit.leavingLibraryCount.takeIf { it > 0 }?.let {
                    pluralStringResource(MR.plurals.merge_editor_leaving_library, it, it)
                },
            )
            if (notes.isNotEmpty()) InfoRow(text = notes.joinToString("\n"))
            SheetActions(
                confirm = DialogAction(
                    if (edit.unmerges) stringResource(MR.strings.action_unmerge) else confirmLabel,
                    onConfirm,
                    enabled = edit.canConfirm,
                ),
                dismiss = DialogAction(stringResource(MR.strings.action_cancel), close),
                neutral = onUnmerge
                    ?.takeUnless { edit.unmerges }
                    ?.let { DialogAction(stringResource(MR.strings.action_unmerge), it) },
            )
        }
    }
    if (askingToDiscard) {
        ConfirmDialog(
            title = stringResource(MR.strings.merge_editor_discard_title),
            text = null,
            confirmLabel = stringResource(MR.strings.action_discard),
            dismissLabel = stringResource(MR.strings.action_keep_editing),
            destructive = true,
            onConfirm = {
                askingToDiscard = false
                onDismissRequest()
            },
            onDismissRequest = { askingToDiscard = false },
        )
    }
}

@Composable
private fun MergeEditNotice.message(edit: MergeEdit, confirmLabel: String): String = when (this) {
    MergeEditNotice.NOT_SAVED -> stringResource(MR.strings.merge_editor_not_saved)
    // A merge that exists already starts over from what it is now, so there is nothing to save until it is edited
    MergeEditNotice.TITLES_CHANGED -> stringResource(
        if (edit.titles.all { it.inMerge }) {
            MR.strings.merge_editor_changed_start_over
        } else {
            MR.strings.merge_editor_changed_check
        },
        confirmLabel,
    )
}

/** The merged entry the edit makes: its cover and name, which title they come from, and the pick of that title. */
private fun RowListScope.mergedEntryCard(edit: MergeEdit, onEditChange: (MergeEdit) -> Unit) {
    item(key = "main-card") {
        RowGroupItem(position = RowGroupPosition.First) {
            CoverRow(
                cover = {
                    EntryCover.Book(
                        modifier = Modifier.fillMaxSize(),
                        data = edit.main.entry.coverData,
                        title = edit.name,
                        frame = CoverFrame.Thumbnail,
                    )
                },
            ) {
                Text(text = edit.name, role = TextRole.ItemTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    text = stringResource(MR.strings.merge_editor_main_source, edit.main.entry.entry.title),
                    role = TextRole.Supporting,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    item(key = "main-pick") {
        RowGroupItem(position = RowGroupPosition.Last) {
            SelectRow(
                label = stringResource(MR.strings.merge_editor_main_title),
                options = edit.titles.map { joinToLine(it.entry.entry.title, it.entry.subtitle) },
                selectedIndex = edit.titles.indexOfFirst { it.id == edit.mainId },
                onSelect = { index -> onEditChange(edit.withMain(edit.titles[index].id)) },
                enabled = !edit.mainLocked,
            )
        }
    }
    if (edit.keepsUnderNewMain) {
        item(key = "main-keeps") {
            InfoRow(text = stringResource(edit.main.entry.entry.type.entryTypePresentation().merge.mainKeepsLabel))
        }
    }
}

/**
 * The merged chapter list as the edit leaves it: each staying title's header and its first chapters, in order. A merge
 * of versions lists each chapter once rather than title by title, so it shows none.
 */
private fun RowListScope.chapterListPreview(edit: MergeEdit) {
    if (edit.kind == MergeKind.VERSIONS) return
    val staying = edit.titles.filter { it.leaving == null }
    if (staying.none { it.previewChapters.isNotEmpty() }) return
    item(key = "preview-header") {
        RowGroupHeader(stringResource(edit.main.entry.entry.type.entryTypePresentation().merge.listTitle))
    }
    staying.forEachIndexed { index, mergeTitle ->
        item(key = "preview-${mergeTitle.id}") {
            RowGroupItem(position = RowGroupPosition.of(index, staying.size)) {
                Column {
                    RowGroupSubheader(mergeTitle.entry.entry.title)
                    mergeTitle.previewChapters.forEach { chapter -> SettingsRow(title = chapter) }
                }
            }
        }
    }
}

private fun RowListScope.takenTitles(
    edit: MergeEdit,
    onEditChange: (MergeEdit) -> Unit,
    onOpenHolder: ((Long) -> Unit)?,
) {
    val takenEntries = edit.lock?.takenEntries.orEmpty()
    if (takenEntries.isNotEmpty()) {
        item(key = "taken-gap") { RowGroupGap() }
        takenEntries.forEachIndexed { index, taken ->
            item(key = "taken-${taken.entry.id}") {
                RowGroupItem(position = RowGroupPosition.of(index, takenEntries.size)) {
                    TakenEntryRow(
                        taken = taken,
                        movingHere = taken.entry.id in edit.movingHereIds,
                        onToggleMoveHere = { onEditChange(edit.withMovingHereToggled(it)) },
                        onOpenHolder = onOpenHolder,
                    )
                }
            }
        }
    }
    val lock = edit.lock ?: return
    item(key = "lock-note") {
        RowGroupNote(stringResource(MR.strings.merge_editor_locked_note, lock.sourceName), showIcon = true)
    }
}

@Composable
private fun ReorderableCollectionItemScope.MergeEditorRow(
    edit: MergeEdit,
    mergeTitle: MergeEditTitle,
    position: ReorderPosition?,
    onEditChange: (MergeEdit) -> Unit,
    onOpenTitle: ((Long) -> Unit)?,
) {
    val isMain = mergeTitle.id == edit.mainId
    val leaving = mergeTitle.leaving
    val open = onOpenTitle?.takeUnless { isMain }?.let { { it(mergeTitle.id) } }
    val hasMenu = open != null || position != null
    val removeIcon = if (leaving == null) MaterialSymbols.Rounded.Close else MaterialSymbols.AutoMirroredRounded.Undo
    val removeLabel = if (leaving == null) MR.strings.merge_editor_remove else MR.strings.merge_editor_keep
    val badge = when {
        isMain -> MR.strings.label_target
        !mergeTitle.inMerge && edit.exists -> MR.strings.label_new
        else -> null
    }
    // A right-click on the row opens what its ⋮ menu holds
    ContextMenuBox(menu = { _ -> MergeEditorRowMenuItems(open, position) }, enabled = hasMenu) {
        Column {
            CoverRow(
                modifier = Modifier.dragsWithMouse(this@MergeEditorRow, enabled = position != null),
                cover = {
                    EntryCover.Book(
                        modifier = Modifier.fillMaxSize(),
                        data = mergeTitle.entry.coverData,
                        title = mergeTitle.entry.title,
                        frame = CoverFrame.Thumbnail,
                    )
                },
                leading = {
                    if (mergeTitle.locked) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Lock,
                            contentDescription = stringResource(MR.strings.merge_editor_locked),
                            tone = ContentTone.Secondary,
                        )
                    } else {
                        ReorderHandle(Modifier.draggableHandle(enabled = position != null))
                    }
                },
                trailing = if (mergeTitle.locked) {
                    null
                } else {
                    {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (mergeTitle.removable && !isMain) {
                                IconButton(
                                    icon = removeIcon,
                                    contentDescription = stringResource(removeLabel),
                                    onClick = { onEditChange(edit.withLeavingToggled(mergeTitle.id)) },
                                )
                            }
                            if (hasMenu) OverflowMenu { _ -> MergeEditorRowMenuItems(open, position) }
                        }
                    }
                },
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = mergeTitle.entry.entry.title,
                        modifier = Modifier.weight(1f, fill = false),
                        role = TextRole.ItemTitle,
                        tone = if (leaving != null) ContentTone.Secondary else ContentTone.Inherit,
                        // Beside a badge a title keeps to one line, so the row's buttons stay at its end
                        maxLines = if (badge != null) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    when (badge) {
                        MR.strings.label_target -> Badge(text = stringResource(badge), tone = BadgeTone.Primary)
                        null -> Unit
                        else -> Badge(text = stringResource(badge))
                    }
                }
                when (leaving) {
                    MergeLeaving.Merge -> MarkedLine(stringResource(MR.strings.merge_editor_marked_remove))
                    MergeLeaving.Library -> MarkedLine(stringResource(MR.strings.merge_editor_marked_library_remove))
                    null -> TitleDetails(edit, mergeTitle)
                }
            }
            if (leaving != null && mergeTitle.removableFromLibrary) {
                CheckRow(
                    title = stringResource(MR.strings.merge_editor_remove_from_library),
                    checked = leaving == MergeLeaving.Library,
                    onCheckedChange = { onEditChange(edit.withLeavingLibrary(mergeTitle.id, it)) },
                )
            }
        }
    }
}

/** The line under a staying title: where reading starts, its source and how many chapters it has. */
@Composable
private fun TitleDetails(edit: MergeEdit, mergeTitle: MergeEditTitle) {
    val presentation = mergeTitle.entry.entry.type.entryTypePresentation()
    val details = listOfNotNull(
        mergeTitle.entry.subtitle,
        mergeTitle.chapterCount?.let { pluralStringResource(presentation.childCountPlural, it, it) },
    ).joinToLine()
    Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
        if (mergeTitle.id == edit.readFirstId) {
            Text(
                text = stringResource(presentation.merge.firstTitleLabel),
                role = TextRole.Supporting,
                tone = ContentTone.Primary,
                maxLines = 1,
            )
        }
        Text(text = details, role = TextRole.Supporting, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MarkedLine(text: String) {
    Text(text = text, role = TextRole.Supporting, tone = ContentTone.Error)
}

@Composable
private fun MergeEditorRowMenuItems(open: (() -> Unit)?, position: ReorderPosition?) {
    if (open != null) {
        DropdownMenuItem(
            label = stringResource(MR.strings.action_open_on_its_own),
            onClick = open,
            icon = MaterialSymbols.AutoMirroredRounded.OpenInNew,
        )
    }
    if (position != null) {
        if (open != null) DropdownMenuDivider()
        ReorderMenuItems(position)
    }
}

@Composable
private fun TakenEntryRow(
    taken: MergeEditorTakenEntry,
    movingHere: Boolean,
    onToggleMoveHere: (Long) -> Unit,
    onOpenHolder: ((Long) -> Unit)?,
) {
    val entry = taken.entry
    val tone = if (movingHere) ContentTone.Inherit else ContentTone.Secondary
    CoverRow(
        cover = {
            EntryCover.Book(
                data = entry.coverData,
                title = entry.title,
                modifier = Modifier.fillMaxSize(),
                frame = CoverFrame.Thumbnail,
            )
        },
        leading = {
            Icon(imageVector = MaterialSymbols.Rounded.LockOpen, contentDescription = null, tone = tone)
        },
        trailing = {
            OverflowMenu { _ ->
                DropdownMenuItem(
                    label = stringResource(
                        if (movingHere) MR.strings.action_keep_there else MR.strings.action_move_here,
                    ),
                    onClick = { onToggleMoveHere(entry.id) },
                    icon = if (movingHere) {
                        MaterialSymbols.AutoMirroredRounded.Undo
                    } else {
                        MaterialSymbols.AutoMirroredRounded.CallMerge
                    },
                )
                if (onOpenHolder != null) {
                    DropdownMenuItem(
                        label = stringResource(MR.strings.action_open_named, taken.holderTitle),
                        onClick = { onOpenHolder(taken.holderId) },
                        icon = MaterialSymbols.AutoMirroredRounded.OpenInNew,
                    )
                }
            }
        },
    ) {
        Text(
            text = entry.title,
            role = TextRole.ItemTitle,
            tone = tone,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = when {
                !movingHere -> stringResource(MR.strings.in_entry, taken.holderTitle)
                taken.holderDissolves -> stringResource(MR.strings.merge_editor_moving_here_last, taken.holderTitle)
                else -> stringResource(MR.strings.merge_editor_moving_here, taken.holderTitle)
            },
            role = TextRole.Supporting,
            tone = if (movingHere) ContentTone.Primary else ContentTone.Secondary,
        )
    }
}
