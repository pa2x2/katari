package app.katari.entry.interactions.runtime.usage

import kotlinx.coroutines.currentCoroutineContext
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer

/**
 * The response [fetch] gets, with the wait for it and each read of its body counted as waits of this [SourceWait]:
 * the time the site takes to send the bytes counts, and the time spent on them as they arrive, such as decoding,
 * doesn't.
 */
inline fun SourceWait.measureResponse(fetch: () -> Response): Response = measure(fetch).withBodyReadsTimed(this)

/** [measureResponse] for the [SourceWait] the calling coroutine carries, if any. */
suspend inline fun waitingOnSourceResponse(fetch: () -> Response): Response {
    val wait = currentCoroutineContext()[SourceWait] ?: return fetch()
    return wait.measureResponse(fetch)
}

/** Counts each request it passes on as [measureResponse] does, for a client whose every request goes to the source. */
fun SourceWait.interceptor(): Interceptor = Interceptor { chain -> measureResponse { chain.proceed(chain.request()) } }

@PublishedApi
internal fun Response.withBodyReadsTimed(wait: SourceWait): Response =
    newBuilder().body(TimedResponseBody(body, wait)).build()

private class TimedResponseBody(private val body: ResponseBody, wait: SourceWait) : ResponseBody() {
    private val source = object : ForwardingSource(body.source()) {
        override fun read(sink: Buffer, byteCount: Long): Long = wait.measure { super.read(sink, byteCount) }
    }.buffer()

    override fun contentType(): MediaType? = body.contentType()

    override fun contentLength(): Long = body.contentLength()

    override fun source(): BufferedSource = source

    override fun close() = body.close()
}
