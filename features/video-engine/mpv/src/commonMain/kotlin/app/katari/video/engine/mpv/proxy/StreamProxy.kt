package app.katari.video.engine.mpv.proxy

import app.katari.video.engine.dash.UnsupportedDashManifestException
import app.katari.video.engine.dash.routeDashManifest
import app.katari.video.engine.mpv.proxy.hls.FetchedPlaylist
import app.katari.video.engine.mpv.proxy.hls.HlsVariantPick
import app.katari.video.engine.mpv.proxy.hls.HlsVariantSet
import app.katari.video.engine.mpv.proxy.hls.isHlsPlaylist
import app.katari.video.engine.mpv.proxy.hls.loadHlsVariantSets
import app.katari.video.engine.mpv.proxy.hls.parseHlsMasterPlaylist
import app.katari.video.engine.mpv.proxy.hls.rewriteHlsPlaylist
import app.katari.video.engine.mpv.quality.MpvBandwidthMeter
import app.katari.video.engine.mpv.tracks.MpvExternalSubtitle
import app.katari.video.engine.spi.loading.VideoRequestHeaders
import app.katari.video.engine.spi.loading.resolvedRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import logcat.LogPriority
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import tachiyomi.core.common.util.system.logcat
import java.io.BufferedInputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicReference

/**
 * The one way mpv reaches a stream: a loopback HTTP server for one playback, so every request goes through Katari's
 * OkHttp client with the same headers ExoPlayer sends ([VideoRequestHeaders]), cookies and Cloudflare handling
 * included, and downloaded episodes are read through [localMedia]. mpv's own HTTP stack can do neither.
 *
 * It listens on 127.0.0.1 only, on a random port, and answers only paths that start with an unguessable token.
 * Playlists and manifests are rewritten so their references come back here ([rewriteHlsPlaylist],
 * [routeDashManifest]). The variants of the stream's HLS master playlist that can switch at any segment reach mpv as
 * one per set, whose segments the proxy serves from the variant chosen for each ([variantSets]). A request the network
 * or the host fails for now is made again while mpv waits ([UpstreamCalls]), as is the rest of a body the host stops
 * sending partway ([relayRest]), and the player hears of media that fails ([onMediaLost]). The stream's latest upstream
 * failure is kept as [latestStreamFailure], which tells the engine why mpv stopped and whether the end it reached is
 * the stream's. It runs until [close].
 */
