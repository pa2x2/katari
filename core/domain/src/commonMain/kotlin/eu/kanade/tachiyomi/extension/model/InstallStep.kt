package eu.kanade.tachiyomi.extension.model

import app.katari.core.platform.network.ConnectionProblem

sealed interface InstallStep {
    data object Idle : InstallStep
    data object Pending : InstallStep
    data object Downloading : InstallStep
    data object Installing : InstallStep

    /** The system's own prompt asks the user to confirm the install, which they may have left without answering. */
    data object AwaitingConfirmation : InstallStep

    /** Its code is being converted to run on a platform that can't run an apk's directly. */
    data object Converting : InstallStep
    data object Installed : InstallStep
    data object RequiresUserAction : InstallStep

    /**
     * [message] says what went wrong; [stackTrace] is there when an exception did. [connection] is why the download got
     * no answer, null for any other failure.
     */
    data class Error(
        val message: String,
        val stackTrace: String? = null,
        val connection: ConnectionProblem? = null,
    ) : InstallStep {
        companion object {
            fun from(e: Throwable, connection: ConnectionProblem? = null): Error {
                val root = generateSequence(e) { it.cause }.last()
                return Error(
                    message = root.message ?: root::class.simpleName.orEmpty(),
                    stackTrace = e.stackTraceToString(),
                    connection = connection,
                )
            }
        }
    }

    fun isCompleted(): Boolean {
        return this == Installed || this == RequiresUserAction || this is Error || this == Idle
    }
}
