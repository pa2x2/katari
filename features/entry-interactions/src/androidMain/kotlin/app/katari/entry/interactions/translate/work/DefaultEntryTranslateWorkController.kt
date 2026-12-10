package app.katari.entry.interactions.translate.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import app.katari.entry.interactions.translate.work.EntryTranslateWorkController.Companion.WORK_NAME

internal class DefaultEntryTranslateWorkController(
    private val context: Context,
) : EntryTranslateWorkController {
    override fun start() {
        val request = OneTimeWorkRequestBuilder<EntryTranslateJob>()
            .addTag(WORK_NAME)
            .build()
        // Work arriving after the running worker's last check for more is picked up by the appended one.
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }
}
