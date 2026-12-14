package app.katari.model.engine.gpu

import app.katari.core.common.platform.PlatformFacility

/** How the app's processes end, as far as the platform tells. */
@PlatformFacility
interface ProcessEndings {
    val currentProcessId: Long

    /** Whether the process [processId] of this app crashed, rather than being ended or quitting. */
    fun crashed(processId: Long): Boolean

    /** Runs [action] when this process quits on its own, where the platform has such a quit. */
    fun onQuit(action: () -> Unit)
}
