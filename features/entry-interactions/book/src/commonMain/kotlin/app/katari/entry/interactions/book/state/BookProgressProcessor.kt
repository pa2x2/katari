package app.katari.entry.interactions.book.state

import app.katari.entry.interactions.book.migration.BOOK_PENDING_MIGRATION_CONTENT_KEY
import app.katari.entry.interactions.book.migration.bookPendingMigrationResourceKey
import app.katari.entry.interactions.book.runtime.requireBook
import app.katari.entry.interactions.state.EntryProgressProcessor
import app.katari.entry.interactions.state.EntryProgressResourceMapping
import app.katari.entry.interactions.state.EntryProgressSnapshot
import app.katari.entry.interactions.state.EntryProgressStateSnapshot
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.model.progressResourceKey
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository

internal class BookProgressProcessor(
    private val entryProgressRepository: EntryProgressRepository,
    private val entryChapterRepository: EntryChapterRepository,
) : EntryProgressProcessor {

    override suspend fun snapshot(entry: Entry): EntryProgressSnapshot {
        entry.requireBook()
        val chaptersById = entryChapterRepository.getChaptersByEntryIdAwait(entry.id).associateBy(EntryChapter::id)
        return EntryProgressSnapshot(
            states = entryProgressRepository.getByEntryId(entry.id).map { state ->
                state.toSnapshot(sourceChildKey = state.chapterId?.let(chaptersById::get)?.progressResourceKey)
            },
        )
    }

    override suspend fun restore(entry: Entry, snapshot: EntryProgressSnapshot) {
        entry.requireBook()
        val chaptersByProgressKey = entryChapterRepository.getChaptersByEntryIdAwait(entry.id)
            .associateBy { it.progressResourceKey }
        entryProgressRepository.mergeAndSyncChildren(
            snapshot.states.map { state ->
                state.toDomainState(entry.id, state.sourceChildKey?.let(chaptersByProgressKey::get)?.id)
            },
        )
    }

    override suspend fun copy(
        sourceEntry: Entry,
        targetEntry: Entry,
        resourceMappings: List<EntryProgressResourceMapping>,
    ) {
        sourceEntry.requireBook()
        targetEntry.requireBook()
        val sourceStates = entryProgressRepository.getByEntryId(sourceEntry.id)
            .associateBy { it.contentKey to it.resourceKey }

        entryProgressRepository.mergeAndSyncChildren(
            resourceMappings.mapNotNull { mapping ->
                sourceStates[mapping.sourceContentKey to mapping.sourceResourceKey]?.copy(
                    entryId = targetEntry.id,
                    chapterId = mapping.targetChapterId,
                    contentKey = mapping.targetContentKey,
                    resourceKey = mapping.targetResourceKey,
                )
            },
        )
    }

    override suspend fun prepareMigration(
        sourceEntry: Entry,
        targetEntry: Entry,
        resourceMappings: List<EntryProgressResourceMapping>,
    ): EntryProgressSnapshot {
        sourceEntry.requireBook()
        targetEntry.requireBook()
        val sourceStatesByChild = snapshot(sourceEntry).states
            .mapNotNull { state -> state.sourceChildKey?.let { it to state } }
            .toMap()
        return EntryProgressSnapshot(
            resourceMappings.mapNotNull { mapping ->
                val targetChapterId = mapping.targetChapterId ?: return@mapNotNull null
                sourceStatesByChild[mapping.sourceResourceKey]?.copy(
                    contentKey = BOOK_PENDING_MIGRATION_CONTENT_KEY,
                    resourceKey = bookPendingMigrationResourceKey(targetChapterId),
                    sourceChildKey = mapping.targetResourceKey,
                    resourceRevision = null,
                )
            },
        )
    }
}

private fun EntryProgressState.toSnapshot(sourceChildKey: String?): EntryProgressStateSnapshot {
    return EntryProgressStateSnapshot(
        contentKey = contentKey,
        resourceKey = resourceKey,
        sourceChildKey = sourceChildKey,
        resourceRevision = resourceRevision,
        locator = locator,
        completed = completed,
        locatorUpdatedAt = locatorUpdatedAt,
        completionUpdatedAt = completionUpdatedAt,
    )
}

private fun EntryProgressStateSnapshot.toDomainState(entryId: Long, chapterId: Long?): EntryProgressState {
    return EntryProgressState(
        entryId = entryId,
        chapterId = chapterId,
        contentKey = contentKey,
        resourceKey = resourceKey,
        resourceRevision = resourceRevision,
        locator = locator,
        completed = completed,
        locatorUpdatedAt = locatorUpdatedAt,
        completionUpdatedAt = completionUpdatedAt,
    )
}
