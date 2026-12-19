package app.katari.showcase.extension

import app.katari.showcase.extension.account.ShowcaseAccount
import app.katari.showcase.extension.catalog.ShowcaseCatalogClient
import app.katari.showcase.extension.catalog.ShowcaseSourceDefinition
import app.katari.showcase.extension.catalog.ShowcaseWork
import app.katari.showcase.extension.catalog.toChapter
import app.katari.showcase.extension.catalog.toEntry
import app.katari.showcase.extension.feed.ShowcaseFeeds
import app.katari.showcase.extension.media.media
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.EntryImageHttpSource
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryPageResult
import eu.kanade.tachiyomi.source.entry.EntryRefresh
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.SourceMetadata
import eu.kanade.tachiyomi.source.entry.feed.EntryFeed
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPage
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPageRequest
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedSource

/**
 * One source of the showcase catalog. Every type extends the image source base because only the manga reader uses it;
 * entries are addressed as `/<work id>` and chapters as `/<work id>/<chapter number>`. A chapter the server's rules
 * keep for members opens only once signed in.
 */
internal class ShowcaseSource(
    private val definition: ShowcaseSourceDefinition,
    private val catalog: ShowcaseCatalogClient,
) : EntryImageHttpSource(), SourceMetadata, EntryFeedSource {

    override val name: String = definition.name
    override val lang: String = definition.language
    override val baseUrl: String = BuildConfig.CONTENT_SERVER
    override val supportsLatest: Boolean = true
    override val supportedEntryTypes: Set<EntryType> = setOf(definition.type.entryType)

    private val account = ShowcaseAccount(baseUrl, { client }, { headers })
    private val feeds = ShowcaseFeeds(definition.type, baseUrl, account, ::works)

    override suspend fun getPopularContent(page: Int): EntryPageResult<SEntry> =
        EntryPageResult(works().map { it.toEntry(baseUrl) }, hasNextPage = false)

    override suspend fun getLatestUpdates(page: Int): EntryPageResult<SEntry> =
        EntryPageResult(
            works().sortedByDescending { work -> work.chapters.maxOf { it.date } }.map { it.toEntry(baseUrl) },
            hasNextPage = false,
        )

    override suspend fun getSearchContent(page: Int, query: String, filters: EntryFilterList): EntryPageResult<SEntry> =
        EntryPageResult(
            works()
                .filter { work ->
                    (listOf(work.title, work.author) + work.genres).any { it.contains(query, ignoreCase = true) }
                }
                .map { it.toEntry(baseUrl) },
            hasNextPage = false,
        )

    override suspend fun refresh(
        entry: SEntry,
        existingChapters: List<SEntryChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): EntryRefresh {
        val work = work(entry.url)
        return EntryRefresh(
            entry = if (fetchDetails) work.toEntry(baseUrl) else entry,
            chapters = if (fetchChapters) {
                work.chapters.sortedByDescending { it.number }.map { it.toChapter(work, baseUrl) }
            } else {
                existingChapters
            },
        )
    }

    override suspend fun getMedia(chapter: SEntryChapter, selection: PlaybackSelection): EntryMedia {
        val (workId, number) = chapter.url.removePrefix("/").split('/')
        if ("$workId/$number" in account.rules().membersOnly) account.requireSession()
        val work = work(workId)
        return work.media(work.chapters.single { it.number == number.toInt() }, selection, baseUrl)
    }

    override suspend fun getFeeds(): List<EntryFeed> = feeds.feeds()

    override suspend fun getFeedPage(request: EntryFeedPageRequest): EntryFeedPage = feeds.page(request)

    private suspend fun works(): List<ShowcaseWork> =
        catalog.catalog(client, headers).works.filter { it.source == definition.id }

    private suspend fun work(url: String): ShowcaseWork {
        val id = url.removePrefix("/")
        return works().singleOrNull { it.id == id } ?: error("The showcase catalog has no entry $id in $name")
    }
}
