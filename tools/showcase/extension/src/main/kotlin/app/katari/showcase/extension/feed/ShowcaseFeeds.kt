package app.katari.showcase.extension.feed

import app.katari.showcase.extension.account.ShowcaseAccount
import app.katari.showcase.extension.catalog.ShowcaseChapter
import app.katari.showcase.extension.catalog.ShowcaseEntryType
import app.katari.showcase.extension.catalog.ShowcaseWork
import app.katari.showcase.extension.catalog.publishedAt
import app.katari.showcase.extension.catalog.toChapter
import app.katari.showcase.extension.catalog.toEntry
import eu.kanade.tachiyomi.source.entry.EntryFilter
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.feed.EntryFeed
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedItem
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPage
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPageRequest

/**
 * The feeds a showcase source offers, one of each kind the app handles: comics and shows list each new chapter as a
 * release, books a feed narrowed by subject and staff picks the server can withdraw, and every source the signed-in
 * user's follows, which need the account.
 */
internal class ShowcaseFeeds(
    private val type: ShowcaseEntryType,
    private val baseUrl: String,
    private val account: ShowcaseAccount,
    private val works: suspend () -> List<ShowcaseWork>,
) {
    suspend fun feeds(): List<EntryFeed> {
        val offered = when (type) {
            ShowcaseEntryType.MANGA, ShowcaseEntryType.ANIME -> listOf(EntryFeed(NEW_EPISODES, "New episodes"))
            ShowcaseEntryType.BOOK -> listOf(
                EntryFeed(BY_SUBJECT, "By subject", EntryFilterList(SubjectFilter(subjects()))),
                EntryFeed(STAFF_PICKS, "Staff picks"),
            )
        } + EntryFeed(FOLLOWED, "Followed")
        val withdrawn = account.rules().withdrawnFeeds
        return offered.filterNot { it.id in withdrawn }
    }

    suspend fun page(request: EntryFeedPageRequest): EntryFeedPage {
        check(request.feedId !in account.rules().withdrawnFeeds) {
            "The showcase sources no longer offer ${request.feedId}"
        }
        val items = when (request.feedId) {
            NEW_EPISODES -> releases()
            BY_SUBJECT -> bySubject(request.filters)
            STAFF_PICKS -> works().sortedBy { it.title }.map { it.asItem() }
            FOLLOWED -> {
                val byId = works().associateBy { it.id }
                account.follows().mapNotNull { byId[it]?.asItem() }
            }
            else -> error("The showcase sources offer no feed ${request.feedId}")
        }
        return feedPage(items, request)
    }

    private suspend fun releases(): List<EntryFeedItem> =
        works()
            .flatMap { work -> work.chapters.map { work to it } }
            .sortedWith(
                compareByDescending<Pair<ShowcaseWork, ShowcaseChapter>> { (_, chapter) -> chapter.date }
                    .thenByDescending { (_, chapter) -> chapter.number },
            )
            .map { (work, chapter) ->
                val key = "${work.id}/${chapter.number}"
                EntryFeedItem(
                    key = key,
                    cursor = key,
                    entry = work.toEntry(baseUrl),
                    chapters = listOf(chapter.toChapter(work, baseUrl)),
                    publishedAt = chapter.publishedAt(),
                )
            }

    private suspend fun bySubject(filters: EntryFilterList): List<EntryFeedItem> {
        val subject = filters.filterIsInstance<SubjectFilter>().firstOrNull()?.selected
        return works()
            .filter { subject == null || subject in it.genres }
            .sortedByDescending { work -> work.chapters.maxOf { it.date } }
            .map { it.asItem() }
    }

    private suspend fun subjects(): Array<String> =
        (listOf(ALL_SUBJECTS) + works().flatMap { it.genres }.distinct().sorted()).toTypedArray()

    private fun ShowcaseWork.asItem() = EntryFeedItem(key = id, cursor = id, entry = toEntry(baseUrl))

    private class SubjectFilter(subjects: Array<String>) : EntryFilter.Select<String>("Subject", subjects) {
        /** The subject picked; null for all of them. */
        val selected: String? get() = values[state].takeUnless { it == ALL_SUBJECTS }
    }

    private companion object {
        const val NEW_EPISODES = "new-episodes"
        const val BY_SUBJECT = "by-subject"
        const val STAFF_PICKS = "staff-picks"
        const val FOLLOWED = "followed"
        const val ALL_SUBJECTS = "All"
    }
}
