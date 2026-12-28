package app.katari.entry.interactions.book.document.reader.transition

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.book.document.reader.BookDocumentChapterLoadState
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.viewer.EntryChildDirection
import app.katari.entry.interactions.viewer.EntryChildTransition
import app.katari.entry.interactions.viewer.ShownEntryChildTransitions
import app.katari.entry.interactions.viewer.arrival.chapterDownloadAction
import app.katari.entry.interactions.viewer.missingsource.missingSourceFix
import app.katari.entry.ui.source.SourceFixer
import app.katari.entry.viewer.chrome.ui.group.chapterGroupTitle
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransition
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionDestinationSlot
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionItem
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionLoadState
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionLoadingIndicator
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionUiModel
import app.katari.entry.viewer.chrome.ui.transition.lockedTransitionChild
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The chapter-transition display mode shared with the manga reader, provided around the whole
 * book reader surface so every boundary row follows the same setting without threading it
 * through the viewport signatures.
 */
internal val LocalBookDocumentChapterTransitionMode = staticCompositionLocalOf {
    ChapterTransitionMode.ALWAYS
}

/** The boundaries whose card has been on screen, provided around the reader surface like the transition mode. */
internal val LocalBookDocumentShownTransitions = staticCompositionLocalOf<ShownEntryChildTransitions<EntryChapter>> {
    error("No shown transitions provided")
}

/** Titles of the reader's chapter groups, provided around the reader surface like the transition mode. */
internal val LocalBookDocumentChapterGroupTitles =
    staticCompositionLocalOf { emptyMap<ChapterGroupId, ChapterGroupTitle>() }

/**
 * The chapters locked at their source after a chapter, by its ID, before the next one reading reaches, provided around
 * the reader surface like the transition mode.
 */
internal val LocalBookDocumentLockedChapters = staticCompositionLocalOf<
    (
        Long,
    ) -> List<EntryChapter>,
    > { { emptyList() } }

/**
 * Opens the page at its source of a chapter locked there, where the reader's host has a web view, provided around the
 * reader like the transition mode.
 */
internal val LocalBookDocumentOpenLockedChapter = staticCompositionLocalOf<((EntryChapter) -> Unit)?> { null }

/** Whether chapters say their language, as those of an entry in several do, provided around the reader surface too. */
internal val LocalBookDocumentShowsLanguages = staticCompositionLocalOf { false }

/** Whether the entry being read is completed, provided around the reader surface like the transition mode. */
internal val LocalBookDocumentEntryCompleted = staticCompositionLocalOf { false }

/**
 * What stands in for the last boundary of a title that is always one chapter, which has none before its start; null
 * for a series. Provided around the reader surface like the transition mode.
 */
internal val LocalBookDocumentSingleTitleEnd = staticCompositionLocalOf<(@Composable (Modifier) -> Unit)?> { null }

/** Opens what a source needs of the person, then the chapters it kept back; provided like the transition mode. */
internal val LocalBookDocumentSourceFixer = staticCompositionLocalOf<SourceFixer> { error("No SourceFixer provided") }

/**
 * True when hidden mode renders a compact boundary instead of the card: a populated, contiguous,
 * non-failed boundary shows the compact progress indicator while its destination prepares and pure
 * spacing once prepared. Gapped boundaries, terminal boundaries and load failures keep the full
 * card - carrying the missing-chapter count - so the reader still explains what happened instead
 * of hiding the way forward.
 */
internal fun rendersCompactHiddenBoundary(
    displayMode: ChapterTransitionMode,
    transition: EntryChildTransition<*>,
    destinationLoadState: BookDocumentChapterLoadState?,
    chapterGap: Int,
): Boolean = displayMode == ChapterTransitionMode.HIDDEN &&
    transition.to != null &&
    chapterGap <= 0 &&
    destinationLoadState !is BookDocumentChapterLoadState.Failed

/**
 * BOOK metadata adapter for the shared entry-child transition surface.
 *
 * The boundary row is structural - it always exists between two chapters - so hidden mode must
 * distinguish states the manga adapters never render: a boundary whose destination document is
 * already prepared keeps only its spacing, one that is preparing shows the compact progress
 * indicator, and terminal, gapped and failed boundaries keep the full card so the reader still
 * explains what happened instead of spinning forever.
 */
