package eu.kanade.tachiyomi.ui.entry.merge

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.merge.EntryMergeCandidateFeature
import app.katari.entry.interactions.merge.EntryMergeCommitIntent
import app.katari.entry.interactions.merge.EntryMergeEditorEntry
import app.katari.entry.interactions.merge.EntryMergeEditorEntryOrigin
import app.katari.entry.interactions.merge.EntryMergeEditorEntryReference
import app.katari.entry.interactions.merge.EntryMergeExecutionResult
import app.katari.entry.interactions.merge.EntryMergeFeature
import app.katari.entry.interactions.merge.EntryMergeMemberPreparationIntent
import app.katari.entry.interactions.merge.EntryMergePreparationResult
import app.katari.entry.interactions.merge.EntryMergePrepareIntent
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.presentation.entry.components.LikelyMergeTarget
import eu.kanade.presentation.entry.components.MergeEditorEntry
import eu.kanade.presentation.entry.components.MergeTarget
import eu.kanade.presentation.entry.components.MergeTargetSearchController
import eu.kanade.presentation.entry.components.buildMergeTargets
import eu.kanade.presentation.entry.components.toMergeEditorLock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.category.repository.CategoryRepository
import tachiyomi.domain.entry.interactor.GetLibraryEntries
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.service.SourceInfoNames
import tachiyomi.domain.source.service.SourceManager
import java.util.Locale

/**
 * Merge with…: merging one title with a library entry, from its title page, Browse, a feed or the library. The picker
 * lists the library entries the title can join, and picking one opens the merge it makes for the user to order and
 * confirm. A screen shows [sheet] and [nothingToMerge] through `MergeWithSheets`.
 */
