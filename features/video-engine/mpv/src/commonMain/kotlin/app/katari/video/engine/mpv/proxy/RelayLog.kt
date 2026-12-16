package app.katari.video.engine.mpv.proxy

import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * What the app's log keeps of the bodies the proxy relays to mpv, so a download that reached mpv cut short can be
 * traced to where it was cut: the host ending a body before its length, mpv's connection breaking before mpv read a
 * body whole, or the host sending bodies without a length, whose cut-off mpv can't tell from their end. [player] names
 * the player in each line. Without [connectionBreaks], broken connections aren't logged, for a player that breaks
 * them on every seek.
 */
internal class RelayLog(private val player: String, private val connectionBreaks: Boolean) {
    private val unsized = ConcurrentHashMap.newKeySet<HeaderSet>()

    /** [body]'s source ended. Returns whether all of the body was relayed. */
    fun sourceEnded(body: RelayedBody): Boolean {
        body.state = RelayedBody.State.Ended
        if (body.expected < 0) {
            if (unsized.add(body.headers)) {
                logcat(LogPriority.INFO) {
                    "$PREFIX ($player): the ${body.headers.logName} comes without a length: $body"
                }
            }
            return true
        }
        if (body.received >= body.expected) return true
        logcat(LogPriority.WARN) { "$PREFIX ($player): the host ended a body early: $body" }
        return false
    }

    /** The connection [lastBody] was relayed on last broke with [cause]. */
    fun connectionBroke(lastBody: RelayedBody?, cause: IOException) {
        // A failed upstream read is logged as such.
        if (!connectionBreaks || lastBody?.state == RelayedBody.State.UpstreamFailed) return
        logcat(LogPriority.INFO) {
            "$PREFIX ($player): mpv's connection broke ($cause) ${lastBody?.let { "on $it" } ?: "before any body"}"
        }
    }

    private companion object {
        const val PREFIX = "mpv stream proxy"
    }
}

/**
 * A body relayed to mpv, [expected] bytes long or -1 when the host didn't say, of which [received] were read from the
 * host and [copied] written to mpv. The proxy reads ahead of mpv ([RelayBuffer]), so mpv can still be getting what
 * was read.
 */
internal class RelayedBody(val headers: HeaderSet, private val name: String, val expected: Long) {
    @Volatile
    var received = 0L

    @Volatile
    var copied = 0L
        private set

    /** When mpv last got bytes of it: mpv gives up on a read that waits [MPV_NETWORK_TIMEOUT_SECONDS] from then. */
    @Volatile
    var copiedAtNanos = System.nanoTime()
        private set

    @Volatile
    var state = State.Copying

    enum class State { Copying, Ended, UpstreamFailed }

    fun wrote(bytes: Int) {
        copied += bytes
        copiedAtNanos = System.nanoTime()
    }

    override fun toString(): String {
        val length = if (expected >= 0) "of $expected " else ""
        val progress = when (state) {
            State.Copying -> "while writing $copied"
            State.Ended -> "after reading $received"
            State.UpstreamFailed -> "after the host failed at $received"
        }
        val unwritten = if (state != State.Copying && copied < received) ", $copied of them written" else ""
        return "${headers.logName} $name, $progress ${length}bytes$unwritten"
    }
}

/** What the proxy writes on one of mpv's connections, with the body it relayed there last. */
internal class MpvConnectionOutput(stream: OutputStream) : BufferedOutputStream(stream) {
    var lastBody: RelayedBody? = null
}

private val HeaderSet.logName: String
    get() = when (this) {
        HeaderSet.Stream -> "stream"
        is HeaderSet.Audio -> "audio track $index"
        is HeaderSet.Subtitle -> "subtitle $index"
    }
