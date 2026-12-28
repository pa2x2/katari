package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.ui.browse.catalog.entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.nameOf
import tachiyomi.domain.entry.model.numberLabel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Whether the item is a release of some of its entry's chapters rather than the entry itself. */
internal val FeedListItem.isRelease: Boolean
    get() = chapters.isNotEmpty()

/** Whether every chapter of the release has been read, so the release recedes as read rows do in Updates. */
internal val FeedListItem.isReadRelease: Boolean
    get() = isRelease && chapters.all { it.read }

/** The chapter opening the release reads: its oldest unread chapter, or its oldest once all are read. */
internal fun FeedListItem.chapterToRead(): EntryChapter? = chapters.lastOrNull { !it.read } ?: chapters.lastOrNull()

/** When the item came out: when the source says it did, or else when the release's newest chapter did. */
internal val FeedListItem.publishedAt: Long?
    get() = ref.publishedAt ?: chapters.firstOrNull()?.dateUpload?.takeIf { it > 0 }

/**
 * The release's name: its one chapter's own name, a range of its chapters' numbers such as "Chapters 22–24", or its
 * first and last chapters' names where the source numbers them not all; null for an item that is the entry itself
 * and for a title that is always one chapter.
 */
@Composable
internal fun FeedListItem.releaseName(): String? {
    if (chapters.isEmpty()) return null
    if (chapters.size == 1) return entry.entry.nameOf(chapters.single())
    val entryType = entry.entryType
    val vocabulary = entryType.entryTypePresentation().updateNotification
    val numbered = chapters.filter(vocabulary.numberPolicy::admits)
    if (numbered.size < chapters.size) {
        return stringResource(MR.strings.from_to, chapters.last().name, chapters.first().name)
    }
    val (first, last) = numbered.numberRange()
    return if (first == last) {
        stringResource(vocabulary.childSingle, first)
    } else {
        stringResource(vocabulary.childMultiple, "$first–$last")
    }
}

/**
 * The numbers of the release's chapters alone, such as "23.5" or "22–24", where there is no room for its [releaseName];
 * null where not all of them have one.
 */
@Composable
internal fun FeedListItem.releaseNumber(): String? {
    if (chapters.isEmpty() || entry.entry.singleChapter) return null
    val numbers = entry.entryType.entryTypePresentation().updateNotification.numberPolicy
    if (!chapters.all(numbers::admits)) return null
    val (first, last) = chapters.numberRange()
    return if (first == last) first else "$first–$last"
}

private fun List<EntryChapter>.numberRange(): Pair<String, String> =
    minBy(EntryChapter::chapterNumber).numberLabel.orEmpty() to maxBy(EntryChapter::chapterNumber).numberLabel.orEmpty()

/** When the item came out, as a short span such as "2h", for a badge on its cover. */
@Composable
internal fun FeedListItem.publishedAgo(abbreviated: Boolean): String? {
    return publishedAt?.let { relativeTimeSpanString(it, abbreviated) }
}
