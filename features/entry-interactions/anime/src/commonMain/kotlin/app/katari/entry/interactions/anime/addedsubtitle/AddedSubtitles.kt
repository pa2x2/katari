package app.katari.entry.interactions.anime.addedsubtitle

import app.katari.entry.interactions.anime.stream.addedSubtitleKey
import app.katari.language.api.name.displayName
import app.katari.language.api.tag.LanguageTag
import app.katari.subtitlesearch.api.download.SubtitleDownloadResult
import app.katari.subtitlesearch.api.search.FoundSubtitle
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.domain.entry.model.AddedSubtitle
import tachiyomi.domain.entry.repository.AddedSubtitleRepository
import tachiyomi.i18n.text.joinToLine

/**
 * The subtitles added to episodes, as tracks the player shows beside an episode's own. One whose file hasn't arrived,
 * such as one sync added before its file, is left out until it does.
 */
@Inject
@SingleIn(AppScope::class)
internal class AddedSubtitles(
    private val repository: AddedSubtitleRepository,
    private val files: PrivateAddedSubtitleFiles,
) {
    private val sweeping = Mutex()
    private var swept = false

    /** The added subtitles of [chapterId] whose files are here, again after each change to either. */
    fun of(chapterId: Long): Flow<List<AddedSubtitleTrack>> = combine(
        repository.subscribe(chapterId),
        fileChanges(),
    ) { rows, _ ->
        sweepOnce()
        tracks(rows)
    }

    suspend fun current(chapterId: Long): List<AddedSubtitleTrack> = of(chapterId).first()

    /** Keeps [downloaded], [found] on its service, as one of [chapterId]'s subtitles; returns its track. */
    suspend fun add(
        chapterId: Long,
        found: FoundSubtitle,
        downloaded: SubtitleDownloadResult.Downloaded,
    ): AddedSubtitleTrack {
        val row = AddedSubtitle(
            id = 0,
            chapterId = chapterId,
            service = found.service.value,
            serviceFileId = found.fileId,
            release = found.release,
            language = found.language.value,
            format = subtitleFormat(downloaded.fileName),
            addedAt = System.currentTimeMillis(),
        )
        // A row sync brought here before its file is the one picked again: it stays, as its file still comes along.
        val existed = repository.idOf(chapterId, row.service, row.serviceFileId) != null
        val id = repository.add(row)
        try {
            files.write(id, downloaded.content)
        } catch (e: Exception) {
            if (!existed) repository.delete(id)
            throw e
        }
        return current(chapterId).first { it.row.id == id }
    }

    suspend fun remove(id: Long) {
        repository.delete(id)
        files.remove(id)
    }

    /** The tracks of [rows] whose files are here, each named by its language, and by its release beside another. */
    private fun tracks(rows: List<AddedSubtitle>): List<AddedSubtitleTrack> {
        val present = rows.mapNotNull { row -> files.file(row.id)?.let { row to it } }
        val inLanguage = present.groupingBy { (row, _) -> row.language }.eachCount()
        return present.map { (row, file) ->
            val language = LanguageTag.parse(row.language)?.displayName() ?: row.language
            AddedSubtitleTrack(
                row = row,
                languageName = language,
                subtitle = VideoSubtitle(
                    request = VideoRequest(file.toPath().toUri().toString()),
                    label = if (inLanguage.getValue(row.language) > 1) joinToLine(language, row.release) else language,
                    language = row.language,
                    mimeType = SUBTITLE_MIME_TYPES[row.format],
                    key = addedSubtitleKey(row.service, row.serviceFileId),
                ),
            )
        }
    }

    private fun fileChanges(): Flow<Unit> = callbackFlow {
        val watch = files.watch { trySend(Unit) }
        awaitClose(watch::close)
    }.conflate().onStart { emit(Unit) }

    // An episode deleted with its chapter takes its rows along but leaves their files, which nothing else removes.
    private suspend fun sweepOnce() = sweeping.withLock {
        if (swept) return@withLock
        swept = true
        val kept = repository.ids()
        (files.ids() - kept).forEach(files::remove)
    }

    private companion object {
        val SUBTITLE_MIME_TYPES = mapOf(
            "srt" to "application/x-subrip",
            "vtt" to "text/vtt",
            "ass" to "text/x-ssa",
            "ssa" to "text/x-ssa",
        )

        /** The format the file's name says, such as "srt"; services give SubRip when nothing else is asked for. */
        fun subtitleFormat(fileName: String): String =
            fileName.substringAfterLast('.', "").lowercase().takeIf { it in SUBTITLE_MIME_TYPES } ?: "srt"
    }
}

/**
 * An added subtitle and the track it plays as.
 *
 * @property languageName its language as the app names it, which its track's label adds the release to beside another
 * in the language.
 */
internal data class AddedSubtitleTrack(val row: AddedSubtitle, val languageName: String, val subtitle: VideoSubtitle)
