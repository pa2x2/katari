package tachiyomi.source.local.title

import app.katari.localtitle.details.LocalTitleDetails

/** A file or folder that is a chapter of a title, [path] being where it lies in the title's folder. */
internal class LocalChapterFile(
    val file: PlacedTitleFile,
    val path: String,
    val name: String,
    /** What `details.json` lists it with, which then is all there is to say about it; null when found by name. */
    val listed: LocalTitleDetails.Chapter?,
    /** As [eu.kanade.tachiyomi.source.entry.SEntryChapter.number] takes it. */
    val number: String?,
    val group: String?,
    val date: Long,
)
