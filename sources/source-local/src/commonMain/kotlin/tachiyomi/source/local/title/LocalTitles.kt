package tachiyomi.source.local.title

import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.SEntryChapterGroup
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.source.local.LocalEntryMetadata

/** Reads the local source's titles of one [type], each a folder in the type's own folder named by the title's URL. */
internal interface LocalTitles {
    val type: EntryType

    /** The address of the cover of the title at [url], as the list of titles shows it. */
    fun findCover(url: String): String?

    /** When something in the title's [directory] last changed, as Latest lists it. */
    fun lastModified(directory: StorageFile): Long = directory.lastModified()

    /** [entry] with what its files say about it. */
    suspend fun getDetails(entry: LocalEntryMetadata): LocalEntryMetadata

    suspend fun getChapters(entry: LocalEntryMetadata): LocalChapterList

    /** What the chapter at [chapterUrl] opens as; null for an address that isn't of this type. */
    fun getMedia(chapterUrl: String): EntryMedia?
}

/** The [chapters] of a title, newest first, and the [groups] they are in, in reading order. */
internal class LocalChapterList(val chapters: List<SEntryChapter>, val groups: List<SEntryChapterGroup>)
