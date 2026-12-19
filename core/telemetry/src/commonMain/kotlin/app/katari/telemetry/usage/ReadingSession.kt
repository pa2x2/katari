package app.katari.telemetry.usage

import kotlin.time.Duration

/**
 * One time through a reader or the player, from opening it to closing it. Every value is a type, a setting or a count:
 * nothing names what was read, or the source or extension it came from.
 */
data class ReadingSession(
    /** The entry type's name: manga, anime or book. */
    val entryType: String,
    /** The reading mode's setting value at close; null for the player, which has none. */
    val readingMode: String?,
    /** The engine playing at close; null for the readers. */
    val playerEngine: String?,
    /** Whether the player changed engine during the session; null for the readers. */
    val engineSwitched: Boolean?,
    /** The key of the extension type the source comes from; null where it isn't known, such as a missing extension. */
    val sourceKind: String?,
    /** Null when the session closed before showing anything. */
    val contentOrigin: ContentOrigin?,
    /** The time read or played, as the app's statistics count it: not paused, buffering or behind another window. */
    val activeTime: Duration,
    /** The chapters or episodes completed during the session, each counted once. */
    val finished: Int,
    /**
     * From opening to the first page, text or frame shown, less the time the reader waited on the user: to answer a
     * question, pick, retry a failure or come back to it while hidden; null when nothing was shown before close.
     */
    val openTime: Duration?,
    /** The part of [openTime] spent waiting on the source to answer; null when nothing was shown before close. */
    val sourceWait: Duration?,
)

/** Where what a session showed came from: [Mixed] when it showed both downloaded and streamed chapters. */
enum class ContentOrigin { Downloaded, Streamed, Mixed }
