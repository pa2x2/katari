package eu.kanade.tachiyomi.ui.entry.merge

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.merge.EntryMergeCommitIntent
import app.katari.entry.interactions.merge.EntryMergeDissolveIntent
import app.katari.entry.interactions.merge.EntryMergeEditorEntryReference
import app.katari.entry.interactions.merge.EntryMergeEditorProjection
import app.katari.entry.interactions.merge.EntryMergeExecutionResult
import app.katari.entry.interactions.merge.EntryMergeFeature
import app.katari.entry.interactions.merge.EntryMergeRemoveEntriesIntent
import app.katari.entry.interactions.merge.EntryMergeSubject
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.presentation.entry.components.toMergeEditorLock
import eu.kanade.tachiyomi.ui.entry.EntryStateAccess
import eu.kanade.tachiyomi.ui.entry.members.EntryMembers
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.service.showsMergedMembersReversed
import tachiyomi.domain.source.service.SourceManager

/** The sheets an entry screen lists and manages its merge through. */
@AssistedInject
class EntryMergeModel(
    @Assisted private val scope: CoroutineScope,
    @Assisted private val context: PlatformContext,
    @Assisted private val state: EntryStateAccess,
    @Assisted private val members: EntryMembers,
    private val entryMergeFeature: EntryMergeFeature,
    private val sourceManager: SourceManager,
) {

    @AssistedFactory
    fun interface Factory {
        fun create(
            scope: CoroutineScope,
            context: PlatformContext,
            state: EntryStateAccess,
            members: EntryMembers,
        ): EntryMergeModel
    }

    private val sheetState = MutableStateFlow<EntryMergeSheet?>(null)
    val sheet: StateFlow<EntryMergeSheet?> = sheetState.asStateFlow()

    fun dismiss() {
        sheetState.value = null
    }

    fun showTitlesSheet() {
        val loaded = state.loaded ?: return
        if (!loaded.isMerged) return
        scope.launchIO {
            val editor = members.existingMergeEditor(loaded.entry) ?: return@launchIO
            val (targetId, mergeMembers) = sheetMembers(loaded.entry, editor) ?: return@launchIO
            val chaptersByTitle = loaded.chapters.groupBy { it.chapter.entryId }
            sheetState.value = EntryMergeSheet.Titles(
                entryTitle = loaded.entry.displayTitle,
                entryType = loaded.entry.type,
                targetId = targetId,
                titles = mergeMembers.map { member ->
                    val chapters = chaptersByTitle[member.id].orEmpty()
                    MergedTitle(
                        member = member,
                        chapterCount = chapters.size,
                        unreadCount = chapters.count { !it.chapter.read },
                    )
                }.toImmutableList(),
            )
        }
    }

    fun showManageSheet() {
        val loaded = state.loaded ?: return
        if (!loaded.isPartOfMerge) return
        scope.launchIO {
            val editor = members.existingMergeEditor(loaded.entry) ?: return@launchIO
            val (targetId, mergeMembers) = sheetMembers(loaded.entry, editor) ?: return@launchIO
            sheetState.value = EntryMergeSheet.Manage(
                editReference = editor.editReference,
                targetId = targetId,
                savedTargetId = targetId,
                targetLocked = editor.targetLocked,
                lock = editor.toMergeEditorLock(::sourceName),
                members = mergeMembers.toImmutableList(),
            )
        }
    }

    fun removeMembers(entryIds: List<Long>) {
        val loaded = state.loaded ?: return
        val manage = sheetState.value as? EntryMergeSheet.Manage
        scope.launchIO {
            if (entryIds.isEmpty()) return@launchIO
            if (manage != null) {
                save(manage, entryIds)
            } else {
                entryMergeFeature.execute(
                    EntryMergeRemoveEntriesIntent(
                        subject = EntryMergeSubject(loaded.entry.profileId, loaded.entry.id),
                        entryIds = entryIds.toSet(),
                        removeFromLibrary = false,
                        removeDownloads = false,
                    ),
                )
            }
            dismiss()
        }
    }

    fun reorderMembers(fromIndex: Int, toIndex: Int) {
        updateManage { manage ->
            if (fromIndex !in manage.members.indices || toIndex !in manage.members.indices) {
                return@updateManage manage
            }
            val reordered = manage.members.toMutableList().apply {
                val item = removeAt(fromIndex)
                add(toIndex, item)
            }
            val reorderedRemovalIds = reordered.mapNotNull { member ->
                member.id.takeIf { it in manage.removableIds }
            }.toImmutableList()
            val reorderedLibraryRemovalIds = reordered.mapNotNull { member ->
                member.id.takeIf { it in manage.libraryRemovalIds }
            }.toImmutableList()
            manage.copy(
                members = reordered.toImmutableList(),
                removableIds = reorderedRemovalIds,
                libraryRemovalIds = reorderedLibraryRemovalIds,
            )
        }
    }

    fun setManageTarget(entryId: Long) {
        updateManage { manage ->
            if (manage.members.none { it.id == entryId }) return@updateManage manage
            manage.copy(
                targetId = entryId,
                removableIds = manage.removableIds.filterNot { it == entryId }.toImmutableList(),
                libraryRemovalIds = manage.libraryRemovalIds.filterNot { it == entryId }.toImmutableList(),
            )
        }
    }

    fun toggleMemberRemoval(entryId: Long) {
        updateManage { manage ->
            if (entryId == manage.targetId || manage.members.none { it.id == entryId }) return@updateManage manage
            manage.copy(removableIds = manage.removableIds.toggled(entryId).toImmutableList())
        }
    }

    fun toggleMemberLibraryRemoval(entryId: Long) {
        updateManage { manage ->
            if (entryId == manage.targetId || manage.members.none { it.id == entryId }) return@updateManage manage
            manage.copy(libraryRemovalIds = manage.libraryRemovalIds.toggled(entryId).toImmutableList())
        }
    }

    fun toggleMoveHere(entryId: Long) {
        updateManage { manage ->
            if (manage.lock?.takenEntries?.none { it.entry.id == entryId } != false) return@updateManage manage
            manage.copy(movingHereIds = manage.movingHereIds.toggled(entryId).toImmutableList())
        }
    }

    fun saveOrder() {
        val manage = sheetState.value as? EntryMergeSheet.Manage ?: return
        scope.launchIO {
            save(manage, manage.removableIds + manage.libraryRemovalIds)
            dismiss()
        }
    }

    fun unmergeAll() {
        val loaded = state.loaded ?: return
        scope.launchIO {
            val result = entryMergeFeature.execute(
                EntryMergeDissolveIntent(EntryMergeSubject(loaded.entry.profileId, loaded.entry.id)),
            )
            if (result is EntryMergeExecutionResult.Applied) dismiss()
        }
    }

    private inline fun updateManage(crossinline transform: (EntryMergeSheet.Manage) -> EntryMergeSheet.Manage) {
        sheetState.update { sheet -> (sheet as? EntryMergeSheet.Manage)?.let(transform) ?: sheet }
    }

    private suspend fun save(manage: EntryMergeSheet.Manage, entryIdsToRemove: Collection<Long>) {
        val entry = state.loaded?.entry ?: return
        val target = manage.members.firstOrNull { it.id == manage.targetId } ?: return
        entryMergeFeature.execute(
            EntryMergeCommitIntent(
                editReference = manage.editReference,
                target = target.reference,
                // The sheet's order is its own inverse, so applying it again restores the stored order
                orderedEntries = manage.members.inMergeSheetOrder(entry, manage.targetId).map(MergeMember::reference),
                removedEntries = manage.members.referencesFor(entryIdsToRemove - manage.libraryRemovalIds.toSet()),
                libraryRemovalEntries = manage.members.referencesFor(manage.libraryRemovalIds),
                claimedEntryIds = manage.movingHereIds.toSet(),
            ),
        )
    }

    /** The Root's id and [editor]'s titles in the order the merge sheets list them on [entry]'s screen. */
    private fun sheetMembers(entry: Entry, editor: EntryMergeEditorProjection): Pair<Long, List<MergeMember>>? {
        val target = editor.entries.firstOrNull { it.reference == editor.target } ?: return null
        val mergeMembers = editor.entries.map { editorEntry ->
            MergeMember(
                id = editorEntry.entry.id,
                reference = editorEntry.reference,
                entry = editorEntry.entry,
                subtitle = editorEntry.mergeMemberSubtitle(context, sourceName(editorEntry.entry.source)),
                removable = editorEntry.removable,
                locked = editorEntry.locked,
            )
        }.inMergeSheetOrder(entry, target.entry.id)
        return target.entry.id to mergeMembers
    }

    private fun sourceName(sourceId: Long): String = sourceManager.getDisplayInfo(sourceId).name
}

/**
 * [this] stored merge order as the Manage merge sheet lists it: like the episode list, with the merged entry itself, which
 * the source keeps first, staying on top.
 */
private fun List<MergeMember>.inMergeSheetOrder(
    entry: Entry,
    targetId: Long,
): List<MergeMember> {
    if (!entry.showsMergedMembersReversed) return this
    val (target, others) = partition { it.id == targetId }
    return target + others.asReversed()
}

private fun List<MergeMember>.referencesFor(
    entryIds: Collection<Long>,
): Set<EntryMergeEditorEntryReference> {
    val ids = entryIds.toSet()
    return filter { it.id in ids }.mapTo(linkedSetOf(), MergeMember::reference)
}

private fun List<Long>.toggled(id: Long): List<Long> = if (id in this) this - id else this + id
