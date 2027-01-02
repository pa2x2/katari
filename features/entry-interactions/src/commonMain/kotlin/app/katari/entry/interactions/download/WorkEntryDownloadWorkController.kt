package app.katari.entry.interactions.download

import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.WorkNetwork
import app.katari.entry.interactions.download.EntryDownloadWorkController.Companion.WORK_NAME
import kotlinx.coroutines.flow.Flow
import tachiyomi.core.common.preference.PlatformPreferenceFile
import tachiyomi.core.common.preference.PlatformPreferenceFiles
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/**
 * Runs the download queue as [BackgroundWork], online and one run after another. Whether the user last asked downloads
 * to go or to stop is kept across launches, so a queue restored at the next launch only goes on when they were going.
 */
internal class WorkEntryDownloadWorkController(
    private val work: BackgroundWork,
    preferenceStore: PreferenceStore,
    preferenceFiles: PlatformPreferenceFiles,
) : EntryDownloadWorkController {
    private val requestedPreference = preferenceStore.getBoolean(
        Preference.appStateKey("entry_download_execution_requested"),
        // What earlier Android versions kept, until the user starts or stops downloads again
        defaultValue = preferenceFiles.open(PlatformPreferenceFile.LEGACY_DOWNLOAD_EXECUTION)
            .getBoolean("requested", true)
            .get(),
    )

    override val requested: Flow<Boolean> = requestedPreference.changes()

    override fun start() {
        requestedPreference.set(true)
        // Requests arriving after the running pass has made its final check for more run after it. Appending also keeps
        // active transfers going; one with nothing left to download ends at once.
        work.enqueue(
            WORK_NAME,
            ExistingWorkPolicy.Append,
            BackgroundWorkRequest(kind = WORK_NAME, network = WorkNetwork.Any),
        )
    }

    override fun stop() {
        requestedPreference.set(false)
        work.cancel(WORK_NAME)
    }

    override fun resumeIfRequested() {
        if (requestedPreference.get()) start()
    }

    override fun forgetStop() = requestedPreference.set(true)
}
