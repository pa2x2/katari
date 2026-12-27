package app.katari.sync.server.localtitle

import app.katari.localtitle.chapter.ChapterFinder
import app.katari.localtitle.chapter.FoundChapter
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.TitlePicture
import app.katari.localtitle.file.TitleFilePath
import app.katari.localtitle.file.TitleFileTree
import app.katari.localtitle.file.isPictureFile
import app.katari.localtitle.track.VideoTrack
import app.katari.localtitle.track.findTracks
import eu.kanade.tachiyomi.source.entry.EntryType

/** The folder of a title of [type] made of the paths of its [files], read as the apps read theirs. */
internal class TitleFolder(type: EntryType, files: Collection<TitleFilePath>) {
    private val root = TitleFileTree.of(files)
    private val finder = ChapterFinder(type) { season -> "Season $season" }

    operator fun contains(path: String): Boolean = root.find(path) != null

    /** The chapters by the files' names alone, [titleName] being the folder's. */
    fun foundChapters(titleName: String): List<FoundChapter<TitleFileTree>> =
        finder.findAll(titleName, root, details = null, listed = { error("None are") }, found = { it })

    /** Where the title's chapters lie by its [details], in reading order, also listed ones that aren't there. */
    fun chapterPaths(details: LocalTitleDetails?): Sequence<String> = finder.chapterPaths(root, details)

    fun pathOf(picture: TitlePicture, details: LocalTitleDetails?): String? =
        picture.listedIn(details)?.takeIf(::contains)
            ?: root.files().find { !it.isFolder && picture.isNamedBy(it.name) && isPictureFile(it.name) }?.path

    /** The tracks beside the video at [videoPath] that are named after it. */
    fun tracksOf(videoPath: String, isTrack: (String) -> Boolean): List<VideoTrack<TitleFileTree>> {
        val folder = if ('/' in videoPath) root.find(videoPath.substringBeforeLast('/')) else root
        return folder?.let { findTracks(it, videoPath.substringAfterLast('/'), isTrack) }.orEmpty()
    }
}