@Composable
internal fun BookDocumentChapterTransition(
    transition: EntryChildTransition<EntryChapter>,
    direction: EntryChildDirection,
    loadState: BookDocumentChapterLoadState?,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val displayMode = LocalBookDocumentChapterTransitionMode.current
    val isPreparing = loadState is BookDocumentChapterLoadState.Loading
    val lockedAfter = LocalBookDocumentLockedChapters.current
    // Reading skips the locked chapters between the two, which follow the earlier of them
    val skippedLocked = when (direction) {
        EntryChildDirection.NEXT -> transition.to?.let { lockedAfter(transition.from.id) }
        EntryChildDirection.PREVIOUS -> transition.to?.let { lockedAfter(it.id) }
    }.orEmpty()
    // The locked chapters between them are counted apart, as skipped for their lock rather than missing
    val chapterGap = (boundaryChapterGap(transition) - skippedLocked.size).coerceAtLeast(0)

    if (rendersCompactHiddenBoundary(displayMode, transition, loadState, chapterGap + skippedLocked.size)) {
        if (isPreparing) {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                ReaderEntryChildTransitionLoadingIndicator(
                    loadingDescription = stringResource(MR.strings.transition_pages_loading),
                )
            }
        } else {
            Spacer(modifier = modifier)
        }
        return
    }

    val destinationGroupTitle = transition.to?.let { to ->
        transition.from.enteredGroupTitle(to, LocalBookDocumentChapterGroupTitles.current)
    }
    val entryCompleted = LocalBookDocumentEntryCompleted.current
    val showsLanguages = LocalBookDocumentShowsLanguages.current
    val current = transition.from.toTransitionItem(showsLanguages)
    val destination = transition.to?.toTransitionItem(showsLanguages)
    val missing = (loadState as? BookDocumentChapterLoadState.Failed)?.missingSource?.let {
        missingSourceFix(it, onFixed = { onRetry?.invoke() })
    }
    val download = (loadState as? BookDocumentChapterLoadState.Failed)?.neededDownload?.let {
        chapterDownloadAction(it, onDownload = { onRetry?.invoke() })
    }
    val sharedLoadState = when (loadState) {
        null -> ReaderEntryChildTransitionLoadState.Idle
        BookDocumentChapterLoadState.Loading -> ReaderEntryChildTransitionLoadState.Loading(
            stringResource(MR.strings.loading),
        )
        is BookDocumentChapterLoadState.Failed -> ReaderEntryChildTransitionLoadState.Failed(
            message = missing?.message ?: loadState.message,
            fix = missing?.action ?: download ?: loadState.fix?.let(LocalBookDocumentSourceFixer.current::action),
        )
    }
    val model = when (direction) {
        EntryChildDirection.PREVIOUS -> ReaderEntryChildTransitionUiModel(
            topLabel = stringResource(MR.strings.transition_previous),
            topChild = destination,
            bottomLabel = stringResource(MR.strings.transition_current),
            bottomChild = current,
            fallbackLabel = stringResource(MR.strings.transition_no_previous),
            missingChildCount = chapterGap,
            skippedLockedCount = skippedLocked.size,
            destinationGroupTitle = destinationGroupTitle,
            destinationLoadState = sharedLoadState,
            destinationSlot = ReaderEntryChildTransitionDestinationSlot.TOP,
            entryCompleted = entryCompleted,
        )
        EntryChildDirection.NEXT -> ReaderEntryChildTransitionUiModel(
            topLabel = stringResource(MR.strings.transition_finished),
            topChild = current,
            bottomLabel = stringResource(MR.strings.transition_next),
            bottomChild = destination,
            fallbackLabel = stringResource(MR.strings.transition_no_next),
            missingChildCount = chapterGap,
            skippedLockedCount = skippedLocked.size,
            lockedNext = lockedAfter(transition.from.id).firstOrNull()
                ?.takeIf { transition.to == null }
                ?.let { lockedTransitionChild(it, LocalBookDocumentOpenLockedChapter.current) },
            destinationGroupTitle = destinationGroupTitle,
            destinationLoadState = sharedLoadState,
            destinationSlot = ReaderEntryChildTransitionDestinationSlot.BOTTOM,
            entryCompleted = entryCompleted,
        )
    }
    ReaderEntryChildTransition(
        model = model,
        onRetry = onRetry.takeIf { missing == null && download == null },
        modifier = modifier,
    )
}

/**
 * The title of the group [destination] is in when it differs from [this] chapter's, or "Other chapters" for a
 * destination in none of its entry's groups; null when both are in the same group or the entry has none.
 */
@Composable
private fun EntryChapter.enteredGroupTitle(
    destination: EntryChapter,
    titles: Map<ChapterGroupId, ChapterGroupTitle>,
): String? {
    val sameEntry = entryId == destination.entryId
    val destinationKey = destination.groupKey
    return when {
        sameEntry && groupKey == destinationKey -> null
        destinationKey != null ->
            titles[ChapterGroupId(destination.entryId, destinationKey)]?.let { chapterGroupTitle(it) } ?: destinationKey
        sameEntry -> stringResource(MR.strings.chapter_group_other_chapters)
        else -> null
    }
}

private fun EntryChapter.toTransitionItem(showLanguage: Boolean) = ReaderEntryChildTransitionItem(
    name = name,
    credit = scanlator,
    language = language.takeIf { showLanguage },
)
