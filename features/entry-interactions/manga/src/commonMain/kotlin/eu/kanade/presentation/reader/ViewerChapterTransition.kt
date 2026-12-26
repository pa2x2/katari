package eu.kanade.presentation.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.viewer.EntryChildTransition
import app.katari.entry.interactions.viewer.arrival.chapterDownloadAction
import app.katari.entry.interactions.viewer.missingsource.missingSourceFix
import app.katari.entry.ui.source.SourceFixer
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionLoadState
import eu.kanade.tachiyomi.data.database.models.toDomainChapter
import eu.kanade.tachiyomi.ui.reader.loader.ReaderLoadException
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.toEntryChapter
import eu.kanade.tachiyomi.ui.reader.navigation.ReaderChapterFiles
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A viewer's slot between two chapters: where reading goes next, whether either chapter is downloaded, and the
 * destination's loading or failure with a retry through [onRetry], or with [onDownload] where it has to be downloaded.
 */
@Composable
internal fun ViewerChapterTransition(
    transition: EntryChildTransition<ReaderChapter>,
    chapterFiles: ReaderChapterFiles,
    displayMode: ChapterTransitionMode,
    placement: ChapterTransitionPlacement,
    onRetry: (ReaderChapter) -> Unit,
    /** Loads a chapter the person agreed to download first. */
    onDownload: (ReaderChapter) -> Unit,
    sourceFixer: SourceFixer?,
    /** Opens the page at its source of a chapter locked there; null where the reader's host has no web view. */
    onOpenLockedChapter: ((EntryChapter) -> Unit)?,
) {
    val goingToChapterDownloaded = remember(transition) {
        val owner = transition.to?.manga
        val chapter = transition.to?.chapter?.toDomainChapter()?.toEntryChapter()
        owner != null && chapter != null && chapterFiles.isHere(owner, chapter, skipCache = true)
    }
    val destinationState = transition.to?.stateFlow?.collectAsState()?.value
    val destination = transition.to
    val failure = (destinationState as? ReaderChapter.State.Error)?.error as? ReaderLoadException
    val missingSource = failure?.missingSource
    val missing = if (missingSource != null && destination != null) {
        missingSourceFix(missingSource, onFixed = { onRetry(destination) })
    } else {
        null
    }
    val neededDownload = failure?.neededDownload
    val download = if (neededDownload != null && destination != null) {
        chapterDownloadAction(neededDownload) { onDownload(destination) }
    } else {
        null
    }
    val loadState = when (destinationState) {
        ReaderChapter.State.Loading -> ReaderEntryChildTransitionLoadState.Loading(
            stringResource(MR.strings.transition_pages_loading),
        )
        is ReaderChapter.State.Error -> ReaderEntryChildTransitionLoadState.Failed(
            message = missing?.message ?: destinationState.error.message.orEmpty(),
            fix = missing?.action ?: download ?: failure?.fix?.let { sourceFixer?.action(it) },
        )
        ReaderChapter.State.Wait,
        is ReaderChapter.State.Loaded,
        null,
        -> ReaderEntryChildTransitionLoadState.Idle
    }
    val canRetry = missing == null && download == null
    val onRetryAction = if (destinationState is ReaderChapter.State.Error && destination != null && canRetry) {
        { onRetry(destination) }
    } else {
        null
    }
    ChapterTransition(
        transition = transition,
        currChapterDownloaded = transition.from.pageLoader?.isLocal == true,
        goingToChapterDownloaded = goingToChapterDownloaded,
        loadState = loadState,
        onRetry = onRetryAction,
        displayMode = displayMode,
        placement = placement,
        onOpenLockedChapter = onOpenLockedChapter,
    )
}
