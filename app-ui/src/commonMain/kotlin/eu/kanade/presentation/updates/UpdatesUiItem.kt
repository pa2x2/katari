package eu.kanade.presentation.updates

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.viewer.chrome.ui.group.chapterGroupTitle
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.ChapterMarks
import app.katari.presentation.kit.list.ChapterWorkMarks
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.selection.selectableItem
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entry.InlineEntryTypeIndicator
import eu.kanade.presentation.entry.chapterwork.ChapterRowWork
import eu.kanade.presentation.entry.chapterwork.chapterWorkMarks
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.EntryChapterDownloadIndicator
import eu.kanade.presentation.entry.components.chapterPreview
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.entry.partialProgressLabel
import eu.kanade.tachiyomi.ui.updates.UpdatesItem
import tachiyomi.domain.updates.model.UpdateItem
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
            is UpdatesUiModel.Item -> RowGroupItem(position = position, modifier = itemMotion()) {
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
            is UpdatesUiModel.Group -> RowGroupItem(position = position, modifier = itemMotion()) {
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
            if (!nested) update.entryType.InlineEntryTypeIndicator()
            ChapterMarks(
                unread = !update.consumed,
                bookmark = update is UpdateItem.EntryUpdate && update.update.bookmark,
                unreadLabel = stringResource(update.entryType.entryTypePresentation().unconsumedIndicatorLabel),
                role = chapterRole,
            )
            item.chapterLanguage?.let { Badge(it.uppercase(), tone = BadgeTone.Muted) }
            val chapterText = when (update) {
                is UpdateItem.EntryUpdate ->
                    listOfNotNull(
                        update.update.chapterGroupTitle?.let {
                            chapterGroupTitle(it)
                        },
                        update.update.chapterName,
                    )
                        .joinToString(" · ")
                        .takeUnless { update.update.isSingleTitle }
            }
            if (chapterText != null) {
                Text(
                    text = chapterText,
                    modifier = Modifier.weight(weight = 1f, fill = false),
                    role = chapterRole,
                    tone = tone,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ChapterWorkMarks(chapterWorkMarks(work, enabled = !selectionMode), role = chapterRole)

            val readProgress = update.update.progressPosition
                .takeIf { !update.update.read }
                ?.let { update.entryType.partialProgressLabel(it) }
            if (readProgress != null) {
                Text(
                    text = "• $readProgress",
                    role = TextRole.Supporting,
                    tone = ContentTone.Disabled,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        trailing = if (update is UpdateItem.EntryUpdate && !selectionMode && item.downloadAvailable) {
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
