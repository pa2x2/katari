package tachiyomi.source.local.title

import tachiyomi.core.common.storage.StorageFile

/** A file that is a chapter of a title, [path] being where it lies in the title's folder. */
internal class LocalChapterFile(
    val file: StorageFile,
    val path: String,
    /** The name given for it in the title's details; null where nothing names it but the file. */
    val givenName: String?,
    /** As [eu.kanade.tachiyomi.source.entry.SEntryChapter.number] takes it. */
    val number: String?,
    val group: String?,
    val date: Long,
) {
    val fileName: String
        get() = path.substringAfterLast('/').substringBeforeLast('.')
}
