package tachiyomi.source.local.title

import tachiyomi.core.common.storage.StorageFile

/** A file or folder that is a chapter of a title, [path] being where it lies in the title's folder. */
internal class LocalChapterFile(
    val file: StorageFile,
    val path: String,
    val name: String,
    /** Whether `details.json` lists it, which then is all there is to say about it. */
    val isListed: Boolean,
    /** As [eu.kanade.tachiyomi.source.entry.SEntryChapter.number] takes it. */
    val number: String?,
    val group: String?,
    val date: Long,
)
