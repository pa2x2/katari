package app.katari.entry.interactions.player

import java.io.File

/**
 * The files of the subtitles added to episodes, one per added subtitle and named by its id; the anime player keeps
 * them. Every change to them, whoever makes it, is reported to [watch]'s listeners, which is how sync hears of them.
 */
interface AddedSubtitleFiles {
    /** The subtitle's file, or null while it has none, such as one sync added before its file arrived. */
    fun file(id: Long): File?

    /** Replaces the subtitle's file with a copy of [source] in one step, so nothing ever reads half a file. */
    fun put(id: Long, source: File)

    fun remove(id: Long)

    /** Calls [onChange] after each change to a subtitle's file, on the thread that made it, until closed. */
    fun watch(onChange: (id: Long) -> Unit): AutoCloseable
}
