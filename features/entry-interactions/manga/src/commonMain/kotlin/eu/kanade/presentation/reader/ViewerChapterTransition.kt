package eu.kanade.presentation.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import app.katari.entry.interactions.manga.download.DownloadManager
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.source.EntrySignInPage
import app.katari.entry.interactions.viewer.EntryChildTransition
import app.katari.entry.interactions.viewer.missingsource.missingSourceFix
import app.katari.entry.viewer.chrome.ui.transition.ReaderEntryChildTransitionLoadState
import eu.kanade.tachiyomi.ui.reader.loader.ReaderLoadException
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.joinedScanlators
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.LocalSource

/**
 * A viewer's slot between two chapters: where reading goes next, whether either chapter is downloaded, and the
 * destination's loading or failure with a retry through [onRetry].
 */
@Composable
internal fun ViewerChapterTransition(
    transition: EntryChildTransition<ReaderChapter>,
    downloadManager: DownloadManager,
    displayMode: ChapterTransitionMode,
    placement: ChapterTransitionPlacement,
    onRetry: (ReaderChapter) -> Unit,
    onSignIn: ((EntrySignInPage) -> Unit)?,
    /** Opens the page at its source of a chapter locked there; null where the reader's host has no web view. */
    onOpenLockedChapter: ((EntryChapter) -> Unit)?,
) {
    val goingToChapterDownloaded = remember(transition) {
        val toChapter = transition.to
        val toManga = toChapter?.manga
        when {
            toManga == null -> false
            toManga.source == LocalSource.ID -> true
            else -> downloadManager.isChapterDownloaded(
                chapterName = toChapter.chapter.name,
                chapterScanlator = toChapter.chapter.scanlators.joinedScanlators(),
                chapterUrl = toChapter.chapter.url,
                mangaTitle = toManga.downloadFolderTitle,
                sourceId = toManga.source,
                skipCache = true,
            )
        }
    }
    val destinationState = transition.to?.stateFlow?.collectAsState()?.value
    val destination = transition.to
    val missingSource = ((destinationState as? ReaderChapter.State.Error)?.error as? ReaderLoadException)?.missingSource
    val fix = if (missingSource != null && destination != null) {
        missingSourceFix(missingSource, onFixed = { onRetry(destination) })
    } else {
        null
    }
    val loadState = when (destinationState) {
        ReaderChapter.State.Loading -> ReaderEntryChildTransitionLoadState.Loading(
            stringResource(MR.strings.transition_pages_loading),
        )
        is ReaderChapter.State.Error -> {
            val signIn = destinationState.signIn
            ReaderEntryChildTransitionLoadState.Failed(
                message = fix?.message ?: destinationState.error.message.orEmpty(),
                onSignIn = signIn?.let { page -> onSignIn?.let { open -> { open(page) } } },
                fix = fix?.action,
            )
        }
        ReaderChapter.State.Wait,
        is ReaderChapter.State.Loaded,
        null,
        -> ReaderEntryChildTransitionLoadState.Idle
    }
    val onRetryAction = if (destinationState is ReaderChapter.State.Error && destination != null && fix == null) {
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
