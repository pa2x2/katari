package eu.kanade.tachiyomi.data.library.notification

import app.katari.entry.interactions.media.session.EntryMediaSessionSettledListener
import app.katari.entry.interactions.merge.EntryMergeNavigationFeature
import app.katari.entry.interactions.merge.EntryMergeSubject
import app.katari.sync.client.readelsewhere.ChaptersReadElsewhere
import app.katari.sync.client.readelsewhere.ChaptersReadElsewhereListener
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository

/** The notification of a title's new chapters goes once the title is read here. */
@Inject
@ContributesIntoSet(AppScope::class)
class ReadHereWithdrawsUpdates(private val notifier: LibraryUpdateNotifier) : EntryMediaSessionSettledListener {
    override fun onSettled(entryId: Long) = notifier.withdrawUpdates(entryId)
}

/**
 * The notification of a title's new chapters goes once its newest chapter was read on another device. Reading an
 * earlier one there says nothing about the new ones.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class ReadElsewhereWithdrawsUpdates(
    private val notifier: LibraryUpdateNotifier,
    private val entries: EntryRepository,
    private val chapters: EntryChapterRepository,
    private val merges: EntryMergeNavigationFeature,
) : ChaptersReadElsewhereListener {
    override suspend fun onReadElsewhere(reads: List<ChaptersReadElsewhere>) {
        reads.forEach { read ->
            val newest = chapters.getChaptersByEntryIdAwait(read.entryId).maxByOrNull { it.dateFetch }?.id
            if (newest !in read.readIds && newest !in read.markedIds) return@forEach
            val entry = entries.getEntryById(read.entryId) ?: return@forEach
            val visible = merges.resolveNavigation(EntryMergeSubject(entry.profileId, entry.id)).visibleEntryId
            notifier.withdrawUpdates(visible)
        }
    }
}
