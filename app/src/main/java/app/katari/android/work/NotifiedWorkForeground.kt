package app.katari.android.work

import android.content.pm.ServiceInfo
import androidx.work.ForegroundInfo
import app.katari.core.work.BackgroundRun
import app.katari.core.work.workmanager.WorkForeground
import app.katari.ui.notification.work.WorkNotices
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.notification.AndroidNotificationPoster

/** Work in the foreground shows what [WorkNotices] has for its kind. */
@Inject
class NotifiedWorkForeground(
    private val poster: AndroidNotificationPoster,
    private val notices: () -> WorkNotices,
) : WorkForeground {
    override suspend fun infoOf(kind: String, run: BackgroundRun): ForegroundInfo? {
        val (key, notification) = notices().of(kind, run.input) ?: return null
        return poster.foreground(key, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    override fun settle(info: ForegroundInfo) = poster.settle(info)
}
