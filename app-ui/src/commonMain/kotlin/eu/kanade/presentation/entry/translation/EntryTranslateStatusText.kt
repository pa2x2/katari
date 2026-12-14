package eu.kanade.presentation.entry.translation

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** How a chapter's translation status reads in a list, naming why it failed. */
@Composable
fun entryTranslateStatusText(status: EntryChapterWorkStatus): String = when (status) {
    EntryChapterWorkStatus.Done -> stringResource(MR.strings.chapter_translation_translated)
    EntryChapterWorkStatus.WaitingForDownload -> stringResource(MR.strings.chapter_translation_waiting)
    EntryChapterWorkStatus.Queued -> stringResource(MR.strings.chapter_translation_queued)
    is EntryChapterWorkStatus.Working -> stringResource(
        MR.strings.chapter_translation_translating,
        status.progress.done,
        status.progress.total,
    )
    is EntryChapterWorkStatus.Failed -> stringResource(
        MR.strings.chapter_translation_failed_reason,
        entryTranslateFailureText(status.failure),
    )
}

@Composable
private fun entryTranslateFailureText(failure: EntryChapterWorkFailure): String = when (failure) {
    EntryChapterWorkFailure.DownloadFailed -> stringResource(MR.strings.chapter_translation_failure_download_failed)
    EntryChapterWorkFailure.DownloadMissing -> stringResource(MR.strings.chapter_translation_failure_download_missing)
    EntryChapterWorkFailure.SetupRequired -> stringResource(MR.strings.chapter_translation_failure_setup_required)
    is EntryChapterWorkFailure.Error -> failure.message ?: stringResource(MR.strings.chapter_translation_failed)
}
