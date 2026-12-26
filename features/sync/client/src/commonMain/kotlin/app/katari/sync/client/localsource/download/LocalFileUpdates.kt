package app.katari.sync.client.localsource.download

import app.katari.sync.client.file.transfer.FileTransferRule
import app.katari.sync.client.kind.localtitle.LocalTitleId
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler
import tachiyomi.source.local.download.LocalChapterFiles
import tachiyomi.source.local.server.ServerFileException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * Brings the files here that another device changed to what they are now, on networks files may use freely, and those
 * it added to a chapter that is here, such as subtitles. A chapter itself waits until it is asked for.
 */
@Inject
class LocalFileUpdates(
    private val handler: DatabaseHandler,
    private val downloads: LocalFileDownloads,
    private val chapterFiles: Lazy<LocalChapterFiles>,
    private val parts: LocalFileParts,
    private val rule: FileTransferRule,
) {
    /** Goes on until cancelled. */
    suspend fun follow() = coroutineScope {
        parts.forgetOld()
        val news = Channel<Unit>(Channel.CONFLATED)
        launch {
            merge(
                handler.subscribeToList { sync_local_sourceQueries.changedElsewhere() },
                handler.subscribeToList { sync_local_sourceQueries.newFiles() },
                rule.allowsLocalTitles(),
            ).collect { news.trySend(Unit) }
        }
        var wait = Duration.INFINITE
        while (true) {
            withTimeoutOrNull(wait) { news.receive() }
            wait = when {
                bringChanged() and bringNew() -> Duration.INFINITE
                wait == Duration.INFINITE -> FIRST_WAIT
                else -> minOf(wait * 2, LONGEST_WAIT)
            }
        }
    }

    /** Returns false when some have to be tried again. */
    private suspend fun bringChanged(): Boolean {
        var allCame = true
        handler.awaitList { sync_local_sourceQueries.changedElsewhere() }.forEach { file ->
            if (!rule.allowsLocalTitlesNow()) return true
            val came = comes { downloads.update(LocalTitleId(file.type, file.folder), file.path) }
            allCame = allCame && came
        }
        return allCame
    }

    /** Returns false when some have to be tried again. */
    private suspend fun bringNew(): Boolean {
        var allCame = true
        val newFiles = handler.awaitList { sync_local_sourceQueries.newFiles() }
        newFiles.groupBy { LocalTitleId(it.type, it.folder).key }.forEach { (title, files) ->
            if (title == null) return@forEach
            val beside = chapterFiles.value.missingBesideChapters(title).mapTo(HashSet()) { it.path }
            files.forEach { file ->
                if (!rule.allowsLocalTitlesNow()) return true
                if (file.path !in beside || comes { downloads.download(title, file.path) {} }) {
                    handler.await { sync_local_sourceQueries.lookedAtNew(file.record_key) }
                } else {
                    allCame = false
                }
            }
        }
        return allCame
    }

    private suspend fun comes(bring: suspend () -> Unit): Boolean = try {
        bring()
        true
    } catch (e: ServerFileException) {
        logcat(LogPriority.WARN, e) { "A file of a local title didn't come" }
        false
    }

    private companion object {
        val FIRST_WAIT = 1.minutes
        val LONGEST_WAIT = 60.minutes
    }
}
