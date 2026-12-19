package app.katari.entry.interactions.runtime.usage

import app.katari.telemetry.Telemetry
import app.katari.telemetry.usage.ContentOrigin
import app.katari.telemetry.usage.ReadingSession
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * What one reader or player session reports when it closes, gathered as it runs: made when the reader starts opening,
 * told what it shows and completes, and ended once. The reader owns it for the life of the session, so it outlives
 * the reader's screen being rebuilt.
 */
class ReadingSessionReport internal constructor(
    private val entryType: EntryType,
    private val sourceKindOf: suspend (sourceId: Long) -> String?,
    private val scope: CoroutineScope,
) {
    private val openedAt = TimeSource.Monotonic.markNow()

    /**
     * Time that stops while the opening waits on the user, so the opening time and the source waits measured with it
     * leave out the same part: a request the source answers while the user is away is the user's time too.
     */
    val openingTime: TimeSource = object : TimeSource {
        override fun markNow(): TimeMark = OpeningMark(openingRunning())
    }

    /** The session's waits on its source, for the coroutines that open what it shows to carry. */
    val sourceWait = SourceWait(openingTime)

    @Volatile
    private var sourceKind: String? = null
    private var openTime: Duration? = null
    private var openSourceWait: Duration? = null
    private val openingPauses = mutableSetOf<Any>()
    private var pausedAt: TimeMark? = null
    private var pausedTime = Duration.ZERO
    private var shownDownloaded = false
    private var shownStreamed = false
    private val finished = mutableSetOf<Long>()
    private var activeTime = Duration.ZERO
    private var ended = false

    /** Looks up the kind of extension [sourceId] comes from, which the report carries once the lookup is done. */
    fun sourceKnown(sourceId: Long) {
        scope.launch { sourceKind = sourceKindOf(sourceId) }
    }

    /**
     * The opening waits on the user because of [cause], such as a question, a failure to retry or the reader being
     * hidden, until [resumeOpening] with the same cause. That time is the user's, so the opening time leaves it out;
     * causes that overlap count once.
     */
    fun pauseOpening(cause: Any) = synchronized(this) {
        if (openTime != null || !openingPauses.add(cause)) return@synchronized
        if (pausedAt == null) pausedAt = TimeSource.Monotonic.markNow()
    }

    fun resumeOpening(cause: Any) = synchronized(this) {
        if (!openingPauses.remove(cause) || openingPauses.isNotEmpty()) return@synchronized
        pausedTime += checkNotNull(pausedAt).elapsedNow()
        pausedAt = null
    }

    /**
     * The reader showed a chapter, or a page, text or frame of one; the first call times the opening. [sourceWait] is
     * how long what it showed waited on the source.
     */
    fun shown(downloaded: Boolean, sourceWait: Duration = this.sourceWait.total) = synchronized(this) {
        if (openTime == null) {
            // A pause still going ends here: what showed came from the user's answer to one of several problems, as
            // when a strip shows a page they retried beside others still failing
            pausedAt?.let { pausedTime += it.elapsedNow() }
            pausedAt = null
            openingPauses.clear()
            openTime = openingRunning()
            openSourceWait = sourceWait
        }
        if (downloaded) shownDownloaded = true else shownStreamed = true
    }

    private fun openingRunning(): Duration = synchronized(this) {
        openedAt.elapsedNow() - pausedTime - (pausedAt?.elapsedNow() ?: Duration.ZERO)
    }

    private inner class OpeningMark(private val at: Duration) : TimeMark {
        override fun elapsedNow(): Duration = openingRunning() - at
    }

    /**
     * [time] more was spent reading or watching: the time the app's statistics record, which leaves out a reader that
     * isn't in front and a player that is paused or buffering.
     */
    fun active(time: Duration) = synchronized(this) {
        activeTime += time
    }

    /** The reader completed [chapterId]; a chapter completed more than once in the session counts once. */
    fun finished(chapterId: Long) = synchronized(this) {
        finished += chapterId
    }

    /** Ends a reader's session, [readingMode] being the mode it showed at close. */
    fun endReading(readingMode: Enum<*>) {
        end(readingMode = readingMode.name.lowercase(), playerEngine = null, engineSwitched = null)
    }

    /** Ends the player's session, [engine] being the engine playing at close: null when no episode played. */
    fun endPlayback(engine: String?, engineSwitched: Boolean) {
        end(readingMode = null, playerEngine = engine, engineSwitched = engineSwitched.takeIf { engine != null })
    }

    private fun end(readingMode: String?, playerEngine: String?, engineSwitched: Boolean?) {
        val session = synchronized(this) {
            if (ended) return
            ended = true
            ReadingSession(
                entryType = entryType.name.lowercase(),
                readingMode = readingMode,
                playerEngine = playerEngine,
                engineSwitched = engineSwitched,
                sourceKind = sourceKind,
                contentOrigin = when {
                    shownDownloaded && shownStreamed -> ContentOrigin.Mixed
                    shownDownloaded -> ContentOrigin.Downloaded
                    shownStreamed -> ContentOrigin.Streamed
                    else -> null
                },
                activeTime = activeTime,
                finished = finished.size,
                openTime = openTime,
                sourceWait = openSourceWait,
            )
        }
        Telemetry.reportReadingSession(session)
    }
}
