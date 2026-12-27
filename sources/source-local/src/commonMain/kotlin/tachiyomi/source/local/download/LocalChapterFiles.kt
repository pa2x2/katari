package tachiyomi.source.local.download

import app.katari.localtitle.LocalTitleKey
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.source.local.server.ServerTitleFile

/** Knows which files a chapter of a local title is made of. */
interface LocalChapterFiles {
    /** Whether the own file of the chapter of a title of [type] at [chapterUrl] isn't here, though the server has it. */
    suspend fun isMissing(type: EntryType, chapterUrl: String): Boolean

    /** What isn't here of the chapter of a title of [type] at [chapterUrl]; null when nothing the server has is missing. */
    suspend fun missingFiles(type: EntryType, chapterUrl: String): MissingChapterFiles?

    /** What goes with the chapters of [title] that are here and isn't here itself, though the server has it. */
    suspend fun missingBesideChapters(title: LocalTitleKey): List<ServerTitleFile>

    /** What no chapter of [title] is made of or shown with and isn't here, though the server has it. */
    suspend fun missingOutsideChapters(title: LocalTitleKey): List<ServerTitleFile>

    /** Whether [title] or a chapter of it is shown with the picture at [path] in its folder, which else may be a page. */
    suspend fun isShown(title: LocalTitleKey, path: String): Boolean

    /**
     * Where the files lie in the folder of [title] that nothing here needs any more once its chapters at [chapterUrls]
     * are gone: theirs, and those of the title itself when no other chapter of it is here.
     */
    suspend fun filesLeavingWith(title: LocalTitleKey, chapterUrls: Collection<String>): Set<String>
}

/** The files a chapter needs that are only on the server. */
class MissingChapterFiles(
    val title: LocalTitleKey,
    /** The chapter's own file; null when that one is here, so it opens as it is. */
    val chapter: ServerTitleFile?,
    /** Those that go with it: its subtitles, audio and picture, and what the title itself is shown with. */
    val others: List<ServerTitleFile>,
) {
    /** In bytes. */
    val size: Long get() = (others + listOfNotNull(chapter)).sumOf { it.size }
}
