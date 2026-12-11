package eu.kanade.tachiyomi.entry

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.katari.entry.interactions.download.EntryDownloadNotificationActions
import eu.kanade.tachiyomi.ui.main.MainActivity
import tachiyomi.core.common.Constants

class AppEntryDownloadNotificationActions : EntryDownloadNotificationActions {
    override fun openDownloadManager(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            action = Constants.SHORTCUT_DOWNLOADS
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
