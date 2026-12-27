package app.katari.localtitle.inside.comic

import app.katari.localtitle.inside.OpenChapter
import eu.kanade.tachiyomi.source.entry.EntryImagePage

/** An open chapter of a comic. */
interface LocalComicFile : OpenChapter {
    fun pages(): List<EntryImagePage>
}
