package eu.kanade.tachiyomi.ui.entry.chapterwork

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** How a chapter's status for this kind of work reads in a list, naming why it failed. */
@Composable
fun ChapterWorkPresentation.statusText(status: EntryChapterWorkStatus): String = when (status) {
    EntryChapterWorkStatus.Done -> stringResource(doneStatus)
    EntryChapterWorkStatus.WaitingForDownload -> stringResource(MR.strings.chapter_work_waiting_for_download)
    EntryChapterWorkStatus.Queued -> stringResource(queuedStatus)
    is EntryChapterWorkStatus.Working -> stringResource(workingStatus, status.progress.done, status.progress.total)
    is EntryChapterWorkStatus.Failed -> stringResource(
        MR.strings.chapter_work_failed_reason,
        failureText(status.failure),
    )
}

@Composable
private fun ChapterWorkPresentation.failureText(failure: EntryChapterWorkFailure): String = when (failure) {
    EntryChapterWorkFailure.DownloadFailed -> stringResource(MR.strings.chapter_work_failure_download_failed)
    EntryChapterWorkFailure.DownloadMissing -> stringResource(MR.strings.chapter_work_failure_download_missing)
    EntryChapterWorkFailure.SetupRequired -> stringResource(MR.strings.chapter_work_failure_setup_required)
    is EntryChapterWorkFailure.Error -> failure.message ?: stringResource(failedReason)
}
