package eu.kanade.tachiyomi.ui.download

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryDownloadFailure
import dev.zacsweers.metro.Inject
import tachiyomi.domain.source.service.SourceErrorMessages
import tachiyomi.i18n.platform.stringResource

/** Words why a download failed, the same on its chapter's row, in the queue and in the notification. */
@Inject
class DownloadFailureMessages(private val sourceErrors: SourceErrorMessages) {
    fun message(context: PlatformContext, failure: EntryDownloadFailure): String = when (failure) {
        is EntryDownloadFailure.Known -> context.stringResource(failure.reason)
        is EntryDownloadFailure.Raised -> sourceErrors.message(context, failure.error, failure.sourceId)
    }
}
