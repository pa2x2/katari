package tachiyomi.source.local.title

import app.katari.localtitle.chapter.ChapterInside
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.storage.StorageFile

/** Reads the folders of the person's own titles as files rather than as chapters, for sending them to other devices. */
interface LocalTitleFolders {
    /** What the folder of the title of [type] at [url] holds; null where the folder isn't there now. */
    suspend fun readFolder(type: EntryType, url: String): LocalTitleFolder?

    /** What the files of the title of [type] at [url] say about it; null where its folder isn't there now. */
    suspend fun readTitleInside(type: EntryType, url: String): LocalTitleInside?

    /** What the chapter of a title of [type] in [file] says about itself; null where it says nothing. */
    suspend fun readChapterInside(type: EntryType, file: StorageFile): ChapterInside?
}
