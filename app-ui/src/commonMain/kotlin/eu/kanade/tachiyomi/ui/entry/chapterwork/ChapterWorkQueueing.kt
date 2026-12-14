package eu.kanade.tachiyomi.ui.entry.chapterwork

import androidx.compose.runtime.Composable
import app.katari.core.platform.PlatformContext
import app.katari.presentation.kit.feedback.SnackbarHostState
import eu.kanade.presentation.entry.chapterwork.ChapterWorkItem
import kotlinx.coroutines.CoroutineScope

/** How one kind queues a screen's chapters: it resolves their setup, asking the user where something blocks it. */
interface ChapterWorkQueueing {
    /** Queues [items] once their setup is resolved, then downloads those that aren't downloaded yet. */
    fun queue(items: List<ChapterWorkItem>)

    /** What shows over the screen while the user settles what blocks queueing, such as a setup sheet. */
    @Composable
    fun Overlay()
}

/**
 * What a screen lends the chapter work it offers.
 *
 * @param download queues the downloads of chapters that are worked on once downloaded.
 */
class ChapterWorkHost(
    val scope: CoroutineScope,
    val context: PlatformContext,
    val snackbarHostState: SnackbarHostState,
    val download: (List<ChapterWorkItem>) -> Unit,
)
