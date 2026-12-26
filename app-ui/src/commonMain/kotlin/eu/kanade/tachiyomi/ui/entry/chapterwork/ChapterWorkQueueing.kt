package eu.kanade.tachiyomi.ui.entry.chapterwork

import androidx.compose.runtime.Composable
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeature
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.translation.api.engine.TranslationEngineId
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.entry.chapterwork.ChapterWorkItem
import eu.kanade.tachiyomi.ui.entry.deletion.ChapterDeletion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource

/** How one kind queues a screen's chapters: it resolves their setup, asking the user where something blocks it. */
interface ChapterWorkQueueing {
    /** Queues [items] once their setup is resolved, then downloads those that aren't downloaded yet. */
    fun queue(items: List<ChapterWorkItem>)

    /** Opens the setup of [engine], which made [items] fail, and queues them again once it finds that it works. */
    fun retryOnceSetUp(items: List<ChapterWorkItem>, engine: TranslationEngineId)

    /** What shows over the screen while the user settles what blocks queueing, such as a setup sheet. */
    @Composable
    fun Overlay()
}

/**
 * What a screen lends the chapter work it offers.
 *
 * @param deletion asks before the results of work are deleted.
 * @param download queues the downloads of chapters that are worked on once downloaded.
 */
class ChapterWorkHost(
    val scope: CoroutineScope,
    val context: PlatformContext,
    val snackbarHostState: SnackbarHostState,
    val deletion: ChapterDeletion,
    private val download: (List<ChapterWorkItem>) -> Unit,
) {
    /** Downloads those of [items] that aren't downloaded, now that [feature] queued them, and offers to undo it. */
    fun queued(items: List<ChapterWorkItem>, feature: EntryChapterWorkFeature, message: PluralsResource) {
        // Queued chapters wait for downloads queued after them, so they see those downloads finish.
        download(
            items.filter {
                it.downloadState == EntryDownloadState.NOT_DOWNLOADED || it.downloadState == EntryDownloadState.ERROR
            },
        )
        scope.launch {
            val picked = snackbarHostState.showSnackbar(
                message = context.pluralStringResource(message, items.size, items.size),
                actionLabel = context.stringResource(MR.strings.action_undo),
                duration = SnackbarDuration.Short,
            )
            if (picked) feature.cancel(items.map { it.id })
        }
    }

    /** Says why nothing was queued and where to change that. */
    fun showRefusal(message: StringResource) {
        scope.launch {
            snackbarHostState.showSnackbar(context.stringResource(message), duration = SnackbarDuration.Long)
        }
    }
}
