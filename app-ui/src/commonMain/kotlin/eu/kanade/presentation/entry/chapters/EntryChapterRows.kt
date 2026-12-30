package eu.kanade.presentation.entry.chapters

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.resolve
import app.katari.presentation.kit.list.ChapterCopies
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import eu.kanade.presentation.entry.EntryMergeListActions
import eu.kanade.presentation.entry.EntryScreenItem
import eu.kanade.presentation.entry.chapterwork.EntryChapterWorkUi
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.ChapterGapMarker
import eu.kanade.presentation.entry.components.ChapterGroupHeader
import eu.kanade.presentation.entry.components.EntryChapterListItem
import eu.kanade.presentation.entry.components.MergedMemberHeader
import eu.kanade.presentation.entry.components.chapterPreview
import eu.kanade.presentation.entry.components.entryChapterDate
import eu.kanade.presentation.entry.components.entryChapterHeadline
import eu.kanade.presentation.entry.components.entryChapterKindLabel
import eu.kanade.presentation.entry.components.entryChapterLock
import eu.kanade.presentation.entry.components.entryChapterPlace
import eu.kanade.presentation.entry.entryChaptersElsewhere
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterVersionRow
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.*

/** The chapters under their heading, with the headers of the titles, volumes and gaps among them. */
internal fun LazyListScope.entryChapterRows(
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
    downloadFailureProvider: (chapterId: Long) -> String?,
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
            (it !is EntryChapterList.GroupHeader || it.nested)
    }
    itemsIndexed(
        items = chapters,
        key = { _, item ->
            when (item) {
                is EntryChapterList.MemberHeader -> "member-header-${item.entryId}"
                is EntryChapterList.GroupHeader ->
                    "group-header-${item.group.entryId}-${item.group.storedKey}"
                is EntryChapterList.MissingCount -> "missing-count-${item.id}"
                is EntryChapterList.HiddenCount -> "hidden-count-${item.id}"
                is EntryChapterList.Item -> "chapter-${item.id}"
            }
        },
        contentType = { _, item ->
            when (item) {
                is EntryChapterList.MemberHeader,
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
                ChapterGapMarker(entry.type.entryTypePresentation().missingChildCountPlural, item.count)
            }
            is EntryChapterList.HiddenCount -> RowGroupItem(position = positions[index] ?: RowGroupPosition.Alone) {
                ChapterGapMarker(entry.type.entryTypePresentation().hiddenChildCountPlural, item.count)
            }
            is EntryChapterList.Item -> RowGroupItem(
                position = positions[index] ?: RowGroupPosition.Alone,
                done = item.chapter.read,
            ) {
                val versionRow = versionRows[item.id]
                // An unfolded copy opens itself; selecting stays with the chapters' own rows
                val unfolded = versionRow?.unfolded == true
                val lock = entryChapterLock(item.chapter, lockTime)
                val onOpen = if (lock != null) {
                    { _: EntryChapter -> onChapterPreviewClicked(item) }
                } else {
                    onChapterClicked
                }
                val readProgress = childProgressLabels[item.chapter.id]?.resolve(currentPlatformContext())
                val headline = entryChapterHeadline(entry, item.chapter)
                EntryChapterListItem(
                    title = headline.title,
                    number = headline.number,
                    date = entryChapterDate(item.chapter),
                    readProgress = readProgress,
                    // Beside a place, such as an episode's time while it is watched again, it reads as part of it
                    duration = readChapterDurations[item.chapter.id]
                        ?.takeIf { item.chapter.read && readProgress == null }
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
                    downloadFailureProvider = { downloadFailureProvider(item.id) },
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
                    workProvider = { chapterWork.rowWork(item) },
                    downloadElsewhere = if (onDownloadChapter != null) entryChaptersElsewhere(listOf(item)) else null,
                    origin = versionRow?.sourceName,
                    copies = versionRow?.takeIf { it.otherCount > 0 }?.let { row ->
                        ChapterCopies(row.otherCount, row.expanded) { mergeListActions.onToggleCopies(item.id) }
                    },
                    depth = if (unfolded) 1 else 0,
                    lock = lock,
                    note = item.chapter.note ?: entryChapterPlace(item) { downloadProgressProvider(item.id) },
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
