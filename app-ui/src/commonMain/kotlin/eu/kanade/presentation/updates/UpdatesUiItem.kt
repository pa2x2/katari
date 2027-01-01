package eu.kanade.presentation.updates

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.viewer.chrome.ui.group.chapterGroupTitle
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.ChapterMarks
import app.katari.presentation.kit.list.ChapterState
import app.katari.presentation.kit.list.ChapterWorkMarks
import app.katari.presentation.kit.list.DetailLine
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.selection.selectableItem
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entry.InlineEntryTypeIndicator
import eu.kanade.presentation.entry.chapterStateLabels
import eu.kanade.presentation.entry.chapterwork.ChapterRowWork
import eu.kanade.presentation.entry.chapterwork.chapterWorkMarks
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.EntryChapterDownloadIndicator
import eu.kanade.presentation.entry.components.chapterPreview
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.entry.partialProgressLabel
import eu.kanade.tachiyomi.ui.updates.UpdatesItem
import tachiyomi.domain.updates.model.UpdateItem
import tachiyomi.i18n.text.joinToLine
import tachiyomi.i18n.text.setApart
import tachiyomi.presentation.core.i18n.stringResource

internal fun LazyListScope.unifiedUpdatesUiItems(
    uiModels: List<UpdatesUiModel<UpdatesItem>>,
    selectionMode: Boolean,
    onUpdateSelected: (UpdatesItem, Boolean, Boolean) -> Unit,
    onGroupSelected: (List<UpdatesItem>, Boolean) -> Unit,
    onToggleGroupExpanded: (String) -> Unit,
    onClickCover: (UpdatesItem) -> Unit,
    isOpenApplicable: (UpdatesItem) -> Boolean,
    onClickUpdate: (UpdatesItem) -> Unit,
    onDownloadChapter: (List<UpdatesItem>, ChapterDownloadAction) -> Unit,
    workOf: (UpdatesItem) -> List<ChapterRowWork>,
) {
    val positions = RowGroupPosition.ofRuns(uiModels) { it !is UpdatesUiModel.Header }
    // The group's row names the member only when all its updates come from one; otherwise each update names its own.
    val groupsSpanningMembers = uiModels
        .filterIsInstance<UpdatesUiModel.Group<UpdatesItem>>()
        .filter { group -> group.items.map { it.memberTitle }.distinct().size > 1 }
        .mapTo(mutableSetOf()) { it.key }
    itemsIndexed(
        items = uiModels,
        contentType = { _, model ->
            when (model) {
                is UpdatesUiModel.Header -> "header"
                is UpdatesUiModel.Item -> "item"
                is UpdatesUiModel.Group -> "group"
                is UpdatesUiModel.GroupMember -> "groupMember"
            }
        },
        key = { _, model ->
            when (model) {
                is UpdatesUiModel.Header -> "updatesHeader-${model.date}"
                is UpdatesUiModel.Item -> "updates-${model.item.update.key.type.name}-${model.item.update.key.id}"
                is UpdatesUiModel.Group -> "updatesGroup-${model.key}"
                is UpdatesUiModel.GroupMember ->
                    "updatesGroupMember-${model.item.update.key.type.name}-${model.item.update.key.id}"
            }
        },
    ) { index, model ->
        val position = positions[index] ?: RowGroupPosition.Alone
        when (model) {
            is UpdatesUiModel.Header -> {
                RowGroupHeader(
                    text = relativeDateText(model.date),
                    modifier = itemMotion(),
                )
            }
            is UpdatesUiModel.Item -> RowGroupItem(
                position = position,
                modifier = itemMotion(),
                done = model.item.update.consumed,
            ) {
                UnifiedUpdatesUiItem(
                    item = model.item,
                    selectionMode = selectionMode,
                    onUpdateSelected = onUpdateSelected,
                    onClickCover = onClickCover,
                    isOpenApplicable = isOpenApplicable,
                    onClickUpdate = onClickUpdate,
                    onDownloadChapter = onDownloadChapter,
                    workOf = workOf,
                )
            }
            is UpdatesUiModel.GroupMember -> RowGroupItem(
                position = position,
                modifier = itemMotion(),
                continuesAbove = true,
                done = model.item.update.consumed,
            ) {
                UnifiedUpdatesUiItem(
                    item = model.item,
                    selectionMode = selectionMode,
                    onUpdateSelected = onUpdateSelected,
                    onClickCover = onClickCover,
                    isOpenApplicable = isOpenApplicable,
                    onClickUpdate = onClickUpdate,
                    onDownloadChapter = onDownloadChapter,
                    workOf = workOf,
                    nested = true,
                    showMemberTitle = model.group in groupsSpanningMembers,
                )
            }
            is UpdatesUiModel.Group -> RowGroupItem(
                position = position,
                modifier = itemMotion(),
                done = model.items.all { it.update.consumed },
            ) {
                UpdatesGroupUiItem(
                    group = model,
                    selectionMode = selectionMode,
                    onToggleExpanded = { onToggleGroupExpanded(model.key) },
                    onGroupSelected = onGroupSelected,
                    onClickCover = onClickCover,
                    onDownloadChapter = onDownloadChapter,
                )
            }
        }
    }
}

