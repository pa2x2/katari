package app.katari.entry.interactions.chapterwork.notification

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailureNotificationChapter
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.chapterwork.EntryChapterWorkNotificationPresenter
import app.katari.entry.interactions.chapterwork.queue.EntryChapterWorkFailureCodec
import app.katari.entry.interactions.chapterwork.queue.isLackOfDownload
import app.katari.entry.interactions.failure.tellFailures
import app.katari.entry.interactions.merge.EntryMergeDownloadOwnershipProjection
import app.katari.entry.interactions.merge.EntryMergeSubject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.QueuedChapterWork
import tachiyomi.domain.entry.model.nameOf
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository
import tachiyomi.domain.entry.repository.EntryRepository

/**
 * Tells of the chapters whose work failed, each kind's together. Left out are those that lack their download: a failed
 * download is told of itself, and a cancelled one is the user's own doing. What failed before the app started is not
 * announced again.
 */
internal class EntryChapterWorkFailureNotification(
    private val kinds: Set<EntryChapterWorkKind>,
    private val repository: EntryChapterWorkQueueRepository,
    private val entries: EntryRepository,
    private val chapters: EntryChapterRepository,
    private val ownership: EntryMergeDownloadOwnershipProjection,
    private val notifications: EntryChapterWorkNotificationPresenter,
) {
    suspend fun run() = coroutineScope {
        kinds.forEach { kind -> launch { follow(kind) } }
    }

    private suspend fun follow(kind: EntryChapterWorkKind) {
        repository.subscribeFailed()
            .map { items ->
                items.filter { it.kind == kind.id }
                    .map { Failed(it, EntryChapterWorkFailureCodec.decode(it.failure)) }
                    .filterNot { it.failure.isLackOfDownload }
            }
            .tellFailures(
                key = { it.item.chapterId to it.failure },
                tellsFirst = false,
                show = { failed ->
                    val told = failed.mapNotNull { notificationChapter(it) }
                    if (told.isNotEmpty()) notifications.showFailures(kind, told)
                    true
                },
                withdraw = { notifications.withdrawFailures(kind) },
            )
    }

    private suspend fun notificationChapter(failed: Failed): EntryChapterWorkFailureNotificationChapter? {
        val item = failed.item
        val entry = entries.getEntryById(item.entryId, item.profileId) ?: return null
        val chapter = chapters.getChapterById(item.chapterId) ?: return null
        val owner = ownership.resolveDownloadOwners(EntryMergeSubject(item.profileId, item.entryId))
        return EntryChapterWorkFailureNotificationChapter(
            profileId = owner.profileId,
            entryId = owner.visibleEntryId,
            entryTitle = entry.title,
            chapterName = entry.nameOf(chapter),
            failure = failed.failure,
        )
    }

    private data class Failed(val item: QueuedChapterWork, val failure: EntryChapterWorkFailure)
}
