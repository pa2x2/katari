package eu.kanade.tachiyomi.data.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import eu.kanade.tachiyomi.ui.main.MainActivity

/** Opens a backup destination's page from its notifications. */
object BackupNavigation {
    const val ACTION_OPEN_DESTINATION = "app.katari.action.OPEN_BACKUP_DESTINATION"
    const val EXTRA_DESTINATION = "app.katari.extra.BACKUP_DESTINATION"

    fun pendingIntent(context: Context, destinationId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_DESTINATION)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_DESTINATION, destinationId)
        return PendingIntent.getActivity(
            context,
            destinationId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
