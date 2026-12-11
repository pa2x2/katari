package app.katari.entry.interactions.download

import android.app.PendingIntent
import android.content.Context

interface EntryDownloadNotificationActions {
    fun openDownloadManager(context: Context): PendingIntent
}
