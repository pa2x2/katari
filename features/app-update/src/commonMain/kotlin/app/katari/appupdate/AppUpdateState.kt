package app.katari.appupdate

import app.katari.appupdate.check.AvailableUpdate

data class AppUpdateState(
    val status: AppUpdateStatus = AppUpdateStatus.Idle,
    /** The update offered, kept through download, install and failures so the prompt can still show it. */
    val update: AvailableUpdate? = null,
    val sheetOpen: Boolean = false,
) {
    /** Whether there is an update to ask about, or an installed one to restart into. */
    val hasPrompt: Boolean
        get() = status is AppUpdateStatus.ReadyToRestart || (update != null && status != AppUpdateStatus.UpToDate)
}

sealed interface AppUpdateStatus {
    /** Nothing checked yet in this process. */
    data object Idle : AppUpdateStatus
    data object Checking : AppUpdateStatus
    data object UpToDate : AppUpdateStatus
    data object Available : AppUpdateStatus

    /** [progress] is 0–1, or null while the download size is unknown. */
    data class Downloading(val progress: Float?) : AppUpdateStatus

    /** Downloaded, waiting for the user to allow installs from Katari, which Android asks for. */
    data object NeedsPermission : AppUpdateStatus

    /** The system is replacing the app, which closes as the install ends. */
    data object Installing : AppUpdateStatus

    /**
     * The new version is put in place and made ready while the app runs on, as on desktop. [progress] is 0–1, or null
     * until it is known.
     */
    data class Preparing(val progress: Float?) : AppUpdateStatus

    /** [version] is installed and runs once the app starts again, as it does on desktop. */
    data class ReadyToRestart(val version: String) : AppUpdateStatus
    data class Failed(val error: AppUpdateError) : AppUpdateStatus
}
