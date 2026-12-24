package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.viewer.EntryChildDirection
import app.katari.entry.interactions.viewer.EntryChildTransition
import app.katari.entry.viewer.chrome.ui.group.chapterGroupTitle
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransition
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionDestinationSlot
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionItem
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionLoadState
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionLoadingIndicator
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionUiModel
import app.katari.entry.viewer.chrome.ui.transition.lockedTransitionChild
import app.katari.presentation.kit.content.ReadingMetrics
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.data.database.models.toDomainChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryStatus
import tachiyomi.domain.entry.service.calculateChapterGap
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Layout context the transition is rendered in; the surrounding holders no longer own the
 * breathing room so the padding can follow the display mode while the view stays on screen.
 */
internal enum class ChapterTransitionPlacement {
    PAGER,
    WEBTOON,
}

/**
 * True when the transition must render as a compact loading indicator instead of the chapter card.
 *
 * Hidden mode suppresses the card only while the destination chapter is being loaded into a
 * contiguous window; a negative gap from duplicate numbering also counts as contiguous, matching
 * the adapters' missing-chapter checks. Everything that cannot be resolved by loading - chapter
 * gaps, end of content and load failures - keeps the full card so the reader still explains what
 * happened instead of spinning forever. A rendered transition item's destination is never already
 * loaded: the adapters drop the item the moment the neighbor chapter becomes loaded.
 */
internal fun rendersCompactTransitionLoading(
    displayMode: ChapterTransitionMode,
    hasDestination: Boolean,
    destinationLoadState: ReaderEntryChildTransitionLoadState,
    chapterGap: Int,
): Boolean = displayMode == ChapterTransitionMode.HIDDEN &&
    hasDestination &&
    chapterGap <= 0 &&
    destinationLoadState !is ReaderEntryChildTransitionLoadState.Failed

