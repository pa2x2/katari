package app.katari.sync.client

import app.katari.sync.protocol.http.SyncHttp
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Cuts a device's calls short as a dropped connection would, and counts the pushes and file uploads that reached the
 * server.
 */
internal class CallCutter : Interceptor {
    /** While set, every call fails without reaching the server, as on a network with no way to it. */
    @Volatile
    var unreachable = false

    /** Pulls left before the next one fails without reaching the server; null lets every pull through. */
    @Volatile
    var pullsBeforeCut: Int? = null

    /** The next push reaches the server, but its answer never comes back. */
    @Volatile
    var loseNextPushAnswer = false

    /**
     * File parts sent before the next one stops halfway through its bytes, as a connection dropped mid-upload leaves
     * it; null lets every part through.
     */
    @Volatile
    var partsBeforeCut: Int? = null

    /** The next file download stops halfway through its bytes. */
    @Volatile
    var cutNextDownload = false

    /** A proxy in front of the server that refuses larger bodies with an error page of its own; null for none. */
    @Volatile
    var proxyTakes: Long? = null

    val pushes = AtomicInteger()
    val uploads = AtomicInteger()
    val uploadedBytes = AtomicLong()
    val downloadedBytes = AtomicLong()

    /** The next call to this path fails without reaching the server. */
    @Volatile
    var cutNext: String? = null

    private val held = ConcurrentHashMap<String, CountDownLatch>()

    /**
     * The next call to [path] waits, as on a server that took the connection and hasn't answered, until the returned
     * latch is counted down.
     */
    fun holdNext(path: String): CountDownLatch = CountDownLatch(1).also { held[path] = it }

    val client: OkHttpClient = OkHttpClient.Builder().addInterceptor(this).build()

    override fun intercept(chain: Interceptor.Chain): Response {
        if (unreachable) throw IOException("No route to the server")
        val path = chain.request().url.encodedPath
        cutNext?.takeIf { path.endsWith(it) }?.let {
            cutNext = null
            throw IOException("Connection dropped")
        }
        held.keys.firstOrNull { path.endsWith(it) }?.let { held.remove(it) }?.await()
        val body = chain.request().body
        proxyTakes?.takeIf { body != null && body.contentLength() > it }?.let {
            return Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(413)
                .message("Request Entity Too Large").body("<html></html>".toResponseBody("text/html".toMediaType()))
                .build()
        }
        if (chain.request().method == "PUT" && body != null && body.contentLength() > 0) {
            partsBeforeCut?.let { left ->
                partsBeforeCut = if (left == 0) null else left - 1
                if (left == 0) return chain.proceed(chain.request().newBuilder().put(HalfBody(body)).build())
            }
        }
        if (path.endsWith(SyncHttp.PULL)) {
            pullsBeforeCut?.let { left ->
                pullsBeforeCut = if (left == 0) null else left - 1
                if (left == 0) throw IOException("Connection dropped")
            }
        }
        val response = chain.proceed(chain.request())
        if (chain.request().method == "PUT") {
            uploads.incrementAndGet()
            uploadedBytes.addAndGet(body?.contentLength() ?: 0)
        }
        if (chain.request().method == "GET" && SyncHttp.FILES in path) {
            downloadedBytes.addAndGet(response.body.contentLength())
            if (cutNextDownload) {
                cutNextDownload = false
                downloadedBytes.addAndGet(-response.body.contentLength() / 2)
                return response.newBuilder().body(HalfAnswer(response.body)).build()
            }
        }
        if (path.endsWith(SyncHttp.PUSH)) {
            pushes.incrementAndGet()
            if (loseNextPushAnswer) {
                loseNextPushAnswer = false
                response.close()
                throw IOException("Connection dropped before the answer")
            }
        }
        return response
    }
}

private class HalfBody(private val whole: RequestBody) : RequestBody() {
    override fun contentType(): MediaType? = whole.contentType()

    override fun contentLength(): Long = whole.contentLength()

    override fun writeTo(sink: BufferedSink) {
        val bytes = Buffer().also(whole::writeTo)
        sink.write(bytes, bytes.size / 2)
        sink.flush()
        throw IOException("Connection dropped mid-upload")
    }
}

private class HalfAnswer(private val whole: ResponseBody) : ResponseBody() {
    override fun contentType(): MediaType? = whole.contentType()

    override fun contentLength(): Long = whole.contentLength()

    override fun source(): BufferedSource {
        var left = whole.contentLength() / 2
        return object : ForwardingSource(whole.source()) {
            override fun read(sink: Buffer, byteCount: Long): Long {
                if (left == 0L) throw IOException("Connection dropped mid-download")
                return super.read(sink, minOf(byteCount, left)).also { left -= it }
            }
        }.buffer()
    }
}
