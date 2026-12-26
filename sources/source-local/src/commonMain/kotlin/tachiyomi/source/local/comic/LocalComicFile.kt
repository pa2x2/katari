package tachiyomi.source.local.comic

import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.details.LocalTitleDetails
import eu.kanade.tachiyomi.source.entry.EntryImagePage

/** An open chapter of a comic, read for its pages and for what it says about itself. */
internal interface LocalComicFile : AutoCloseable {
    fun pages(): List<EntryImagePage>

    /** The picture to show the comic with. */
    fun cover(): ByteArray?

    /** What the file says about the comic it is from. */
    fun titleInside(): LocalTitleDetails?

    fun chapterInside(): ChapterInside?
}
