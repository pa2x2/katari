package eu.kanade.tachiyomi.source.entry

import dev.drewhamilton.poko.Poko

/**
 * What a URI opens: [entry], at [chapter] when the URI names one.
 *
 * The host stores [entry] as returned, so its title must be set. Of [chapter] it uses only the
 * [url][SEntryChapter.url], to find the chapter among the entry's own.
 */
@Poko
class ResolvedUri(
    val entry: SEntry,
    val chapter: SEntryChapter? = null,
)
