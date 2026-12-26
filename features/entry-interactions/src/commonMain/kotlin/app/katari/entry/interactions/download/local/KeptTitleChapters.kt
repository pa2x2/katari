package app.katari.entry.interactions.download.local

import app.katari.localtitle.chapter.chapterPlace
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import tachiyomi.domain.entry.repository.LocalDownloadQueueRepository
import tachiyomi.source.local.server.LocalTitleKey
import tachiyomi.source.local.server.LocalTitlePlace
import tachiyomi.source.local.server.LocalTitlePlaces

/**
 * Finds the chapters of titles that keep all their files here ([LocalTitlePlace.keptBy]) which only the server has. Each
 * is told of once while that stays so: one the person takes out of the queue isn't put back at the next change.
 */
@Inject
internal class KeptTitleChapters(
    private val places: LocalTitlePlaces,
    private val stored: LocalDownloadQueueRepository,
    private val loader: LocalDownloadLoader,
) {
    val missing: Flow<List<LocalDownload>> = flow {
        val looks = HashMap<LocalTitleKey, Look>()
        val missing = places.changes.map(::missingFiles).distinctUntilChanged()
        combine(missing, chapterCounts(missing), ::Pair).conflate().collect { (missing, counts) ->
            looks.keys.retainAll(missing.keys)
            missing.forEach { (title, paths) ->
                val before = looks[title]
                val chapters = counts[title.type to title.folder] ?: 0
                val isNew = before == null || chapters != before.chapters || !before.paths.containsAll(paths)
                val told = before?.told.orEmpty() intersect paths
                val new = if (isNew) chaptersOf(title, paths - told) else emptyMap()
                looks[title] = Look(paths, chapters, told + new.keys)
                if (new.isNotEmpty()) emit(new.values.toList())
            }
        }
    }

    /** Where the files lie that the server has and this device doesn't, of the titles that are to have them all. */
    private fun missingFiles(titles: Map<LocalTitleKey, LocalTitlePlace>): Map<LocalTitleKey, Set<String>> = titles
        .filterValues { it.keptBy != null }
        .mapValues { (_, place) -> place.missing().filter { it.sender == null }.mapTo(HashSet()) { it.path } }
        .filterValues { it.isNotEmpty() }

    /** A chapter is listed after its file is known, and so has to be looked for again once a title has another one. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun chapterCounts(missing: Flow<Map<LocalTitleKey, Set<String>>>) = missing
        .map { it.isNotEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { isAnyMissing -> if (isAnyMissing) stored.subscribeChapterCounts() else flowOf(emptyMap()) }

    /** The chapters of [title] that lie at [paths], by their path. */
    private suspend fun chaptersOf(title: LocalTitleKey, paths: Set<String>): Map<String, LocalDownload> {
        val chapters = LinkedHashMap<String, LocalDownload>()
        loader.load(stored.getChaptersOf(title.type, title.folder)).forEach { download ->
            val path = chapterPlace(title.type, download.chapter.url)?.path
            if (path in paths && path != null && path !in chapters) chapters[path] = download
        }
        return chapters
    }

    /** What was found when a title was last looked at: its missing files, how many chapters it had, and those told of. */
    private class Look(val paths: Set<String>, val chapters: Long, val told: Set<String>)
}
