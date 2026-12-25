package eu.kanade.tachiyomi.source

import eu.kanade.tachiyomi.network.ProgressListener
import eu.kanade.tachiyomi.source.entry.EntryContentRating
import eu.kanade.tachiyomi.source.entry.EntryImagePage
import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import eu.kanade.tachiyomi.source.entry.EntryUpdateStrategy
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.UpdateStrategy

fun UpdateStrategy.toEntryUpdateStrategy(): EntryUpdateStrategy = when (this) {
    UpdateStrategy.ALWAYS_UPDATE -> EntryUpdateStrategy.ALWAYS_UPDATE
    UpdateStrategy.ONLY_FETCH_ONCE -> EntryUpdateStrategy.ONLY_FETCH_ONCE
}

fun EntryUpdateStrategy.toLegacyUpdateStrategy(): UpdateStrategy = when (this) {
    EntryUpdateStrategy.ALWAYS_UPDATE -> UpdateStrategy.ALWAYS_UPDATE
    EntryUpdateStrategy.ONLY_FETCH_ONCE -> UpdateStrategy.ONLY_FETCH_ONCE
}

fun SManga.ContentRating.toEntryContentRating(): EntryContentRating = when (this) {
    SManga.ContentRating.Everyone -> EntryContentRating.EVERYONE
    SManga.ContentRating.Teen -> EntryContentRating.TEEN
    SManga.ContentRating.Mature -> EntryContentRating.MATURE
    SManga.ContentRating.Adults -> EntryContentRating.ADULTS
}

fun EntryContentRating.toLegacyContentRating(): SManga.ContentRating = when (this) {
    EntryContentRating.EVERYONE -> SManga.ContentRating.Everyone
    EntryContentRating.TEEN -> SManga.ContentRating.Teen
    EntryContentRating.MATURE -> SManga.ContentRating.Mature
    EntryContentRating.ADULTS -> SManga.ContentRating.Adults
}

fun SManga.ReadingMode.toEntryReadingMode(): EntryReadingMode = when (this) {
    SManga.ReadingMode.RightToLeft -> EntryReadingMode.RIGHT_TO_LEFT
    SManga.ReadingMode.LeftToRight -> EntryReadingMode.LEFT_TO_RIGHT
    SManga.ReadingMode.LongStrip -> EntryReadingMode.LONG_STRIP
}

fun EntryReadingMode.toLegacyReadingMode(): SManga.ReadingMode = when (this) {
    EntryReadingMode.RIGHT_TO_LEFT -> SManga.ReadingMode.RightToLeft
    EntryReadingMode.LEFT_TO_RIGHT -> SManga.ReadingMode.LeftToRight
    EntryReadingMode.LONG_STRIP -> SManga.ReadingMode.LongStrip
}

/** Both number their statuses alike, except that tachiyomix's Dropped is the Entry SDK's Upcoming and the reverse. */
internal fun entryStatusOf(mangaStatus: Int): Int = when (mangaStatus) {
    SManga.DROPPED -> SEntry.DROPPED
    SManga.UPCOMING -> SEntry.UPCOMING
    else -> mangaStatus
}

internal fun mangaStatusOf(entryStatus: Int): Int = when (entryStatus) {
    SEntry.DROPPED -> SManga.DROPPED
    SEntry.UPCOMING -> SManga.UPCOMING
    else -> entryStatus
}

/** A chapter's pages numbered by their place in the list, since a source may leave every index at 0. */
internal fun List<Page>.asEntryImagePages(): List<EntryImagePage> = mapIndexed { index, page ->
    EntryImagePage(
        index = index,
        url = page.url,
        imageUrl = page.imageUrl,
        musicKey = page.musicKey,
    )
}

fun EntryImagePage.toLegacyPage(): Page =
    Page(
        index = index,
        url = url,
        imageUrl = imageUrl,
    ).also { it.musicKey = musicKey }

fun EntryImagePage.toLegacyPage(progress: ProgressListener?): Page {
    if (progress == null) {
        return toLegacyPage()
    }
    return object : Page(index, url, imageUrl) {
        override fun update(bytesRead: Long, contentLength: Long, done: Boolean) {
            super.update(bytesRead, contentLength, done)
            progress.update(bytesRead, contentLength, done)
        }
    }.also { it.musicKey = musicKey }
}
