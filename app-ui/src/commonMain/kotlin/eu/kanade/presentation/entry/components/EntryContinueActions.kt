package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.KeyboardArrowDown
import app.katari.icons.materialsymbols.rounded.KeyboardArrowUp
import app.katari.presentation.kit.button.SmallFloatingActionButton
import app.katari.presentation.kit.button.shouldExpandFAB
import app.katari.presentation.kit.chip.FloatingNote
import app.katari.presentation.kit.feedback.Tooltip
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.ui.handoff.HandOffNote
import app.katari.sync.ui.handoff.ResumeHandOffNote
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import eu.kanade.tachiyomi.ui.entry.mainaction.EntryMainAction
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.withAllVersionsOf
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun EntryContinueActions(
    listState: LazyListState,
    continueTargetListIndex: Int?,
    topOcclusionPx: Int,
    /** How far the list reaches below the window. */
    bottomOcclusionPx: () -> Float,
    /** Runs what moves the list, making room for it first. */
    scrollList: suspend (scroll: suspend LazyListState.() -> Unit) -> Unit,
    /** The main button's action; null hides it and everything stacked over it. */
    action: EntryMainAction?,
    targetChapter: EntryChapter?,
    entryType: EntryType,
    onTargetReached: () -> Unit,
    onAction: (EntryMainAction) -> Unit,
    handOffNote: HandOffNote? = null,
    /** Where the chapter it continues with comes from in a merge, when that isn't where reading was. */
    mergeNote: String? = null,
) {
    val scope = rememberCoroutineScope()
    val visible = action != null
    val currentBottomOcclusionPx by rememberUpdatedState(bottomOcclusionPx)
    val targetPosition by remember(listState, continueTargetListIndex, topOcclusionPx) {
        derivedStateOf {
            val targetIndex = continueTargetListIndex ?: return@derivedStateOf null
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) {
                null
            } else {
                val targetItem = visibleItems.firstOrNull { it.index == targetIndex }
                val visibleTop = maxOf(layoutInfo.viewportStartOffset, topOcclusionPx)
                val isActuallyVisible = targetItem != null &&
                    targetItem.offset + targetItem.size > visibleTop &&
                    targetItem.offset < layoutInfo.viewportEndOffset - currentBottomOcclusionPx()
                if (isActuallyVisible) {
                    null
                } else if (
                    targetItem?.let { it.offset + it.size <= visibleTop } == true ||
                    targetIndex < visibleItems.first().index
                ) {
                    EntryContinueTargetPosition.Above
                } else {
                    EntryContinueTargetPosition.Below
                }
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    ) {
        continueTargetListIndex?.let { targetIndex ->
            val label = stringResource(entryType.entryTypePresentation().goToCurrentChildLabel)
            Tooltip(text = label) {
                SmallFloatingActionButton(
                    icon = when (targetPosition) {
                        EntryContinueTargetPosition.Above -> MaterialSymbols.Rounded.KeyboardArrowUp
                        EntryContinueTargetPosition.Below, null -> MaterialSymbols.Rounded.KeyboardArrowDown
                    },
                    contentDescription = label,
                    onClick = {
                        scope.launch {
                            val layoutInfo = listState.layoutInfo
                            val visibleTop = maxOf(layoutInfo.viewportStartOffset, topOcclusionPx)
                            val usableHeight = (layoutInfo.viewportEndOffset - visibleTop).coerceAtLeast(0)
                            val comfortableTop = visibleTop + usableHeight / 4
                            scrollList { animateScrollToItem(targetIndex, scrollOffset = -comfortableTop) }
                            onTargetReached()
                        }
                    },
                    visible = visible && targetPosition != null,
                )
            }
        }

        if (visible && mergeNote != null) {
            FloatingNote(mergeNote)
        }
        if (visible && handOffNote != null) {
            ResumeHandOffNote(handOffNote)
        }

        EntryMainActionButton(
            action = action,
            onClick = onAction,
            openLabel = { continueLabel(it == EntryMainAction.Resume, targetChapter, entryType) },
            expanded = listState.shouldExpandFAB(),
            loading = handOffNote == HandOffNote.Checking,
        )
    }
}

/** Names the chapter it continues with, such as "Resume · Ch. 861", when that chapter has a number to show. */
@Composable
private fun continueLabel(isReading: Boolean, targetChapter: EntryChapter?, entryType: EntryType): String {
    val number = targetChapter?.let { entryChapterShortNumber(entryType, it) }
    return when {
        number == null -> stringResource(if (isReading) MR.strings.action_resume else MR.strings.action_start)
        isReading -> stringResource(MR.strings.action_resume_child, number)
        else -> stringResource(MR.strings.action_start_child, number)
    }
}

private enum class EntryContinueTargetPosition {
    Above,
    Below,
}

/**
 * Says where Continue's chapter comes from in a merge when it moves away from where reading was: in a versions merge,
 * the title that has it while the one being read doesn't; in a merge of parts, the next part it starts.
 */
@Composable
fun continueMergeNote(
    kind: MergeKind,
    entry: Entry,
    /** Every chapter of the titles, also those the list hides: a hidden copy isn't a missing one. */
    chapters: List<EntryChapterList.Item>,
    target: EntryChapter?,
    readingMemberId: Long?,
    memberIds: List<Long>,
    readMemberIds: Set<Long>,
    /** Each title's source, or its own title when they share one, which tells versions apart. */
    memberNameById: Map<Long, String>,
    memberTitleById: Map<Long, String>,
): String? {
    val targetMember = target?.entryId ?: return null
    if (memberIds.size <= 1) return null
    return when (kind) {
        MergeKind.VERSIONS -> {
            val readingMember = readingMemberId ?: memberIds.first()
            if (targetMember == readingMember) return null
            val readingMemberHasIt = remember(chapters, target, readingMember) {
                chapters.map(EntryChapterList.Item::chapter)
                    .withAllVersionsOf(listOf(target), entry)
                    .any { it.entryId == readingMember }
            }
            if (readingMemberHasIt) return null
            stringResource(
                MR.strings.merge_continue_other_version,
                memberNameById[targetMember].orEmpty(),
                memberNameById[readingMember].orEmpty(),
            )
        }
        MergeKind.PARTS -> memberTitleById[targetMember]?.takeIf {
            targetMember !in readMemberIds && readMemberIds.isNotEmpty()
        }
    }
}
