package app.katari.entry.interactions.download

import app.katari.core.common.platform.PlatformFacility
import kotlinx.coroutines.flow.Flow

/** Owns the process-resilient execution lifetime for the shared download queue. */
@PlatformFacility
interface EntryDownloadWorkController {
    /** Whether the user last asked the queue to go rather than to stop, also while it waits to be able to. */
    val requested: Flow<Boolean>

    fun start()
    fun stop()

    /** Restores execution only when the last explicit user intent was to keep downloading. */
    fun resumeIfRequested() = Unit

    /** Ends what [stop] asked for once nothing is queued any more: what is added later isn't what the user stopped. */
    fun forgetStop()

    companion object {
        // Work queued under this name stays queued across app updates, so it never changes
        const val WORK_NAME = "EntryDownloader"
    }
}