@Composable
internal fun ChapterTransition(
    transition: EntryChildTransition<ReaderChapter>,
    currChapterDownloaded: Boolean,
    goingToChapterDownloaded: Boolean,
    loadState: ReaderEntryChildTransitionLoadState,
    onRetry: (() -> Unit)?,
    displayMode: ChapterTransitionMode,
    placement: ChapterTransitionPlacement,
    onOpenLockedChapter: ((EntryChapter) -> Unit)?,
) {
    val current = transition.from.chapter.toDomainChapter()
    val destination = transition.to?.chapter?.toDomainChapter()
    val currentRead by transition.from.read.collectAsState()
    val currentItem = current?.let {
        ReaderEntryChildTransitionItem(
            name = it.name,
            credit = it.scanlator,
            language = transition.from.shownLanguage,
            availableOffline = currChapterDownloaded,
        )
    }
    val destinationItem = destination?.let {
        ReaderEntryChildTransitionItem(
            name = it.name,
            credit = it.scanlator,
            language = transition.to?.shownLanguage,
            availableOffline = goingToChapterDownloaded,
        )
    }
    val destinationGroupTitle = transition.to?.let { to -> transition.from.enteredGroupTitle(to) }
    val entryCompleted = transition.from.manga?.status == EntryStatus.COMPLETED
    // Reading skips the locked chapters between the two, which follow the earlier of them
    val skippedLocked = when (transition.direction) {
        EntryChildDirection.NEXT -> transition.to?.let { transition.from.lockedAfter }
        EntryChildDirection.PREVIOUS -> transition.to?.lockedAfter
    }.orEmpty()
    val lockedNext = transition.from.lockedAfter.firstOrNull()
        ?.takeIf { transition.direction == EntryChildDirection.NEXT && transition.to == null }
        ?.let { locked -> lockedTransitionChild(locked, onOpenLockedChapter) }
    val numberedGap = when {
        // Numbering may restart in the next volume, so only chapters of one group are compared
        destinationGroupTitle != null -> 0
        transition.direction == EntryChildDirection.PREVIOUS -> calculateChapterGap(
            current?.chapterNumber ?: -1.0,
            destination?.chapterNumber ?: -1.0,
        )
        else -> calculateChapterGap(
            destination?.chapterNumber ?: -1.0,
            current?.chapterNumber ?: -1.0,
        )
    }
    // The locked chapters between them are counted apart, as skipped for their lock rather than missing
    val gapCount = (numberedGap - skippedLocked.size).coerceAtLeast(0)

    if (rendersCompactTransitionLoading(displayMode, transition.to != null, loadState, gapCount + skippedLocked.size)) {
        ChapterTransitionLoadingIndicator(placement = placement)
        return
    }

    val model = when (transition.direction) {
        EntryChildDirection.PREVIOUS -> ReaderEntryChildTransitionUiModel(
            topLabel = stringResource(MR.strings.transition_previous),
            topChild = destinationItem,
            bottomLabel = stringResource(MR.strings.transition_current),
            bottomChild = currentItem,
            fallbackLabel = stringResource(MR.strings.transition_no_previous),
            missingChildCount = gapCount,
            skippedLockedCount = skippedLocked.size,
            destinationGroupTitle = destinationGroupTitle,
            destinationLoadState = loadState,
            destinationSlot = ReaderEntryChildTransitionDestinationSlot.TOP,
            entryCompleted = entryCompleted,
        )
        EntryChildDirection.NEXT -> ReaderEntryChildTransitionUiModel(
            topLabel = stringResource(
                if (currentRead) MR.strings.transition_finished else MR.strings.transition_current,
            ),
            topChild = currentItem,
            bottomLabel = stringResource(MR.strings.transition_next),
            bottomChild = destinationItem,
            fallbackLabel = stringResource(MR.strings.transition_no_next),
            missingChildCount = gapCount,
            skippedLockedCount = skippedLocked.size,
            lockedNext = lockedNext,
            destinationGroupTitle = destinationGroupTitle,
            destinationLoadState = loadState,
            destinationSlot = ReaderEntryChildTransitionDestinationSlot.BOTTOM,
            entryCompleted = entryCompleted,
        )
    }
    ReaderEntryChildTransition(
        model = model,
        onRetry = onRetry,
        modifier = when (placement) {
            ChapterTransitionPlacement.PAGER -> Modifier
            ChapterTransitionPlacement.WEBTOON -> Modifier.padding(
                horizontal = KatariTheme.spacing.xxl,
                vertical = ReadingMetrics.stripChapterBoundaryGap,
            )
        },
    )
}

/**
 * The title of the group [destination] is in when it differs from [this] chapter's, or "Other chapters" for a
 * destination in none of its entry's groups; null when both are in the same group or the entry has none.
 */
@Composable
private fun ReaderChapter.enteredGroupTitle(destination: ReaderChapter): String? {
    val sameEntry = chapter.manga_id == destination.chapter.manga_id
    return when {
        sameEntry && group == destination.group -> null
        destination.group != null -> chapterGroupTitle(destination.group.title)
        sameEntry -> stringResource(MR.strings.chapter_group_other_chapters)
        else -> null
    }
}

/**
 * Minimal progress affordance shown between contiguous chapters while the destination loads.
 * It occupies the slot the content will occupy, so no further interaction is needed once the
 * chapter finishes loading.
 */
@Composable
private fun ChapterTransitionLoadingIndicator(placement: ChapterTransitionPlacement) {
    val isWebtoon = placement == ChapterTransitionPlacement.WEBTOON
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isWebtoon) KatariTheme.spacing.xxl else KatariTheme.sizes.none,
                vertical = if (isWebtoon) ReadingMetrics.stripChapterLoadingGap else KatariTheme.sizes.none,
            ),
        contentAlignment = Alignment.Center,
    ) {
        ReaderEntryChildTransitionLoadingIndicator(
            loadingDescription = stringResource(MR.strings.transition_pages_loading),
        )
    }
}
