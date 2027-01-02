package eu.kanade.tachiyomi.ui.download

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.download.EntryDownloadWait
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import eu.kanade.presentation.more.settings.screen.data.rememberStorageLocationPicker
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Says over the queue what its downloads wait for, with what gets them going now: this network once, or another storage
 * location. Shows nothing for what the person can do nothing about here, such as no connection.
 */
@Composable
internal fun DownloadQueueNotice(
    waitingFor: EntryDownloadWait,
    onAllowAnyNetwork: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (waitingFor) {
        EntryDownloadWait.Wifi -> NoticeCard(
            text = stringResource(waitingFor.label),
            detail = stringResource(platformPresentation.network.downloadsWaitForUnmeteredNote),
            tone = NoticeTone.Info,
            modifier = modifier,
            actionLabel = stringResource(platformPresentation.network.downloadOnMeteredAction),
            onAction = onAllowAnyNetwork,
        )
        EntryDownloadWait.StorageGone, EntryDownloadWait.StorageReadOnly -> {
            val gone = waitingFor == EntryDownloadWait.StorageGone
            NoticeCard(
                text = stringResource(
                    if (gone) MR.strings.downloads_storage_gone else MR.strings.downloads_storage_read_only,
                ),
                detail = stringResource(
                    if (gone) MR.strings.downloads_storage_gone_note else MR.strings.downloads_storage_read_only_note,
                ),
                tone = NoticeTone.Warning,
                modifier = modifier,
                actionLabel = stringResource(MR.strings.action_choose_folder),
                onAction = rememberStorageLocationPicker(),
            )
        }
        EntryDownloadWait.Network -> Unit
    }
}
