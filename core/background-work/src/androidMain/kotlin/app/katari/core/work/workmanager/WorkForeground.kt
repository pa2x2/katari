package app.katari.core.work.workmanager

import androidx.work.ForegroundInfo
import app.katari.core.work.BackgroundRun

/** The notification work runs under while it is in the foreground. */
interface WorkForeground {
    /** What [run] of [kind] shows; null when work of that kind never goes to the foreground. */
    suspend fun infoOf(kind: String, run: BackgroundRun): ForegroundInfo?

    /**
     * Shows again what was posted in place of [info]'s notification since it was made: the service posts what it was
     * given a moment after it was asked to, over anything posted meanwhile. Called once it has.
     */
    fun settle(info: ForegroundInfo)
}
