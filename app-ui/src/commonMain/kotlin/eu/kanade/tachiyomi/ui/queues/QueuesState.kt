package eu.kanade.tachiyomi.ui.queues

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeature
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import app.katari.entry.interactions.download.EntryDownloadQueueGroup
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.download.EntryDownloadWait
import app.katari.profiles.core.ProfileManager
import eu.kanade.tachiyomi.ui.download.isFailed
import eu.kanade.tachiyomi.ui.download.label
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Where the queues stand together, as the rows that open them tell: More's Queues row and the sidebar's.
 *
 * @property pending how much is left to do.
 * @property failed how much failed; it is not pending.
 * @property hold why nothing goes on; null while something does, or nothing is pending.
 */
data class QueuesState(val pending: Int = 0, val failed: Int = 0, val hold: Hold? = null) {
    val isEmpty: Boolean
        get() = pending == 0 && failed == 0

    sealed interface Hold {
        /** Nothing runs until the user resumes it. */
        data object Paused : Hold

        /** Goes on by itself. */
        data class Waiting(val waitingFor: EntryDownloadWait) : Hold
    }
}

/**
 * The open profile's downloads and each kind of chapter work together. Chapter work that only waits for its downloads
 * doesn't run by itself, so the download queue decides whether it is paused.
 */
fun queuesState(
    downloads: EntryDownloadRuntimeFeature,
    chapterWork: Set<ChapterWorkPresentation>,
    profiles: ProfileManager,
): Flow<QueuesState> {
    val downloadQueue = combine(downloads.state, profiles.activeProfile) { runtime, _ ->
        val items = runtime.queue.flatMap(EntryDownloadQueueGroup::items)
            .filter { it.profileId == profiles.activeProfileId }
        val failed = items.count { it.isFailed }
        val waitingFor = runtime.waitingFor
        QueuesState(
            pending = items.size - failed,
            failed = failed,
            hold = when {
                items.size == failed || !runtime.isRequested -> QueuesState.Hold.Paused
                waitingFor != null -> QueuesState.Hold.Waiting(waitingFor)
                else -> null
            },
        )
    }
    val failedDownloads = downloads.state.map { runtime ->
        runtime.queue.flatMap(EntryDownloadQueueGroup::items)
            .filter { it.isFailed }
            .mapTo(HashSet()) { it.childId }
    }.distinctUntilChanged()
    val stands = listOf(downloadQueue) + chapterWork.map { it.feature.stand(failedDownloads) }
    return combine(stands) { queues ->
        val pending = queues.sumOf { it.pending }
        QueuesState(
            pending = pending,
            failed = queues.sumOf { it.failed },
            hold = when {
                pending == 0 || queues.any { it.hold == null } -> null
                else -> queues.firstNotNullOfOrNull { it.hold as? QueuesState.Hold.Waiting }
                    ?: QueuesState.Hold.Paused
            },
        )
    }.distinctUntilChanged()
}

private fun EntryChapterWorkFeature.stand(failedDownloads: Flow<Set<Long>>): Flow<QueuesState> =
    combine(queue, paused, failedDownloads) { items, paused, failedDownloads ->
        val runs = !paused && items.any {
            it.status is EntryChapterWorkStatus.Queued || it.status is EntryChapterWorkStatus.Working
        }
        QueuesState(
            pending = items.count { it.status !is EntryChapterWorkStatus.Failed },
            // A chapter that failed only because its download did counts once, as the download
            failed = items.count { item ->
                val failure = (item.status as? EntryChapterWorkStatus.Failed)?.failure
                failure != null &&
                    !(failure == EntryChapterWorkFailure.DownloadFailed && item.chapterId in failedDownloads)
            },
            hold = QueuesState.Hold.Paused.takeUnless { runs },
        )
    }

/** Why nothing goes on, how much is left and how much failed, such as "Waiting for Wi-Fi • 4 remaining • 2 failed". */
@Composable
fun QueuesState.summary(): String? = listOfNotNull(
    when (val hold = hold) {
        QueuesState.Hold.Paused -> stringResource(MR.strings.paused)
        is QueuesState.Hold.Waiting -> stringResource(hold.waitingFor.label)
        null -> null
    },
    pending.takeIf { it > 0 }?.let { pluralStringResource(MR.plurals.queues_remaining, it, it) },
    failed.takeIf { it > 0 }?.let { pluralStringResource(MR.plurals.failed_count, it, it) },
).joinToLine(" • ").ifEmpty { null }
