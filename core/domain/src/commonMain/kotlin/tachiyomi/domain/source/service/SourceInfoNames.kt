package tachiyomi.domain.source.service

import tachiyomi.domain.entry.model.Entry

/**
 * Names a source the way entry details show it, with its language when more than one is enabled, so modules without
 * the app's source preferences name it the same way.
 */
interface SourceInfoNames {
    fun of(sourceId: Long): String

    /** The name of [entry]'s source, with the series' own language where the source says it. */
    fun of(entry: Entry): String
}
