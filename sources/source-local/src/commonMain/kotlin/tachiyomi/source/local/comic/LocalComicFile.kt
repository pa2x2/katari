package tachiyomi.source.local.comic

import eu.kanade.tachiyomi.source.entry.EntryImagePage
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata

/** An open chapter of a comic, read for its pages and for what it says about itself. */
internal interface LocalComicFile : AutoCloseable {
    fun pages(): List<EntryImagePage>

    /** The picture to show the comic with. */
    fun cover(): ByteArray?

    /** Fills in what the file says about the comic it is from. */
    fun fillMetadata(entry: LocalEntryMetadata)

    fun fillMetadata(chapter: LocalEntryChapterMetadata)
}
