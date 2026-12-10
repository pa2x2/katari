package tachiyomi.domain.backup.service

import app.katari.core.common.platform.PlatformFacility
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.work.WorkBackoff
import kotlin.time.Duration.Companion.minutes

@PlatformFacility
interface BackupCreateSchedule {
    /** False where the platform doesn't back up on its own; the backup settings then hide the automatic backup rows. */
    val isAutomaticBackupOffered: Boolean

    /**
     * Schedules automatic backups at the backup interval, or cancels them when it is 0.
     *
     * @param prefInterval the interval when its preference is about to change and doesn't hold it yet.
     */
    suspend fun setupTask(prefInterval: Int? = null)

    /** Backs up into [target] now, unless a backup the user started still runs. */
    fun startNow(target: BackupTarget, options: BackupOptions)

    suspend fun isManualBackupRunning(): Boolean

    /**
     * Runs the destination's delivery: its own background work, which retries on its own schedule until what waits
     * for the destination got there, so one destination never holds up another. [needsNetwork] makes it wait for one.
     */
    fun deliver(destinationId: String, needsNetwork: Boolean)

    companion object {
        // Work queued under these names stays queued across app updates, so they never change
        const val AUTOMATIC_WORK_NAME = "BackupCreator"
        const val MANUAL_WORK_NAME = "$AUTOMATIC_WORK_NAME:manual"

        /** What every destination's delivery work goes by; each one's own name adds the destination. */
        const val DELIVERY_WORK_NAME = "BackupDelivery"

        /** How long automatic backups and deliveries wait before they run again after failing. */
        val BACKOFF = WorkBackoff(initialDelay = 10.minutes)

        fun deliveryWorkName(destinationId: String): String = "$DELIVERY_WORK_NAME:$destinationId"
    }
}
