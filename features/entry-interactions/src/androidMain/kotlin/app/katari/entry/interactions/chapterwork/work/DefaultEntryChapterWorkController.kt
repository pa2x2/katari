package app.katari.entry.interactions.chapterwork.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkController.Companion.WORK_NAME

internal class DefaultEntryChapterWorkController(
    private val context: Context,
) : EntryChapterWorkController {
    override fun start() {
        val request = OneTimeWorkRequestBuilder<EntryChapterWorkJob>()
            .addTag(WORK_NAME)
            .build()
        // Work arriving after the running worker's last check for more is picked up by the appended one.
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }
}
