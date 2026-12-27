package app.katari.sync.client.localsource.download

import app.katari.localtitle.LocalTitleKey
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.sync.client.file.transfer.FileTransferRule
import app.katari.sync.client.kind.localtitle.key
import app.katari.sync.client.localsource.workOn
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.data.NewFiles
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler
import tachiyomi.source.local.download.LocalChapterFiles
import tachiyomi.source.local.server.LocalTitlePlaces
import tachiyomi.source.local.server.ServerFileException
import tachiyomi.source.local.server.ServerFileProblem
import tachiyomi.source.local.server.ServerTitleFile
import kotlin.concurrent.Volatile

/**
 * Brings the files here that another device changed to what they are now, on networks files may use freely, and those
 * it added to a chapter that is here, such as subtitles. A chapter itself waits until it is asked for. Of titles that
 * keep all their files here, whose chapters are asked for by themselves, it brings the files that are in no chapter.
 */
@Inject
class LocalFileUpdates(
    private val handler: DatabaseHandler,
    private val downloads: LocalFileDownloads,
    private val chapterFiles: Lazy<LocalChapterFiles>,
    private val parts: LocalFileParts,
    private val places: LocalTitlePlaces,
    private val rule: FileTransferRule,
    private val runs: SyncRuns,
) {
    /** Whether something didn't come for want of the server. */
    @Volatile
    private var waitsForServer = false

    /** The files each kept title lacked when those in no chapter had all come. */
    private val outsideCame = HashMap<LocalTitleKey, LackedFiles>()

    /** Goes on until cancelled. */
    suspend fun follow() {
        parts.forgetOld()
        val news = merge(
            handler.subscribeToList { sync_local_sourceQueries.changedElsewhere() },
            handler.subscribeToList { sync_local_sourceQueries.newFiles() },
            places.changes,
            rule.allowsLocalTitles(),
            runs.ends.filter { it == SyncOutcome.SYNCED && waitsForServer },
        )
        workOn(news) {
            waitsForServer = false
            // Not `&&`: what failed in one is no reason to leave the others for later
            bringChanged() and bringNew() and bringOutsideChapters()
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
            val place = places.titles[title]
            val beside = when {
                // Nothing can be said of them before the places have heard of them too
                place == null || files.any { place.addressOf(it.path) == null } -> null
                !place.hasFilesHere -> emptySet()
                else -> filesOf { missingBesideChapters(title) }?.mapTo(HashSet()) { it.path }
            }
            if (beside == null) {
                allCame = false
                return@forEach
            }
            val (coming, others) = files.partition { it.path in beside }
            if (others.isNotEmpty()) noteLookedAt(others)
            coming.forEach { file ->
                if (!rule.allowsLocalTitlesNow()) return true
                if (comes { downloads.download(title, file.path) {} }) noteLookedAt(listOf(file)) else allCame = false
            }
        }
        return allCame
    }

    /** In one write, as a device that starts to sync the local source has every file of the account to look at. */
    private suspend fun noteLookedAt(files: List<NewFiles>) = handler.await(inTransaction = true) {
        files.forEach { sync_local_sourceQueries.lookedAtNew(it.record_key) }
    }

    /** Returns false when some have to be tried again. */
    private suspend fun bringOutsideChapters(): Boolean {
        var allCame = true
        val missingOfKept = places.missingOfKept.first()
        outsideCame.keys.retainAll(missingOfKept.keys)
        missingOfKept.forEach { (title, missing) ->
            val lacked = LackedFiles(missing, details = places.titles[title]?.addressOf(LocalTitleDetailsFile.NAME))
            // Each chapter that comes is news, and every title would be read again for it
            if (outsideCame[title]?.covers(lacked) == true) return@forEach
            val outside = filesOf { missingOutsideChapters(title) }
            var titleCame = outside != null
            outside.orEmpty().filter { it.path in missing }.forEach { file ->
                if (!rule.allowsLocalTitlesNow()) return true
                val came = comes { downloads.download(title, file.path) {} }
                titleCame = titleCame && came
            }
            if (titleCame) outsideCame[title] = lacked
            allCame = allCame && titleCame
        }
        return allCame
    }

    /** What [find] finds; null while what a title's files make up can't be read, as with a mistake in its details.json. */
    private suspend fun filesOf(
        find: suspend LocalChapterFiles.() -> List<ServerTitleFile>,
    ): List<ServerTitleFile>? = try {
        chapterFiles.value.find()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // The title's own page tells what is wrong
        logcat(LogPriority.WARN, e) { "Can't tell which files of a local title go with its chapters" }
        null
    }

    private suspend fun comes(bring: suspend () -> Unit): Boolean = try {
        bring()
        true
    } catch (e: ServerFileException) {
        logcat(LogPriority.WARN, e) { "A file of a local title didn't come" }
        if (e.problem == ServerFileProblem.SERVER_UNREACHABLE) waitsForServer = true
        false
    }
}

/** What a title lacks here, and where its details.json is loaded from, which says what its chapters are. */
private class LackedFiles(private val paths: Set<String>, private val details: String?) {
    /** Whether whoever looked at these files has no reason to look at [later] ones. */
    fun covers(later: LackedFiles): Boolean = details == later.details && paths.containsAll(later.paths)
}
