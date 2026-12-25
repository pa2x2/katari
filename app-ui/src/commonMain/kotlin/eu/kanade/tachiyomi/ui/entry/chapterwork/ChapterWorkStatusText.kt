package eu.kanade.tachiyomi.ui.entry.chapterwork

import androidx.compose.runtime.Composable
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import app.katari.translation.api.engine.TranslationEngineProblem
import app.katari.translation.ui.presentation.engine.message
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.presentation.core.i18n.stringResource

/** How a chapter's status for this kind of work reads in a list, naming why it failed. */
@Composable
fun ChapterWorkPresentation.statusText(status: EntryChapterWorkStatus): String = when (status) {
    EntryChapterWorkStatus.Done -> stringResource(doneStatus)
    EntryChapterWorkStatus.WaitingForDownload -> stringResource(MR.strings.chapter_work_waiting_for_download)
    EntryChapterWorkStatus.Queued -> stringResource(queuedStatus)
    is EntryChapterWorkStatus.Working -> stringResource(workingStatus, status.progress.done, status.progress.total)
    is EntryChapterWorkStatus.Failed -> {
        val reason = failureText(status.failure)
        val progress = (status.failure as? EntryChapterWorkFailure.TranslationEngineFailed)?.progress
        if (progress == null) {
            stringResource(MR.strings.chapter_work_failed_reason, reason)
        } else {
            stringResource(MR.strings.chapter_work_failed_after_page, progress.done, progress.total, reason)
        }
    }
}

/** Why a chapter's work failed, on its own. */
@Composable
fun ChapterWorkPresentation.failureText(failure: EntryChapterWorkFailure): String =
    failureText(currentPlatformContext(), failure)

/** As above, for text put together outside a composition. */
fun ChapterWorkPresentation.failureText(context: PlatformContext, failure: EntryChapterWorkFailure): String =
    when (failure) {
        EntryChapterWorkFailure.DownloadFailed ->
            context.stringResource(MR.strings.chapter_work_failure_download_failed)
        EntryChapterWorkFailure.DownloadMissing ->
            context.stringResource(MR.strings.chapter_work_failure_download_missing)
        EntryChapterWorkFailure.SetupRequired ->
            context.stringResource(MR.strings.chapter_work_failure_setup_required)
        is EntryChapterWorkFailure.TranslationEngineFailed -> when (failure.failure.problem) {
            TranslationEngineProblem.ApiKeyRefused ->
                context.stringResource(MR.strings.chapter_work_failure_key_refused)
            TranslationEngineProblem.ApiKeyMissing ->
                context.stringResource(MR.strings.chapter_work_failure_key_missing)
            else -> failure.failure.message(context)
        }
        is EntryChapterWorkFailure.Error -> failure.message ?: context.stringResource(failedReason)
    }
