package eu.kanade.presentation.entry.chapterwork

import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import app.katari.entry.interactions.download.EntryDownloadState

/** What a chapter's menu can ask of one kind of background work, each kind naming it in its own words. */
enum class ChapterWorkAction {
    START,
    START_AGAIN,
    DOWNLOAD_AND_START,
    START_NOW,
    CANCEL,
    RETRY,
    DELETE_RESULTS,
}

/**
 * The actions of one kind of work a chapter offers next to its download actions: working on a downloaded chapter,
 * managing one that is queued, done or failed, and downloading and working on one that is not downloaded.
 */
fun chapterWorkActions(
    downloadState: EntryDownloadState,
    status: EntryChapterWorkStatus?,
): List<ChapterWorkAction> {
    val downloaded = downloadState == EntryDownloadState.DOWNLOADED
    val downloading = downloadState == EntryDownloadState.QUEUE || downloadState == EntryDownloadState.DOWNLOADING
    return when (status) {
        null, EntryChapterWorkStatus.Done -> when {
            downloaded && status == EntryChapterWorkStatus.Done -> listOf(
                ChapterWorkAction.START_AGAIN,
                ChapterWorkAction.DELETE_RESULTS,
            )
            downloaded -> listOf(ChapterWorkAction.START)
            downloading -> emptyList()
            else -> listOf(ChapterWorkAction.DOWNLOAD_AND_START)
        }
        EntryChapterWorkStatus.Queued -> listOf(ChapterWorkAction.START_NOW, ChapterWorkAction.CANCEL)
        EntryChapterWorkStatus.WaitingForDownload, is EntryChapterWorkStatus.Working ->
            listOf(ChapterWorkAction.CANCEL)
        is EntryChapterWorkStatus.Failed -> listOf(ChapterWorkAction.RETRY, ChapterWorkAction.CANCEL)
    }
}
