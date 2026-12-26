package app.katari.sync.client.localsource.news

import app.katari.sync.client.kind.localtitle.LocalTitleId
import app.katari.sync.data.Sync_local_source_news
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Multibinds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.conflate
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler

/** What another device changed about a title of the local source that is among the entries here. */
data class ChangedLocalTitle(
    /** The title's entries, one in each profile that has it. */
    val entryIds: List<Long>,
    /** Where the files lie in the title's folder that are new. */
    val newFiles: Set<String>,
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
 * Tells the app of the titles other devices changed. What it was told of is forgotten only then, so a change that came
 * while the app was about to close is told when it runs again.
 */
@Inject
class LocalTitleNews(
    private val handler: DatabaseHandler,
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
        if (entryIds.isNotEmpty()) {
            val changed = ChangedLocalTitle(entryIds, news.mapNotNullTo(HashSet()) { it.path.ifEmpty { null } })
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
            news.forEach { sync_local_sourceQueries.forgetNews(it.type, it.folder, it.path) }
        }
    }
}
