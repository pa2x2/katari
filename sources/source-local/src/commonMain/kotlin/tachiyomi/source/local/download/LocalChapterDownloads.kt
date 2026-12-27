package tachiyomi.source.local.download

import app.katari.core.common.concurrency.KeyedMutex
import app.katari.localtitle.LocalTitleKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.source.local.server.LocalTitlePlaces
import tachiyomi.source.local.server.ServerFileException
import tachiyomi.source.local.server.ServerFileProblem
import tachiyomi.source.local.server.ServerTitles

/**
 * Brings chapters of local titles here from the server, and deletes what was brought. The queue and a reader waiting for
 * the same chapter share what comes of it.
 */
@Inject
@SingleIn(AppScope::class)
class LocalChapterDownloads(
    private val files: LocalChapterFiles,
    private val server: ServerTitles,
    private val places: LocalTitlePlaces,
) {
    private val chapters = KeyedMutex<Chapter>()
    private val progress = MutableStateFlow<Map<Chapter, ChapterDownloadProgress>>(emptyMap())

    /** What has to come here before the chapter of a title of [type] at [chapterUrl] opens; null for nothing. */
    suspend fun missing(type: EntryType, chapterUrl: String): MissingChapterFiles? =
        if (files.isMissing(type, chapterUrl)) files.missingFiles(type, chapterUrl) else null

    /**
     * Downloads what is missing of the chapter of a title of [type] at [chapterUrl]. It goes on from what came of it
     * before, and [onProgress] hears how far it got.
     *
     * @throws ServerFileException where its own file can't come. One that only goes with it is left out.
     */
    suspend fun download(type: EntryType, chapterUrl: String, onProgress: (ChapterDownloadProgress) -> Unit) =
        coroutineScope {
            val chapter = Chapter(type, chapterUrl)
            val reporting = launch(start = CoroutineStart.UNDISPATCHED) {
                progress.mapNotNull { it[chapter] }.distinctUntilChanged().collect(onProgress)
            }
            chapters.withLock(chapter) {
                try {
                    files.missingFiles(type, chapterUrl)?.let { bring(chapter, it) }
                    // What reached the server while the chapter came, such as its subtitles
                    files.missingFiles(type, chapterUrl)?.let { bring(chapter, it) }
                } finally {
                    progress.update { it - chapter }
                }
            }
            reporting.cancel()
        }

    private suspend fun bring(chapter: Chapter, missing: MissingChapterFiles) {
        if (missing.chapter?.sender != null) throw ServerFileException(ServerFileProblem.NOT_SENT_YET)
        val others = missing.others.filter { it.sender == null }
        if (missing.chapter == null && others.isEmpty()) return
        val total = others.sumOf { it.size } + (missing.chapter?.size ?: 0)
        var done = 0L
        fun report(bytesOfFile: Long) =
            progress.update { it + (chapter to ChapterDownloadProgress(done + bytesOfFile, total)) }
        report(0)
        others.forEach { file ->
            try {
                server.download(missing.title, file, ::report)
            } catch (e: ServerFileException) {
                // Nothing else will come either, and the chapter is worth opening without a picture
                if (e.problem != ServerFileProblem.GONE_FROM_SERVER) throw e
            }
            done += file.size
        }
        // Last, so the chapter counts as here only with everything that goes with it
        missing.chapter?.let { server.download(missing.title, it, ::report) }
        places.refresh(missing.title)
    }

    /** Deletes what was downloaded of the chapters of [title] at [chapterUrls]; the person's own files stay. */
    suspend fun delete(title: LocalTitleKey, chapterUrls: Collection<String>) =
        deleteFiles(title, files.filesLeavingWith(title, chapterUrls))

    /** Deletes everything that was downloaded of [title], which no longer keeps its files here; the person's own stay. */
    suspend fun deleteAll(title: LocalTitleKey) {
        server.stopKeeping(title)
        deleteFiles(title, places.titles[title]?.files.orEmpty().map { it.path })
    }

    /** Deletes everything that was downloaded of titles that don't keep their files here. */
    suspend fun deleteUnkept() = places.titles.forEach { (title, place) ->
        val downloads = place.downloads()
        if (place.keptBy == null && downloads.isNotEmpty()) deleteFiles(title, downloads.map { it.path })
    }

    private suspend fun deleteFiles(title: LocalTitleKey, paths: Collection<String>) {
        server.deleteDownloads(title, paths)
        places.refresh(title)
    }

    private data class Chapter(val type: EntryType, val url: String)
}

data class ChapterDownloadProgress(val receivedBytes: Long, val totalBytes: Long) {
    val fraction: Float get() = if (totalBytes == 0L) 0f else (receivedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
}
