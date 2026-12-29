package app.katari.core.common.network

import okhttp3.Interceptor
import okhttp3.Response
import java.io.Closeable
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Hosts that exist only inside the app. Code that makes a response itself, such as an extension that decrypts its own
 * streams, opens one and hands out links to it; everything that loads through the app's clients then gets that code's
 * answer, without a connection or a local server other apps could read. The names are under `.localhost`, which never
 * leads off the device, so a client without this interceptor can't send one anywhere.
 */
object InProcessHosts : Interceptor {

    private val answers = ConcurrentHashMap<String, Interceptor>()

    /** A host whose requests, and those to its subdomains, [answer] gets until it is closed. */
    fun open(answer: Interceptor): InProcessHost {
        // Not guessable, as every extension's client carries this interceptor
        val name = "${UUID.randomUUID()}$SUFFIX"
        answers[name] = answer
        return InProcessHost(name) { answers.remove(name) }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val host = chain.request().url.host
        if (!host.endsWith(SUFFIX)) return chain.proceed(chain.request())
        val name = host.removeSuffix(SUFFIX).substringAfterLast('.') + SUFFIX
        val answer = answers[name]
            ?: throw InProcessHostException("What served this link was unloaded")
        return answer.intercept(chain)
    }

    private const val SUFFIX = ".in-process.localhost"
}

class InProcessHost internal constructor(val name: String, private val onClose: () -> Unit) : Closeable {
    override fun close() = onClose()
}

/**
 * What answers for an [InProcessHost] failed. Unlike a host's status or a network failure, it doesn't say whether asking
 * again could help.
 */
class InProcessHostException(message: String?, cause: Exception? = null) : IOException(message, cause) {
    constructor(cause: Exception) : this(cause.message, cause)
}
