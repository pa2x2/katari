package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Devices
import app.katari.presentation.kit.button.DownloadFailureTexts
import app.katari.presentation.kit.button.DownloadIndicator
import app.katari.presentation.kit.button.DownloadIndicatorAction
import app.katari.presentation.kit.button.DownloadIndicatorMenuItem
import app.katari.presentation.kit.button.DownloadIndicatorState
import app.katari.presentation.kit.button.DownloadedShare
import app.katari.presentation.kit.sheet.popoverAnchor
import app.katari.presentation.kit.sheet.rememberPopoverAnchor
import app.katari.sync.ui.download.DownloadElsewhereRequest
import app.katari.sync.ui.download.LocalDownloadElsewhere
import app.katari.sync.ui.download.label
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.entry.chapterwork.ChapterRowWork
import eu.kanade.presentation.entry.chapterwork.chapterWorkActions
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

enum class ChapterDownloadAction {
    START,
    START_NOW,
    RETRY,
    CANCEL,
    DELETE,
}

/**
 * A chapter's or group's download button. Its menu adds each kind of background [work] on them, and asking
 * another device of the account to download them ([downloadElsewhere]) on a screen that offers it. A group gives
 * [downloadedShareProvider] so that its ring shows each of its chapters. [downloadFailureProvider] says why the
 * download failed, or why a group's did.
 */
@Composable
fun EntryChapterDownloadIndicator(
    enabled: Boolean,
    downloadStateProvider: () -> EntryDownloadState,
    downloadProgressProvider: () -> Int,
    onClick: ((ChapterDownloadAction) -> Unit)?,
    modifier: Modifier = Modifier,
    work: List<ChapterRowWork> = emptyList(),
    downloadElsewhere: DownloadElsewhereRequest? = null,
    downloadedShareProvider: () -> DownloadedShare? = { null },
    downloadFailureProvider: () -> String? = { null },
) {
    if (onClick == null) return

    val workMenuItems = work.flatMap { kind ->
        chapterWorkActions(downloadStateProvider(), kind.status).map { action ->
            DownloadIndicatorMenuItem(stringResource(kind.presentation.actionLabel(action)), kind.presentation.icon) {
                kind.onAction(action)
            }
        }
    }
    val anchor = rememberPopoverAnchor()
    val elsewhere = LocalDownloadElsewhere.current
    val elsewhereMenuItems = listOfNotNull(
        downloadElsewhere?.let { request ->
            elsewhere?.offer(request.entryIds)?.let { offer ->
                DownloadIndicatorMenuItem(offer.label(), MaterialSymbols.Rounded.Devices) {
                    elsewhere.open(request, anchor)
                }
            }
        },
    )
    val menuItems = workMenuItems + elsewhereMenuItems
    val damagedReason = stringResource(MR.strings.download_damaged)
    DownloadIndicator(
        enabled = enabled,
        modifier = modifier.popoverAnchor(anchor),
        menuItems = menuItems,
        notDownloadedMenuItems = menuItems,
        downloadStateProvider = {
            when (downloadStateProvider()) {
                EntryDownloadState.NOT_DOWNLOADED -> DownloadIndicatorState.NOT_DOWNLOADED
                EntryDownloadState.QUEUE -> DownloadIndicatorState.QUEUE
                EntryDownloadState.DOWNLOADING -> DownloadIndicatorState.DOWNLOADING
                EntryDownloadState.DOWNLOADED -> DownloadIndicatorState.DOWNLOADED
                EntryDownloadState.ERROR -> DownloadIndicatorState.ERROR
                EntryDownloadState.KEPT -> DownloadIndicatorState.KEPT
                EntryDownloadState.DAMAGED -> DownloadIndicatorState.DAMAGED
            }
        },
        downloadProgressProvider = downloadProgressProvider,
        downloadedShareProvider = downloadedShareProvider,
        failureReasonProvider = {
            if (downloadStateProvider() == EntryDownloadState.DAMAGED) damagedReason else downloadFailureProvider()
        },
        failureTexts = downloadFailureTexts(isGroup = downloadedShareProvider() != null),
        startContentDescription = stringResource(MR.strings.action_download),
        errorContentDescription = stringResource(MR.strings.error),
        queuedContentDescription = stringResource(MR.strings.download_state_queued),
        downloadingContentDescription = stringResource(MR.strings.download_state_downloading),
        downloadedContentDescription = stringResource(MR.strings.label_downloaded),
        partlyDownloadedContentDescription = { share ->
            stringResource(MR.strings.download_state_partly_downloaded, share.downloaded, share.total)
        },
        startNowText = stringResource(MR.strings.action_start_downloading_now),
        cancelText = stringResource(MR.strings.action_cancel),
        deleteText = stringResource(deleteDownloadsLabel(several = downloadedShareProvider() != null)),
        deleteDownloadedText = stringResource(MR.strings.delete_downloaded),
        onClick = {
            onClick(
                when (it) {
                    DownloadIndicatorAction.START -> ChapterDownloadAction.START
                    DownloadIndicatorAction.START_NOW -> ChapterDownloadAction.START_NOW
                    DownloadIndicatorAction.RETRY -> ChapterDownloadAction.RETRY
                    DownloadIndicatorAction.CANCEL -> ChapterDownloadAction.CANCEL
                    DownloadIndicatorAction.DELETE -> ChapterDownloadAction.DELETE
                },
            )
        },
    )
}

internal fun deleteDownloadsLabel(several: Boolean): StringResource =
    if (several) MR.strings.delete_downloads else MR.strings.action_delete_download

@Composable
private fun downloadFailureTexts(isGroup: Boolean) = DownloadFailureTexts(
    retry = stringResource(if (isGroup) MR.strings.action_retry_failed else MR.strings.action_retry),
    cancel = stringResource(if (isGroup) MR.strings.action_cancel_failed else MR.strings.action_cancel_download),
    downloadRest = stringResource(MR.strings.action_download_rest),
    downloadAgain = stringResource(MR.strings.action_download_again),
    failedShare = { share -> stringResource(MR.strings.download_state_partly_failed, share.failed, share.total) },
)