@AssistedInject
class MergeWithFlow(
    @Assisted private val scope: CoroutineScope,
    /** Runs once a merge is saved, such as the library clearing its selection. */
    @Assisted private val onMerged: () -> Unit,
    private val context: PlatformContext,
    private val entryMergeFeature: EntryMergeFeature,
    private val entryMergeCandidateFeature: EntryMergeCandidateFeature,
    private val getLibraryEntries: GetLibraryEntries,
    private val categoryRepository: CategoryRepository,
    private val sourceManager: SourceManager,
    private val sourceNames: SourceInfoNames,
) {

    @AssistedFactory
    fun interface Factory {
        fun create(scope: CoroutineScope, onMerged: () -> Unit): MergeWithFlow
    }

    private val sheetState = MutableStateFlow<MergeWithSheet?>(null)
    val sheet: StateFlow<MergeWithSheet?> = sheetState.asStateFlow()

    private val nothingToMergeEvents = Channel<Unit>(Channel.CONFLATED)

    /** The library holds nothing [start] could merge the title with. */
    val nothingToMerge: Flow<Unit> = nothingToMergeEvents.receiveAsFlow()

    private val targetSearchController = MergeTargetSearchController<MergeTarget>(scope)

    /** Opens the picker for [entry], or reports [nothingToMerge]. */
    fun start(entry: Entry) {
        targetSearchController.cancelPending()
        scope.launchIO {
            // A title already in a merge can take in titles, but not a second merged entry
            val inMerge = isInMerge(entry)
            val targets = buildMergeTargets(
                libraryItems = getLibraryEntries.await(),
                sourceNames = sourceNames,
                entryType = entry.type,
                excludedEntryIds = setOf(entry.id),
                excludeMerged = inMerge,
            )
                .sortedBy { it.entry.title.lowercase(Locale.ROOT) }
                .toImmutableList()
            if (targets.isEmpty()) {
                nothingToMergeEvents.trySend(Unit)
                return@launchIO
            }
            sheetState.value = MergeWithSheet.SelectTarget(
                entry = entry,
                sourceName = sourceName(entry.source),
                targets = targets,
                visibleTargets = targets,
            )
            // The picker is usable while the likely matches, which compare covers and descriptions, are looked for
            val likely = likelyTargets(entry, targets)
            sheetState.update { sheet ->
                val current = sheet as? MergeWithSheet.SelectTarget ?: return@update sheet
                if (current.targets !== targets) return@update sheet
                current.copy(likely = likely)
            }
        }
    }

    private suspend fun likelyTargets(entry: Entry, targets: List<MergeTarget>): ImmutableList<LikelyMergeTarget> {
        val targetsByMemberId = targets.flatMap { target -> target.memberEntries.map { it.id to target } }.toMap()
        return entryMergeCandidateFeature.candidates(entry)
            .mapNotNull { candidate ->
                targetsByMemberId[candidate.entry.id]?.let { LikelyMergeTarget(it, candidate.reasons) }
            }
            .distinctBy { it.target.id }
            // The finder, best match first, lists every title past its threshold, which in a library of similarly
            // named titles is most of it; past the strongest few, the rest belong A to Z with the others
            .take(LIKELY_TARGETS_SHOWN)
            .toImmutableList()
    }

    /** Opens the merge [entry] makes with [target], skipping the picker, as Possible duplicates does for a match. */
    fun startWith(entry: Entry, target: Entry) {
        targetSearchController.cancelPending()
        scope.launchIO {
            sheetState.value = createEditor(entry, target, targetCategoryIds = emptyList()) ?: return@launchIO
        }
    }

    /**
     * Whether a screen showing [entry] on its own offers Merge with…: not for a title already in a merge, which its
     * merged entry's Manage merge takes care of.
     */
    suspend fun offers(entry: Entry): Boolean = !isInMerge(entry)

    private suspend fun isInMerge(entry: Entry): Boolean =
        entry.id > 0L && entryMergeFeature.observeExisting(entry).first() != null

    fun dismiss() {
        targetSearchController.cancelPending()
        sheetState.value = null
    }

    fun updateQuery(query: String) {
        val picker = sheetState.value as? MergeWithSheet.SelectTarget ?: return
        if (picker.query == query) return
        sheetState.update { sheet ->
            val current = sheet as? MergeWithSheet.SelectTarget ?: return@update sheet
            if (current.targets !== picker.targets) return@update sheet
            // The last results stay until the new ones are ranked; emptying them would flash the empty state
            current.copy(query = query)
        }
        targetSearchController.submit(picker.targets, query) { visibleTargets ->
            sheetState.update { sheet ->
                val current = sheet as? MergeWithSheet.SelectTarget ?: return@update sheet
                if (current.targets !== picker.targets || current.query != query) return@update sheet
                current.copy(visibleTargets = visibleTargets)
            }
        }
    }

    fun selectTarget(targetId: Long) {
        val picker = sheetState.value as? MergeWithSheet.SelectTarget ?: return
        scope.launchIO {
            val target = picker.visibleTargets.firstOrNull { it.id == targetId } ?: return@launchIO
            val targetEntry = target.memberEntries.firstOrNull { it.id == target.id }
                ?: target.memberEntries.firstOrNull()
                ?: return@launchIO
            val editor = createEditor(picker.entry, targetEntry, target.categoryIds) ?: return@launchIO
            sheetState.update { sheet ->
                val current = sheet as? MergeWithSheet.SelectTarget ?: return@update sheet
                if (current.targets !== picker.targets) return@update sheet
                editor
            }
        }
    }

    fun moveEntry(fromIndex: Int, toIndex: Int) {
        updateEditor { editor ->
            val entries = editor.entries.toMutableList()
            if (fromIndex !in entries.indices || toIndex !in entries.indices) return@updateEditor editor
            val entry = entries.removeAt(fromIndex)
            entries.add(toIndex, entry)
            editor.copy(entries = entries.toImmutableList())
        }
    }

    fun setRoot(entryId: Long) {
        updateEditor { editor ->
            if (editor.entries.none { it.id == entryId }) return@updateEditor editor
            val reference = editor.referencesById[entryId] ?: return@updateEditor editor
            if (editor.targetLocked) return@updateEditor editor
            editor.copy(
                targetId = entryId,
                targetReference = reference,
                removedIds = editor.removedIds - entryId,
                libraryRemovalIds = editor.libraryRemovalIds - entryId,
            )
        }
    }

    fun toggleRemoval(entryId: Long) {
        updateEditor { editor ->
            val entry = editor.entries.firstOrNull { it.id == entryId } ?: return@updateEditor editor
            if (!entry.isRemovable || entryId == editor.targetId) return@updateEditor editor
            editor.copy(removedIds = editor.removedIds.toggled(entryId))
        }
    }

    fun toggleLibraryRemoval(entryId: Long) {
        updateEditor { editor ->
            val entry = editor.entries.firstOrNull { it.id == entryId } ?: return@updateEditor editor
            if (!entry.isRemovable || entryId == editor.targetId) return@updateEditor editor
            editor.copy(libraryRemovalIds = editor.libraryRemovalIds.toggled(entryId))
        }
    }

    fun confirm() {
        val editor = sheetState.value as? MergeWithSheet.Edit ?: return
        scope.launchIO {
            val result = entryMergeFeature.execute(
                EntryMergeCommitIntent(
                    editReference = editor.editReference,
                    target = editor.targetReference,
                    orderedEntries = editor.entries.mapNotNull { editor.referencesById[it.id] },
                    removedEntries = editor.referencesById.referencesFor(editor.removedIds),
                    libraryRemovalEntries = editor.referencesById.referencesFor(editor.libraryRemovalIds),
                ),
            )
            if (result is EntryMergeExecutionResult.Applied) {
                dismiss()
                onMerged()
            }
        }
    }

    private inline fun updateEditor(crossinline transform: (MergeWithSheet.Edit) -> MergeWithSheet.Edit) {
        sheetState.update { sheet -> (sheet as? MergeWithSheet.Edit)?.let(transform) ?: sheet }
    }

    /** The merge [entry] makes with [target], [target] as its root; [entry] joins [targetCategoryIds] if not in the library. */
    private suspend fun createEditor(entry: Entry, target: Entry, targetCategoryIds: List<Long>): MergeWithSheet.Edit? {
        val categoryIds = targetCategoryIds.ifEmpty {
            categoryRepository.getCategoriesByEntryId(target.id).map { it.id }
        }
        val preparations = if (entry.favorite) {
            emptyList()
        } else {
            listOf(EntryMergeMemberPreparationIntent(entry, categoryIds))
        }
        val editor = when (
            val result = entryMergeFeature.prepare(
                EntryMergePrepareIntent(
                    // The entry being added goes first, so it tops the editor whether the target is merged yet or not.
                    selectedEntries = listOf(entry, target),
                    root = target,
                    preparations = preparations,
                ),
            )
        ) {
            is EntryMergePreparationResult.Ready -> result.editor
            is EntryMergePreparationResult.Rejected -> return null
        }
        val targetEditorEntry = editor.entries.firstOrNull { it.reference == editor.target } ?: return null
        return MergeWithSheet.Edit(
            entry = entry,
            editReference = editor.editReference,
            targetId = targetEditorEntry.entry.id,
            targetReference = targetEditorEntry.reference,
            targetLocked = editor.targetLocked,
            lock = editor.toMergeEditorLock(::sourceName),
            entries = editor.entries.map(::toEditorEntry).toImmutableList(),
            referencesById = editor.entries.associate { it.entry.id to it.reference },
            removedIds = emptySet(),
            libraryRemovalIds = emptySet(),
        )
    }

    private fun toEditorEntry(editorEntry: EntryMergeEditorEntry): MergeEditorEntry {
        val isExisting = editorEntry.origin == EntryMergeEditorEntryOrigin.EXISTING_MEMBER
        return MergeEditorEntry(
            id = editorEntry.entry.id,
            entry = editorEntry.entry,
            subtitle = editorEntry.mergeMemberSubtitle(context, sourceName(editorEntry.entry.source)),
            isRemovable = editorEntry.removable,
            isMember = isExisting,
            isNew = !isExisting,
            locked = editorEntry.locked,
        )
    }

    private fun sourceName(sourceId: Long): String = sourceManager.getDisplayInfo(sourceId).name
}

private const val LIKELY_TARGETS_SHOWN = 5

private fun Map<Long, EntryMergeEditorEntryReference>.referencesFor(
    entryIds: Collection<Long>,
): Set<EntryMergeEditorEntryReference> {
    val ids = entryIds.toSet()
    return filterKeys { it in ids }.values.toSet()
}

private fun Set<Long>.toggled(id: Long): Set<Long> = if (id in this) this - id else this + id
