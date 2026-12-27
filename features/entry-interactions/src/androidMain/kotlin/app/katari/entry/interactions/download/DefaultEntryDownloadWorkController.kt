package app.katari.entry.interactions.download

import android.content.Context
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import app.katari.entry.interactions.download.EntryDownloadWorkController.Companion.WORK_NAME
import kotlinx.coroutines.flow.MutableStateFlow

internal class DefaultEntryDownloadWorkController(
    private val context: Context,
) : EntryDownloadWorkController {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override val requested = MutableStateFlow(preferences.getBoolean(KEY_EXECUTION_REQUESTED, true))

    override fun start() {
        request(true)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<EntryDownloadJob>()
            .setConstraints(constraints)
            .addTag(WORK_NAME)
            .build()
        // Preserve requests arriving after the active worker has made its final idle check.
        // Appending also keeps active transfers intact; an empty successor simply drains no work.
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    override fun stop() {
        request(false)
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    override fun resumeIfRequested() {
        if (requested.value) start()
    }

    override fun forgetStop() = request(true)

    private fun request(going: Boolean) {
        preferences.edit(commit = true) { putBoolean(KEY_EXECUTION_REQUESTED, going) }
        requested.value = going
    }

    private companion object {
        const val PREFERENCES_NAME = "entry_download_execution"
        const val KEY_EXECUTION_REQUESTED = "requested"
    }
}
