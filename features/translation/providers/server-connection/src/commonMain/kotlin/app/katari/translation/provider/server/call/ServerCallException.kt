package app.katari.translation.provider.server.call

/** A call to a translation server gave no usable answer. It never carries what was sent or what was answered. */
class ServerCallException(
    val failure: ServerCallFailure,
    cause: Throwable? = null,
) : Exception(
    when (failure) {
        ServerCallFailure.Connection -> "Translation server connection failed"
        ServerCallFailure.TimedOut -> "Translation server didn't answer in time"
        is ServerCallFailure.Status -> "Translation server answered with status ${failure.code}"
        ServerCallFailure.InvalidAnswer -> "Translation server returned an invalid answer"
    },
    cause,
)

sealed interface ServerCallFailure {
    /** The server was not reached, or the connection ended before its answer was read. */
    data object Connection : ServerCallFailure

    /** The server's answer took longer than the call was given. */
    data object TimedOut : ServerCallFailure

    /**
     * The server answered with the HTTP status [code] instead of what it was asked for. [aboutApiKey] is whether the
     * answer spoke of an API key, for servers that ask for one with a status that has other causes too.
     */
    data class Status(val code: Int, val aboutApiKey: Boolean = false) : ServerCallFailure

    /** The server's answer is not what its API describes. */
    data object InvalidAnswer : ServerCallFailure

    companion object {
        /** The HTTP status of a server that limits how often it is asked. */
        internal const val TOO_MANY_REQUESTS = 429
    }
}
