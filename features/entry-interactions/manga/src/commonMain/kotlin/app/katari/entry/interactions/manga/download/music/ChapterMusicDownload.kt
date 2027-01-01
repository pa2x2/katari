package app.katari.entry.interactions.manga.download.music

import app.katari.entry.interactions.manga.download.model.MangaDownloadPage
import eu.kanade.tachiyomi.source.entry.EntryImageSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.openOutputStream
import tachiyomi.core.common.util.system.logcat

/**
 * Saves a chapter's music into its download. A track that fails to download leaves its pages silent rather than
 * failing the chapter, which is read for its pages; a download that resumes keeps the tracks it already has.
 */
internal object ChapterMusicDownload {
    /**
     * Saves the tracks [pages] play under into [dir], with the [ChapterMusicManifest] that says which page plays which.
     * [pageName] names a page as its image file is named.
     */
    suspend fun write(
        pages: List<MangaDownloadPage>,
        pageName: (MangaDownloadPage) -> String,
        source: EntryImageSource,
        dir: StorageFile,
    ) = withContext(Dispatchers.IO) {
        val firstPageByKey = pages.filter { it.musicKey != null }.distinctBy { it.musicKey }
        if (firstPageByKey.isEmpty()) return@withContext
        val trackByKey = firstPageByKey.mapIndexedNotNull { index, page ->
            downloadTrack(source, page, dir, number = index + 1)?.let { file -> page.musicKey to file }
        }.toMap()
        val tracks = pages.mapNotNull { page -> trackByKey[page.musicKey]?.let { pageName(page) to it } }.toMap()
        if (tracks.isEmpty()) return@withContext
        dir.findFile(ChapterMusicManifest.FILE_NAME)?.delete()
        dir.createFile(ChapterMusicManifest.FILE_NAME)!!.openOutputStream().use { output ->
            output.write(ChapterMusicManifest.encode(ChapterMusicManifest(tracks)).toByteArray())
        }
    }

    /** The file name the track of [page] is saved under in [dir], or null when it couldn't be downloaded. */
    private suspend fun downloadTrack(
        source: EntryImageSource,
        page: MangaDownloadPage,
        dir: StorageFile,
        number: Int,
    ): String? {
        val stem = ChapterMusicManifest.trackStem(number)
        dir.listFiles()
            ?.firstNotNullOfOrNull { file -> file.name?.takeIf { it.startsWith("$stem.") && !it.endsWith(".tmp") } }
            ?.let { return it }
        return try {
            val file = dir.findFile("$stem.tmp") ?: dir.createFile("$stem.tmp")!!
            source.getMusic(page.toEntryImagePage()).use { response ->
                file.openOutputStream().use { output -> response.body.byteStream().copyTo(output) }
                file.renameTo(ChapterMusicManifest.trackFileName(number, response.body.contentType()?.subtype))?.name
            }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            logcat(LogPriority.WARN, error) { "Chapter music track ${page.musicKey} failed to download" }
            null
        }
    }
}
