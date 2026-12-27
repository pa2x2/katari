package app.katari.sync.client.localsource.news

import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.katari.localtitle.file.isHiddenFile
import app.katari.sync.client.kind.localtitle.key
import app.katari.sync.client.localsource.LocalTitleLibrary
import app.katari.sync.data.Sync_local_source_news
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Multibinds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.source.local.io.LocalSourceFileSystem

/** What another device changed about a title of the local source that is among the entries here. */
data class ChangedLocalTitle(
    /** The title's entries, one in each profile that has it. */
    val entryIds: List<Long>,
    /** Where the files lie in the title's folder that are new. */
    val newFiles: Set<String>,
    /** Where those lie that took the place of a file here. */
    val replacedFiles: Set<String>,
)

/** Takes in what changed, as a library update would once it got to the title. */
fun interface ChangedLocalTitleListener {
    suspend fun onChanged(title: ChangedLocalTitle)
}

/** Features that act on titles changed elsewhere contribute their listeners; a graph may have none. */
@ContributesTo(AppScope::class)
interface ChangedLocalTitleBindings {
    @Multibinds(allowEmpty = true)
    fun changedLocalTitleListeners(): Set<ChangedLocalTitleListener>
}

/**
 * Tells the app of the titles other devices changed, and takes those out of its libraries of which nothing is left. What
 * it was told of is forgotten only then, so a change that came while the app was about to close is told when it runs
 * again.
 */
@Inject
class LocalTitleNews(
    private val handler: DatabaseHandler,
    private val storage: StorageManager,
    private val fileSystem: LocalSourceFileSystem,
    private val library: LocalTitleLibrary,
    private val listeners: () -> Set<ChangedLocalTitleListener>,
) {
    /** Goes on until cancelled. */
    suspend fun follow() {
        handler.subscribeToList { sync_local_sourceQueries.news() }.conflate().collect { news ->
            news.groupBy { LocalTitleId(it.type, it.folder) }.forEach { (title, ofTitle) -> tell(title, ofTitle) }
        }
    }

    private suspend fun tell(title: LocalTitleId, news: List<Sync_local_source_news>) {
        val entryIds = handler.awaitList { sync_local_sourceQueries.entriesOf(title.type, title.folder) }
        if (isGone(title)) {
            title.key?.let { val _ = library.remove(it) }
            handler.await { sync_local_sourceQueries.forgetChoices(title.type, title.folder) }
        } else if (entryIds.isNotEmpty()) {
            val (new, others) = news.filter { it.path.isNotEmpty() }.partition { it.is_new }
            val changed = ChangedLocalTitle(
                entryIds = entryIds,
                newFiles = new.mapTo(HashSet()) { it.path },
                replacedFiles = others.mapTo(HashSet()) { it.path },
            )
            listeners().forEach { listener ->
                try {
                    listener.onChanged(changed)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logcat(LogPriority.ERROR, e) { "Taking in what changed about a local title failed" }
                }
            }
        }
        handler.await(inTransaction = true) {
            news.forEach { sync_local_sourceQueries.forgetNews(it.type, it.folder, it.path, it.changes) }
        }
    }

    /** Whether the account doesn't have [title] and nothing of it is here, not even on a card that was taken out. */
    private suspend fun isGone(title: LocalTitleId): Boolean {
        val type = title.entryType ?: return false
        if (storage.getLocalSourceDirectory(type) == null) return false
        val isKnown = handler.await {
            sync_local_sourceQueries.titleExists(title.type, title.folder).awaitAsOne() ||
                sync_local_sourceQueries.hasCopies(title.type, title.folder).awaitAsOne()
        }
        if (isKnown) return false
        return withContext(Dispatchers.IO) {
            fileSystem.getTitleDirectory(type, title.folder)?.listFiles().orEmpty()
                .none { !isHiddenFile(it.name.orEmpty()) }
        }
    }
}