internal class StreamProxy(
    private val localMedia: LocalMediaFiles,
    client: OkHttpClient,
    stream: VideoStream,
    private val headers: VideoRequestHeaders,
    private val bandwidthMeter: MpvBandwidthMeter,
    /** How far ahead of the playback position mpv has buffered, which Auto's choice of a segment's variant weighs. */
    private val bufferedAheadMs: () -> Long,
    /** What the player asks to play from a set of variants now; asked for every segment. */
    private val variantPick: (HlsVariantSet) -> HlsVariantPick,
    private val relayLog: RelayLog,
    /**
     * Called on a proxy thread when the stream's or an audio track's request that mpv waited for failed: the host
     * refused it, or the network or the host failed it until the time to answer ran out. FFmpeg goes on without what
     * it asked for, so playback would skip a stretch. An audio track's failure comes with its position among the
     * stream's external ones, since playback skips nothing while that track doesn't play.
     */
    private val onMediaLost: (UpstreamFailure, externalAudio: Int?) -> Unit,
) : Closeable {

    // Grows as subtitles join the playing stream, so an index once given names its subtitle for good. Read on the
    // proxy's threads.
    private val subtitles = CopyOnWriteArrayList<VideoSubtitle>()
    private val audioTracks = stream.audioTracks

    // What the stream and its audio tracks are, as the host found out before playing: a manifest served as text/plain
    // under a name without .mpd would otherwise reach mpv unrewritten, with its segments bypassing the proxy.
    private val declaredManifests: Map<Pair<HeaderSet, HttpUrl>, ManifestKind> = buildMap {
        stream.type.manifestKind()?.let { kind ->
            stream.resolvedRequest.url.toHttpUrlOrNull()?.let { put(HeaderSet.Stream to it, kind) }
        }
        audioTracks.forEachIndexed { index, track ->
            val kind = track.type.manifestKind() ?: return@forEachIndexed
            track.request.url.toHttpUrlOrNull()?.let { put(HeaderSet.Audio(index) to it, kind) }
        }
    }
    private val server = ServerSocket(0, BACKLOG, InetAddress.getByName(LOOPBACK))
    private val routes = ProxyRoutes(server.localPort, newToken())
    private val executor: ExecutorService = Executors.newCachedThreadPool { task ->
        Thread(task, "mpv-stream-proxy").apply { isDaemon = true }
    }
    private val sockets = ConcurrentHashMap.newKeySet<Socket>()
    private val upstreamCalls = UpstreamCalls(client)

    @Volatile
    private var closed = false

    private val streamFailure = AtomicReference<StreamFailure?>(null)

    /** Subtitles and external audio tracks that fail don't count: playback goes on without them. */
    val latestStreamFailure: StreamFailure? get() = streamFailure.get()

    /** The sets of the stream's HLS variants the proxy switches between, once mpv opened the master playlist. */
    @Volatile
    var variantSets: List<HlsVariantSet> = emptyList()
        private set

    @Volatile
    private var variantSetPlaylists: List<String> = emptyList()

    /** The stream is on the device, such as a downloaded episode, so its loading says nothing of the network. */
    val playsLocally: Boolean = schemeOf(stream.resolvedRequest.url)?.lowercase() in LOCAL_SCHEMES

    /** What mpv opens for the stream. */
    val streamUrl: String = proxied(stream.resolvedRequest.url, HeaderSet.Stream)

    /** What mpv opens for [subtitle], one of the stream's external subtitles, the same each time it is asked. */
    @Synchronized
    fun externalSubtitle(subtitle: VideoSubtitle): MpvExternalSubtitle {
        val index = subtitles.indexOf(subtitle).takeIf { it >= 0 } ?: subtitles.size.also { subtitles += subtitle }
        return MpvExternalSubtitle(index, proxied(subtitle.request.url, HeaderSet.Subtitle(index)), subtitle)
    }

    /** What mpv opens for each external audio track, in the order of the tracks given. */
    val audioUrls: List<String> = audioTracks.mapIndexed { index, track ->
        proxied(track.request.url, HeaderSet.Audio(index))
    }

    init {
        executor.execute(::accept)
    }

    override fun close() {
        closed = true
        val _ = runCatching { server.close() }
        upstreamCalls.close()
        sockets.forEach { val _ = runCatching { it.close() } }
        executor.shutdownNow()
    }

    private fun proxied(url: String, headerSet: HeaderSet): String {
        return when (schemeOf(url)?.lowercase()) {
            "http", "https" -> url.toHttpUrlOrNull()?.let { routes.remote(headerSet, it) } ?: url
            in LOCAL_SCHEMES -> routes.local(headerSet, url, localMedia.name(url))
            // Anything else (rtmp, rtsp…) is left to mpv, which verifies TLS itself.
            else -> url
        }
    }

    private fun accept() {
        while (!closed) {
            val socket = try {
                server.accept()
            } catch (_: IOException) {
                break
            }
            sockets += socket
            executor.execute {
                val output = MpvConnectionOutput(socket.getOutputStream())
                try {
                    serve(socket, output)
                } catch (e: IOException) {
                    // mpv closed the connection, for example to seek.
                    if (!closed) relayLog.connectionBroke(output.lastBody, e)
                } finally {
                    sockets -= socket
                    val _ = runCatching { socket.close() }
                }
            }
        }
    }

    private fun serve(socket: Socket, output: MpvConnectionOutput) {
        val input = BufferedInputStream(socket.getInputStream())
        while (!closed) {
            val request = ProxyRequest.read(input) ?: return
            val mpvWaits = { mpvWaits(socket, input) }
            val keepAlive = when (val target = routes.parse(request.path, request.query)) {
                null -> {
                    output.writeText(404, "Not Found", "text/plain", "", keepAlive = false)
                    false
                }
                is ProxyTarget.Remote -> serveRemote(request, target, output, mpvWaits)
                is ProxyTarget.Local -> serveLocal(request, target, output)
                is ProxyTarget.VariantSet -> serveVariantSet(request, target, output, mpvWaits)
            }
            output.flush()
            if (!keepAlive || !request.keepAlive) {
                awaitMpvClose(socket, input)
                return
            }
        }
    }

    /**
     * Ends what the proxy sends on [socket] and holds the socket until mpv closes its end. The last response can still
     * sit unread in the socket's buffers, as it does while playback is paused mid-segment, and Linux discards a closed
     * socket's unsent data once the reader hasn't read for some minutes, so mpv would get the segment cut short.
     */
    private fun awaitMpvClose(socket: Socket, input: InputStream) {
        socket.shutdownOutput()
        try {
            do {
                val read = input.read()
            } while (read >= 0)
        } catch (_: IOException) {
            // mpv reset the connection instead of closing it, as it does when it stops reading a body to seek.
        }
    }

    /**
     * Whether mpv still waits for the answer on [socket]. It sends nothing more while it waits, so a read that times out
     * finds it waiting, and the end of the connection finds it gone: mpv closes it once it stops or loads another file.
     */
    private fun mpvWaits(socket: Socket, input: BufferedInputStream): Boolean = try {
        socket.soTimeout = 1
        input.mark(1)
        val read = input.read()
        if (read >= 0) input.reset()
        read >= 0
    } catch (_: SocketTimeoutException) {
        true
    } catch (_: IOException) {
        false
    } finally {
        val _ = runCatching { socket.soTimeout = 0 }
    }

    /** Returns whether the connection can take another request. */
    private fun serveRemote(
        request: ProxyRequest,
        target: ProxyTarget.Remote,
        output: MpvConnectionOutput,
        mpvWaits: () -> Boolean,
    ): Boolean = upstreamCalls.answerMpv(
        upstreamRequest(target.url, target.headers, request.headers["range"], head = request.method == "HEAD"),
        mpvWaits,
        unanswered = { failed(target.headers, it, output) },
    ) { response ->
        response.use { relay(request, target, it, output, mpvWaits) }
    } ?: false

    /**
     * Answers mpv that its request for [headers] failed; returns false, as the connection is done. FFmpeg goes on
     * without media that fails, so the player hears of the stream's and its audio tracks' failures ([onMediaLost]).
     */
    private fun failed(headers: HeaderSet, failure: UpstreamFailure, output: MpvConnectionOutput): Boolean {
        recordFailure(headers, failure)
        mediaLost(headers, failure)
        output.writeText(BAD_GATEWAY, "Bad Gateway", "text/plain", "", keepAlive = false)
        return false
    }

    private fun relay(
        request: ProxyRequest,
        target: ProxyTarget.Remote,
        response: Response,
        output: MpvConnectionOutput,
        mpvWaits: () -> Boolean,
    ): Boolean {
        val url = target.url.toString()
        if (response.code == RANGE_NOT_SATISFIABLE) {
            // A range past the end of the file, which FFmpeg takes as the end rather than as media it lost.
            output.writeText(response.code, response.message, "text/plain", "", keepAlive = false)
            return false
        }
        if (!response.isSuccessful) return failed(target.headers, UpstreamFailure.Status(url, response.code), output)
        val contentType = response.header("Content-Type")
        val manifest = declaredManifests[target.headers to target.url]
            ?: manifestKind(target.url.encodedPath, contentType)
            ?: response.sniffHlsPlaylist()
        if (manifest != null && request.method != "HEAD") {
            val text = try {
                response.decoded(response.body.source()).asResponseBody(response.body.contentType()).string()
            } catch (e: IOException) {
                recordFailure(target.headers, UpstreamFailure.of(url, e))
                output.writeText(502, "Bad Gateway", "text/plain", "", keepAlive = false)
                return false
            }
            val finalUrl = response.request.url
            val rewritten = when (manifest) {
                ManifestKind.Hls -> withVariantSets(target, finalUrl, text) ?: rewriteHlsPlaylist(text) { reference ->
                    routes.remoteReference(target.headers, finalUrl, reference)
                }
                ManifestKind.Dash -> try {
                    routeDashManifest(text, finalUrl) { url -> routes.remoteReference(target.headers, url) }
                } catch (_: UnsupportedDashManifestException) {
                    // Not a manifest after all, such as an error page: mpv reports what it got.
                    text
                }
            }
            output.writeText(200, "OK", contentType ?: manifest.contentType, rewritten, keepAlive = true)
            return true
        }

        return relayBody(
            request,
            target.headers,
            url,
            response,
            output,
            response.code,
            response.message,
            response.header("Content-Range"),
            mpvWaits,
        )
    }

    /**
     * Relays [response]'s body, with [code] and [contentRange] as the client's view of it, and the rest of it if the
     * host stops sending partway ([relayRest]). [url] is what was asked for, which a failure is reported under.
     */
    private fun relayBody(
        request: ProxyRequest,
        headers: HeaderSet,
        url: String,
        response: Response,
        output: MpvConnectionOutput,
        code: Int,
        reason: String,
        contentRange: String?,
        mpvWaits: () -> Boolean,
    ): Boolean {
        val length = response.body.contentLength()
        output.writeHead(
            code,
            reason,
            buildList {
                response.header("Content-Type")?.let { add("Content-Type" to it) }
                response.header("Content-Encoding")?.let { add("Content-Encoding" to it) }
                if (length >= 0) add("Content-Length" to length.toString())
                contentRange?.let { add("Content-Range" to it) }
                add("Accept-Ranges" to (response.header("Accept-Ranges") ?: "bytes"))
                add("Connection" to if (length >= 0) "keep-alive" else "close")
            },
        )
        if (request.method == "HEAD") return length >= 0
        val body = RelayedBody(headers, response.request.url.pathSegments.last(), length)
        if (!readAhead(body, output) { buffer -> relayRest(response, body, url, buffer, mpvWaits) }) return false
        mediaServed(headers)
        return length >= 0
    }

    /**
     * Runs [read], which reads [body] from the host into a [RelayBuffer], while another thread writes it to mpv, and
     * returns what [read] returned once mpv got all it read. When [read] throws, mpv still gets what it read first.
     *
     * A body of up to [WHOLE_BODY_BYTES], such as a segment, is read whole as soon as mpv asks for it, as ExoPlayer
     * loads a chunk, however slowly mpv takes it. A longer one, such as a progressive file, is read up to
     * [READ_AHEAD_BYTES] ahead of mpv, so a seek, which drops it, wastes little.
     */
    private fun readAhead(body: RelayedBody, output: MpvConnectionOutput, read: (RelayBuffer) -> Boolean): Boolean {
        output.lastBody = body
        val buffer = RelayBuffer(if (body.expected in 1..WHOLE_BODY_BYTES) body.expected else READ_AHEAD_BYTES)
        try {
            executor.execute { buffer.drainTo(output, body) }
        } catch (_: RejectedExecutionException) {
            throw IOException("The stream proxy closed")
        }
        return try {
            read(buffer)
        } finally {
            buffer.end()
            buffer.awaitDrained()
        }
    }

    /**
     * Reads [response]'s body into [buffer] as the rest of [body], and asks the host for what is still missing
     * ([restRequest]) whenever it stops sending partway, for as long as mpv waits for it: FFmpeg would skip the segment
     * cut short. Returns whether all of [body] was read, false once the proxy closed. When the rest can't be had, the
     * body is [lost].
     *
     * The bandwidth meter times the reads until [buffer] first waited for room: after that they return what piled up
     * while mpv caught up.
     */
    private fun relayRest(
        response: Response,
        body: RelayedBody,
        url: String,
        buffer: RelayBuffer,
        mpvWaits: () -> Boolean,
    ): Boolean {
        val before = body.received
        val measured = { read: () -> Int -> if (buffer.waitedForRoom) read() else bandwidthMeter.measure(read) }
        val cut = copy(response.body.byteStream(), body, measured, buffer::put) ?: run {
            if (relayLog.sourceEnded(body)) return true
            IOException("The host ended the body early")
        }
        if (closed) return false
        val rest = response.restRequest(body.received - before) ?: lost(body, UpstreamFailure.of(url, cut))
        logcat(LogPriority.INFO) { "mpv stream proxy: asking for the rest of $body: $cut" }
        return upstreamCalls.answerMpv(
            rest,
            mpvWaits,
            unanswered = { lost(body, it) },
            mpvWaitsSinceNanos = body.copiedAtNanos,
        ) { resumed ->
            resumed.use {
                if (!it.continues(rest)) lost(body, UpstreamFailure.of(url, cut))
                relayRest(it, body, url, buffer, mpvWaits)
            }
        } ?: throw IOException("mpv stopped waiting for the rest of $body")
    }

    /**
     * The rest of [body] couldn't be had: like media mpv asked for in vain ([failed]), but mpv already got part of it,
     * so the connection ends instead of answering, and FFmpeg sees the body cut short.
     */
    private fun lost(body: RelayedBody, failure: UpstreamFailure): Nothing {
        body.state = RelayedBody.State.UpstreamFailed
        recordFailure(body.headers, failure, body)
        mediaLost(body.headers, failure)
        throw IOException("The rest of $body couldn't be had")
    }

    /**
     * The master playlist mpv gets for the stream's own [text] fetched from [url], with its sets of variants that can
     * switch at any segment as one variant each; null when it isn't the stream's master playlist or has no such set.
     */
    private fun withVariantSets(target: ProxyTarget.Remote, url: HttpUrl, text: String): String? {
        if (target.headers != HeaderSet.Stream) return null
        val master = parseHlsMasterPlaylist(text) ?: return null
        val result = loadHlsVariantSets(
            master = master,
            base = url,
            executor = executor,
            fetch = ::fetchPlaylist,
            route = { base, reference -> routes.remoteReference(HeaderSet.Stream, base, reference) },
            setUrl = routes::variantSetPlaylist,
            segmentUrl = routes::variantSetSegment,
        ) ?: return null
        variantSetPlaylists = result.setPlaylists
        variantSets = result.sets
        return result.text
    }

    /** A variant's media playlist, with the stream's headers; null when it doesn't load. */
    private fun fetchPlaylist(url: HttpUrl): FetchedPlaylist? = try {
        upstreamCalls.execute(upstreamRequest(url, HeaderSet.Stream, range = null)) { response ->
            response.use {
                if (!it.isSuccessful) return@use null
                FetchedPlaylist(it.request.url, it.decoded(it.body.source()).readUtf8())
            }
        }
    } catch (_: IOException) {
        null
    }

    private fun serveVariantSet(
        request: ProxyRequest,
        target: ProxyTarget.VariantSet,
        output: MpvConnectionOutput,
        mpvWaits: () -> Boolean,
    ): Boolean {
        val set = variantSets.getOrNull(target.set)
        val index = target.segment
        if (set == null || (index != null && index >= set.segmentCount)) {
            output.writeText(404, "Not Found", "text/plain", "", keepAlive = false)
            return false
        }
        if (index == null) {
            output.writeText(200, "OK", ManifestKind.Hls.contentType, variantSetPlaylists[target.set], keepAlive = true)
            return true
        }
        val asked = ByteRange.parse(request.headers["range"])
        val variant = set.variantForSegment(
            index,
            continues = (asked?.first ?: 0L) > 0L,
            pick = variantPick(set),
            bitrateEstimate = bandwidthMeter.bitrateEstimate,
            bufferedAheadMs = bufferedAheadMs(),
        )
        val loaded = set.variants[variant]
        val segment = loaded.playlist.segments[index]
        val url = loaded.url.resolve(segment.uri) ?: run {
            output.writeText(404, "Not Found", "text/plain", "", keepAlive = false)
            return false
        }
        // A segment that is part of a file is served as a file of its own: mpv's range is within the segment.
        val part = segment.byteRange
        val range = if (part == null) {
            request.headers["range"]
        } else {
            val first = part.first + (asked?.first ?: 0L)
            val last = asked?.last?.let { minOf(part.last, part.first + it) } ?: part.last
            "bytes=$first-$last"
        }
        return upstreamCalls.answerMpv(
            upstreamRequest(url, HeaderSet.Stream, range, head = request.method == "HEAD"),
            mpvWaits,
            unanswered = { failed(HeaderSet.Stream, it, output) },
        ) { response ->
            response.use {
                when {
                    !it.isSuccessful || (part != null && it.code != PARTIAL_CONTENT) ->
                        failed(HeaderSet.Stream, UpstreamFailure.Status(url.toString(), it.code), output)
                    part == null -> relayBody(
                        request,
                        HeaderSet.Stream,
                        url.toString(),
                        it,
                        output,
                        it.code,
                        it.message,
                        it.header("Content-Range"),
                        mpvWaits,
                    )
                    asked == null ->
                        relayBody(
                            request,
                            HeaderSet.Stream,
                            url.toString(),
                            it,
                            output,
                            OK,
                            "OK",
                            contentRange = null,
                            mpvWaits,
                        )
                    else -> {
                        val first = asked.first
                        val last = first + it.body.contentLength() - 1
                        val total = part.last - part.first + 1
                        relayBody(
                            request,
                            HeaderSet.Stream,
                            url.toString(),
                            it,
                            output,
                            PARTIAL_CONTENT,
                            "Partial Content",
                            "bytes $first-$last/$total",
                            mpvWaits,
                        )
                    }
                }
            }
        } ?: false
    }

    private fun serveLocal(request: ProxyRequest, target: ProxyTarget.Local, output: MpvConnectionOutput): Boolean {
        val uri = localFile(target) ?: run {
            output.writeText(404, "Not Found", "text/plain", "", keepAlive = false)
            return false
        }
        try {
            if (target.name.isHlsPlaylistName()) {
                val text = localMedia.readText(uri)
                val rewritten = rewriteHlsPlaylist(text) { reference ->
                    localReference(target.headers, uri, reference)
                }
                output.writeText(200, "OK", ManifestKind.Hls.contentType, rewritten, keepAlive = true)
                return true
            }
            localMedia.open(uri, ByteRange.parse(request.headers["range"])).use { opened ->
                output.writeHead(
                    if (opened.partial) 206 else 200,
                    if (opened.partial) "Partial Content" else "OK",
                    buildList {
                        // FFmpeg picks its DASH demuxer by the type; downloaded manifests aren't rewritten.
                        if (target.name.endsWith(".mpd", ignoreCase = true)) {
                            add("Content-Type" to ManifestKind.Dash.contentType)
                        }
                        add("Content-Length" to opened.length.toString())
                        opened.contentRange?.let { add("Content-Range" to it) }
                        add("Accept-Ranges" to "bytes")
                        add("Connection" to "keep-alive")
                    },
                )
                if (request.method == "HEAD") return true
                val body = RelayedBody(target.headers, target.name, opened.length)
                output.lastBody = body
                val failed = copy(opened.stream, body, read = { it() }) { bytes, count ->
                    output.write(bytes, 0, count)
                    body.wrote(count)
                }
                failed?.let { failure ->
                    body.state = RelayedBody.State.UpstreamFailed
                    recordFailure(target.headers, UpstreamFailure.Local(uri, failure), body)
                    throw failure
                }
                val whole = relayLog.sourceEnded(body)
                if (whole) mediaServed(target.headers)
                return whole
            }
        } catch (e: IOException) {
            recordFailure(target.headers, UpstreamFailure.Local(uri, e))
        } catch (e: SecurityException) {
            recordFailure(target.headers, UpstreamFailure.Local(uri, e))
        } catch (e: IllegalArgumentException) {
            recordFailure(target.headers, UpstreamFailure.Local(uri, e))
        }
        output.writeText(404, "Not Found", "text/plain", "", keepAlive = false)
        return false
    }

    /**
     * The file a local URL names: its own URI under its own name, else the sibling a downloaded DASH manifest's relative
     * reference named, which mpv resolved against the manifest's URL. Only a plain file name in the same folder is
     * served.
     */
    private fun localFile(target: ProxyTarget.Local): String? {
        val uri = target.uri
        if (target.name == routes.localName(localMedia.name(uri))) return uri
        if (!SIBLING_NAME.matches(target.name) || target.name.all { it == '.' }) return null
        return localMedia.sibling(uri, target.name)
    }

    /** A reference in a downloaded playlist for [headers]: a sibling file of the playlist, or a remote URL it kept. */
    private fun localReference(headers: HeaderSet, playlist: String, reference: String): String? {
        return when (schemeOf(reference)?.lowercase()) {
            "http", "https" -> proxied(reference, headers)
            null -> {
                val name = reference.substringBefore('?').substringBefore('#').percentDecoded()
                localMedia.sibling(playlist, name)?.let { routes.local(headers, it, name) }
            }
            else -> null
        }
    }

    /**
     * Copies [source] to [write] as part of [body] until it ends, each of its reads made through [read]. Returns what
     * failed reading [source], or null once it ended. A failed write, mpv having gone, is thrown, as is the proxy
     * closing.
     */
    private fun copy(
        source: InputStream,
        body: RelayedBody,
        read: (() -> Int) -> Int,
        write: (ByteArray, Int) -> Unit,
    ): IOException? {
        body.state = RelayedBody.State.Copying
        val buffer = ByteArray(BUFFER_SIZE)
        source.use {
            while (true) {
                if (closed) throw IOException("The stream proxy closed")
                val count = try {
                    read { source.read(buffer) }
                } catch (e: IOException) {
                    return e
                }
                if (count < 0) return null
                body.received += count
                write(buffer, count)
            }
        }
    }

    private fun upstreamRequest(url: HttpUrl, headerSet: HeaderSet, range: String?, head: Boolean = false): Request =
        Request.Builder()
            .url(url)
            .apply {
                requestHeaders(headerSet).forEach { (name, value) -> header(name, value) }
                header(VideoRequestHeaders.USER_AGENT, headers.userAgent)
                range?.let { header("Range", it) }
                if (head) head()
            }
            .build()

    private fun requestHeaders(headerSet: HeaderSet): Map<String, String> = when (headerSet) {
        HeaderSet.Stream -> headers.stream
        is HeaderSet.Subtitle -> headers.stream + subtitles.getOrNull(headerSet.index)?.request?.headers.orEmpty()
        is HeaderSet.Audio ->
            headers.stream +
                audioTracks.getOrNull(headerSet.index)?.let { headers.trackExtras(it.request.url) }.orEmpty()
    }

    private fun mediaLost(headers: HeaderSet, failure: UpstreamFailure) {
        when (headers) {
            HeaderSet.Stream -> onMediaLost(failure, null)
            is HeaderSet.Audio -> onMediaLost(failure, headers.index)
            // The player can do without a subtitle.
            is HeaderSet.Subtitle -> Unit
        }
    }

    /** [body] is the one being relayed when the failure came, if any. */
    private fun recordFailure(headers: HeaderSet, failure: UpstreamFailure, body: RelayedBody? = null) {
        logcat(LogPriority.WARN) { "mpv stream proxy: $failure${body?.let { " ($it)" }.orEmpty()}" }
        if (headers == HeaderSet.Stream) streamFailure.set(StreamFailure(failure, mediaServedSince = false))
    }

    /**
     * A body of the stream's media came through whole, so mpv has more to play after the latest failure. Playlists
     * don't count: one that loads gives mpv nothing to play.
     */
    private fun mediaServed(headers: HeaderSet) {
        if (headers == HeaderSet.Stream) streamFailure.updateAndGet { it?.copy(mediaServedSince = true) }
    }

    private fun Response.sniffHlsPlaylist(): ManifestKind? = ManifestKind.Hls.takeIf {
        runCatching {
            decoded(body.source().peek()).use { start ->
                start.request(SNIFF_BYTES)
                isHlsPlaylist(start.buffer.readUtf8(minOf(start.buffer.size, SNIFF_BYTES)))
            }
        }.getOrDefault(false)
    }

    private companion object {
        const val LOOPBACK = "127.0.0.1"

        // Schemes of what is on the device, which the proxy reads itself
        val LOCAL_SCHEMES = setOf("content", "file")
        const val BACKLOG = 16
        const val BUFFER_SIZE = 64 * 1024

        // 10 s of 4K at 25 Mbit/s, so a segment is read whole.
        const val WHOLE_BODY_BYTES = 32L * 1024 * 1024

        // Two of the bandwidth meter's samples, timed before the buffer first fills after each request.
        const val READ_AHEAD_BYTES = 1024L * 1024
        const val SNIFF_BYTES = 16L
        const val OK = 200
        const val PARTIAL_CONTENT = 206
        const val RANGE_NOT_SATISFIABLE = 416
        const val BAD_GATEWAY = 502
        val SIBLING_NAME = Regex("[A-Za-z0-9._-]+")

        fun newToken(): String {
            val bytes = ByteArray(32).also(SecureRandom()::nextBytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }
}

private enum class ManifestKind(val contentType: String) {
    Hls("application/vnd.apple.mpegurl"),
    Dash("application/dash+xml"),
}

private fun VideoStreamType.manifestKind(): ManifestKind? = when (this) {
    VideoStreamType.HLS -> ManifestKind.Hls
    VideoStreamType.DASH -> ManifestKind.Dash
    VideoStreamType.PROGRESSIVE, VideoStreamType.UNKNOWN -> null
}

private fun manifestKind(path: String, contentType: String?): ManifestKind? {
    val type = contentType.orEmpty().lowercase()
    return when {
        "mpegurl" in type || path.isHlsPlaylistName() -> ManifestKind.Hls
        "dash+xml" in type || path.endsWith(".mpd", ignoreCase = true) -> ManifestKind.Dash
        else -> null
    }
}

private fun String.isHlsPlaylistName(): Boolean =
    endsWith(".m3u8", ignoreCase = true) || endsWith(".m3u", ignoreCase = true)