@Composable
internal fun UnifiedUpdatesUiItem(
    item: UpdatesItem,
    selectionMode: Boolean,
    onUpdateSelected: (UpdatesItem, Boolean, Boolean) -> Unit,
    onClickCover: (UpdatesItem) -> Unit,
    isOpenApplicable: (UpdatesItem) -> Boolean,
    onClickUpdate: (UpdatesItem) -> Unit,
    onDownloadChapter: (List<UpdatesItem>, ChapterDownloadAction) -> Unit,
    workOf: (UpdatesItem) -> List<ChapterRowWork>,
    modifier: Modifier = Modifier,
    nested: Boolean = false,
    showMemberTitle: Boolean = true,
) {
    val update = item.update
    val work = workOf(item)
    // A nested row's chapter is the row's only line, so it reads as body text rather than a detail.
    val chapterRole = if (nested) TextRole.Body else TextRole.Supporting
    UpdatesBaseUiItem(
        title = item.visibleEntryTitle,
        memberTitle = item.memberTitle.takeIf { showMemberTitle },
        coverData = item.visibleCoverData,
        selected = item.selected,
        read = update.consumed,
        onClick = {
            when {
                selectionMode -> onUpdateSelected(item, !item.selected, false)
                isOpenApplicable(item) -> onClickUpdate(item)
            }
        },
        onLongClick = {
            onUpdateSelected(item, !item.selected, true)
        },
        modifier = modifier.selectableItem(
            selected = item.selected,
            onToggle = { onUpdateSelected(item, !item.selected, false) },
            onSelectRange = { onUpdateSelected(item, true, true) },
            onOpen = { onClickUpdate(item) }.takeIf { isOpenApplicable(item) },
        ),
        onClickCover = { onClickCover(item) }.takeIf { !selectionMode },
        preview = chapterPreview(sourceId = update.sourceId, url = item.chapterPreviewUrl),
        previewAspectRatio = item.chapterPreviewAspectRatio,
        subtitle = { tone ->
            val chapterText = when (update) {
                is UpdateItem.EntryUpdate ->
                    listOfNotNull(
                        update.update.chapterGroupTitle?.let {
                            chapterGroupTitle(it)
                        },
                        update.update.chapterName,
                    )
                        .joinToLine()
                        .takeUnless { update.update.isSingleTitle }
            }
            val readProgress = update.update.progressPosition
                .takeIf { !update.update.read }
                ?.let { update.entryType.partialProgressLabel(it) }
            val chapterState = ChapterState(
                read = update.consumed,
                started = update.started,
                bookmark = update.update.bookmark,
                labels = update.entryType.entryTypePresentation().chapterStateLabels(),
            )
            DetailLine(
                text = chapterText,
                role = chapterRole,
                tone = tone,
                state = chapterState,
                leading = {
                    if (!nested) update.entryType.InlineEntryTypeIndicator()
                    ChapterMarks(chapterState, role = chapterRole)
                    item.chapterLanguage?.let { Badge(it.uppercase(), tone = BadgeTone.Muted) }
                },
                trailing = {
                    ChapterWorkMarks(chapterWorkMarks(work, enabled = !selectionMode), role = chapterRole)
                    if (readProgress != null) {
                        Text(text = "• " + readProgress.setApart(), role = TextRole.Supporting, maxLines = 1)
                    }
                },
            )
        },
        trailing = if (
            update is UpdateItem.EntryUpdate && !selectionMode && item.downloadAvailable &&
            item.downloadStateProvider() != EntryDownloadState.KEPT
        ) {
            {
                EntryChapterDownloadIndicator(
                    enabled = true,
                    modifier = Modifier.padding(start = KatariTheme.spacing.xs),
                    downloadStateProvider = item.downloadStateProvider,
                    downloadProgressProvider = item.downloadProgressProvider,
                    downloadFailureProvider = item.downloadFailureProvider,
                    onClick = { onDownloadChapter(listOf(item), it) },
                    work = work,
                    downloadElsewhere = updatesDownloadElsewhere(listOf(item)),
                )
            }
        } else {
            null
        },
        nested = nested,
    )
}
