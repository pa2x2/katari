package tachiyomi.domain.library.service

/** Refreshes the details of every entry in the active profile's library, without their chapter lists. */
interface MetadataUpdateRunner {
    /** False when a refresh already runs, so none was started. */
    suspend fun startNow(): Boolean

    suspend fun stop()

    companion object {
        // Work queued under this name stays queued across app updates, so it never changes
        const val WORK_NAME = "MetadataUpdate"
    }
}
