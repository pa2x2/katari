package app.katari.core.platform.network

import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Why a request got no answer, told apart by what the person can do about it. */
sealed interface ConnectionProblem {
    data object Offline : ConnectionProblem

    /** @property host the site that didn't answer; null where neither the error nor the caller names it. */
    data class Unreachable(val host: String?) : ConnectionProblem

    data object TimedOut : ConnectionProblem
}

/**
 * The connection problem [error] says, or one behind it that it only repeats, as OkHttp calls and Rx rethrow theirs.
 * Null for any other error, and for one whose thrower put the problem in words of its own.
 *
 * @param requestedHost the site asked, for a request that isn't a source's, such as an extension store's: with it every
 * problem but [ConnectionProblem.Offline] is that this site can't be reached.
 */
fun NetworkConnectivity.connectionProblem(error: Throwable, requestedHost: String? = null): ConnectionProblem? {
    val problem = error.repeatedCauses().firstNotNullOfOrNull(Throwable::ownConnectionProblem) ?: return null
    val names = problem is ConnectionProblem.Unreachable && problem.host != null
    return when {
        !current().hasNetwork -> ConnectionProblem.Offline
        requestedHost != null && !names -> ConnectionProblem.Unreachable(requestedHost)
        else -> problem
    }
}

/** What this error itself, apart from its causes, says of the connection. Without the network's state, never [ConnectionProblem.Offline]. */
fun Throwable.ownConnectionProblem(): ConnectionProblem? = when (this) {
    is SocketTimeoutException -> ConnectionProblem.TimedOut
    // OkHttp's limit on a whole call; any other interruption is the app stopping the request itself
    is InterruptedIOException -> ConnectionProblem.TimedOut.takeIf { message == "timeout" }
    is UnknownHostException -> ConnectionProblem.Unreachable(message?.let(::unresolvedHost))
    is ConnectException, is NoRouteToHostException -> ConnectionProblem.Unreachable(message?.let(::refusingHost))
    is SocketException -> ConnectionProblem.Unreachable(host = null)
    else -> null
}

/** This error, then each cause for as long as the error around it says nothing of its own. */
fun Throwable.repeatedCauses(): Sequence<Throwable> = generateSequence(this) { error ->
    error.cause?.takeIf { cause ->
        error.message.isNullOrBlank() || error.message == cause.message || error.message == cause.toString()
    }
}

// Android names the host in quotes, the desktop's Java puts it first
private fun unresolvedHost(message: String): String? =
    (ANDROID_UNRESOLVED_HOST.find(message)?.groupValues?.get(1) ?: message.substringBefore(':')).takeIfHost()

private fun refusingHost(message: String): String? = REFUSING_HOST.find(message)?.let { match ->
    val (name, address) = match.destructured
    name.ifEmpty { address }.takeIfHost()
}

private fun String.takeIfHost(): String? = takeIf(HOST::matches)

private val ANDROID_UNRESOLVED_HOST = Regex("""host "([^"]+)"""")

// "Failed to connect to example.com/93.184.216.34:443", or "to /127.0.0.1:8080" for an address without a name
private val REFUSING_HOST = Regex("""connect to ([^/\s]*)/([^:\s]*)""")

private val HOST = Regex("""[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)+|localhost""")
