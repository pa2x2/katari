package app.katari.entry.interactions.state

import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressIdentity
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository

/**
 * @param children the changed children as they were before the marking.
 * @param progressAfter the progress the marking left, by child. A child whose progress differs from it when the
 * marking ends was read, watched or marked since, here or on a synced device, and keeps what it has now.
 */
internal class DefaultEntryConsumptionMarking(
    override val children: List<EntryChapter>,
    override val losesPlace: Boolean,
    private val consumed: Boolean,
    private val progressBefore: Map<EntryProgressIdentity, EntryProgressState>,
    private val progressAfter: Map<Long?, List<EntryProgressState>>,
    private val progress: EntryProgressRepository,
    private val chapters: EntryChapterRepository,
    private val finishConsumed: suspend (List<EntryChapter>) -> Unit,
) : EntryConsumptionMarking {

    override suspend fun undo() {
        val untouched = untouchedChildren()
        val now = System.currentTimeMillis()
        // In the order they were opened, since the copy opened last is the version Continue goes on in
        untouched.flatMap { child -> progressAfter[child.id].orEmpty().map { child to it } }
            .sortedBy { (_, after) -> progressBefore[after.identity]?.locatorUpdatedAt ?: 0L }
            .forEachIndexed { index, (child, after) ->
                val before = progressBefore[after.identity]
                val locator = before?.locator ?: EntryProgressLocator(kind = after.locator.kind)
                // A place saved after a watched mark is one from watching again, which only their order tells
                val placeIsNewer = before != null && before.locatorUpdatedAt > before.completionUpdatedAt
                val restoredAt = now + index * 2
                val _ = progress.editAndSyncChild(
                    after.copy(
                        resourceRevision = before?.resourceRevision,
                        locator = locator,
                        completed = before?.completed ?: child.read,
                        locatorUpdatedAt = when {
                            locator == after.locator -> 0L
                            placeIsNewer -> restoredAt + 1
                            else -> restoredAt
                        },
                        completionUpdatedAt = restoredAt,
                    ),
                )
            }
        // A child without progress of its own, such as an unopened book chapter, holds its mark only itself
        val readBefore = untouched.associate { it.id to it.read }
        val stillMarked = currentChildren().filter { it.id in readBefore && it.read != readBefore[it.id] }
        if (stillMarked.isNotEmpty()) {
            val _ = chapters.updateAll(stillMarked.map { it.copy(read = !it.read) })
        }
    }

    override suspend fun settle() {
        if (!consumed) return
        val stillConsumed = currentChildren().filter(EntryChapter::read).mapTo(mutableSetOf(), EntryChapter::id)
        val settled = children.filter { it.id in stillConsumed }
        if (settled.isNotEmpty()) finishConsumed(settled)
    }

    private suspend fun untouchedChildren(): List<EntryChapter> {
        val marked = currentChildren().filter { it.read == consumed }.mapTo(mutableSetOf(), EntryChapter::id)
        val current = progress.getByChapterIds(marked).groupBy(EntryProgressState::chapterId)
        return children.filter { child ->
            child.id in marked && current[child.id].orEmpty().toSet() == progressAfter[child.id].orEmpty().toSet()
        }
    }

    private suspend fun currentChildren(): List<EntryChapter> {
        val ids = children.mapTo(mutableSetOf(), EntryChapter::id)
        return chapters.getChaptersByEntryIdsAwait(children.mapTo(mutableSetOf(), EntryChapter::entryId))
            .filter { it.id in ids }
    }
}
