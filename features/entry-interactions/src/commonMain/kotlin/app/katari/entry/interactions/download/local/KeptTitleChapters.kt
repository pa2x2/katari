package app.katari.entry.interactions.download.local

import app.katari.localtitle.LocalTitleKey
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
        val missing = places.missingOfKept
        combine(missing, newestChapters(missing), ::Pair).conflate().collect { (missing, newest) ->
            looks.keys.retainAll(missing.keys)
            missing.forEach { (title, paths) ->
                val before = looks[title]
                val chapter = newest[title]
                val isNew = before == null || chapter != before.newestChapter || !before.paths.containsAll(paths)
                val told = before?.told.orEmpty() intersect paths
                val new = if (isNew) chaptersOf(title, paths - told) else emptyMap()
                looks[title] = Look(paths, chapter, told + new.keys)
                if (new.isNotEmpty()) emit(new.values.toList())
            }
        }
    }

    /** A chapter is listed after its file is known, and so has to be looked for again once a title has another one. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun newestChapters(missing: Flow<Map<LocalTitleKey, Set<String>>>) = missing
        .map { it.isNotEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { isAnyMissing -> if (isAnyMissing) stored.subscribeNewestChapters() else flowOf(emptyMap()) }

    /** The chapters of [title] that lie at [paths], by their path. */
    private suspend fun chaptersOf(title: LocalTitleKey, paths: Set<String>): Map<String, LocalDownload> {
        val chapters = LinkedHashMap<String, LocalDownload>()
        loader.load(stored.getChaptersOf(title)).forEach { download ->
            val path = chapterPlace(title.type, download.chapter.url)?.path
            if (path in paths && path != null && path !in chapters) chapters[path] = download
        }
        return chapters
    }

    /** What was found when a title was last looked at: its missing files, the chapter it got last, and those told of. */
    private class Look(val paths: Set<String>, val newestChapter: Long?, val told: Set<String>)
}
