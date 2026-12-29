package eu.kanade.tachiyomi.source.aniyomi.playback

import app.katari.core.common.network.InProcessHost
import app.katari.core.common.network.InProcessHostException
import app.katari.core.common.network.InProcessHosts
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.MPVStreamable
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Serves the `okhttp://` links an extension opens itself (extensions-lib 18). Aniyomi's mpv asks the extension for them;
 * here they become links to a host inside the app, so both players, the stream type probe and downloads load them like
 * any other. A link's authority, whose user info extensions keep notes of their own in, becomes a subdomain and the rest
 * stays as it is, so relative links in a playlist lead back to the extension too.
 */
internal class AniyomiStreamHost(private val source: AnimeSource) : AutoCloseable {

    private var opened: StreamLinks? = null
    private var closed = false

    /** [url] as a link the app's clients load, or [url] itself when it isn't one the extension opens. */
    fun link(url: String): String {
        val streamLink = STREAM_LINK.matchAt(url, 0) ?: return url
        val links = links() ?: return url
        return links.link(streamLink) + url.substring(streamLink.range.last + 1)
    }

    @Synchronized
    private fun links(): StreamLinks? {
        if (closed) return null
        opened?.let { return it }
        val factory = (source as? AnimeHttpSource)?.createMPVStreamFactory() ?: return null
        return StreamLinks(factory).also { opened = it }
    }

    @Synchronized
    override fun close() {
        closed = true
        opened?.host?.close()
        opened = null
    }

    private class StreamLinks(private val openStream: (String) -> MPVStreamable) : Interceptor {
        val host: InProcessHost = InProcessHosts.open(this)

        // A subdomain is its authority's position here, as an authority needn't be a valid name itself
        private val authorities = mutableListOf<String>()

        fun link(streamLink: MatchResult): String {
            val authority = streamLink.groupValues[1]
            val index = synchronized(authorities) {
                authorities.indexOf(authority).takeIf { it >= 0 } ?: authorities.size.also { authorities += authority }
            }
            return "https://$index.${host.name}"
        }

        private fun streamUri(link: HttpUrl): String {
            val index = link.host.removeSuffix(".${host.name}").toIntOrNull()
            val authority = synchronized(authorities) { index?.let(authorities::getOrNull) }
                ?: throw InProcessHostException("No stream at $link")
            return buildString {
                append("okhttp://").append(authority).append(link.encodedPath)
                link.encodedQuery?.let { append('?').append(it) }
                link.encodedFragment?.let { append('#').append(it) }
            }
        }

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val call = chain.call()
            val uri = streamUri(request.url)
            return try {
                open(uri, call).answer(request) { playlist -> STREAM_LINK.replace(playlist, ::link) }
            } catch (e: InProcessHostException) {
                // A range past the end fails like anything else, but players need to know that they reached the end
                val start = request.range?.first ?: 0L
                val size = if (start > 0 && !call.isCanceled()) sizeOf(uri, call) else null
                if (size == null || start < size) throw e
                rangeNotSatisfiable(request, size)
            }
        }

        private fun open(uri: String, call: Call): MPVStreamable {
            val stream = streaming { openStream(uri) }
            call.addEventListener(
                object : EventListener() {
                    override fun canceled(call: Call) = stream.cancelQuietly()
                },
            )
            // The call may have been cancelled before it had the listener
            if (call.isCanceled()) stream.cancelQuietly()
            return stream
        }

        // Whoever cancels the call, such as a player that is closing, doesn't expect it to fail
        private fun MPVStreamable.cancelQuietly() {
            val _ = runCatching { cancel() }
        }

        private fun sizeOf(uri: String, call: Call): Long? = try {
            val stream = open(uri, call)
            try {
                streaming { stream.size() }.takeIf { it >= 0 }
            } finally {
                stream.close()
            }
        } catch (_: InProcessHostException) {
            null
        }
    }

    private companion object {
        // In a playlist an authority without a path ends at a quote, a tag or the end of the line
        val STREAM_LINK = Regex("""okhttp://([^/?#"'<>\s]+)""")
    }
}
