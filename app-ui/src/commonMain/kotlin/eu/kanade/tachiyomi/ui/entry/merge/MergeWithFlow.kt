package eu.kanade.tachiyomi.ui.entry.merge

import app.katari.entry.interactions.merge.EntryMergeCandidateFeature
import app.katari.entry.interactions.merge.EntryMergeFeature
import app.katari.entry.interactions.merge.EntryMergeMemberPreparationIntent
import app.katari.entry.interactions.merge.EntryMergePreparationResult
import app.katari.entry.interactions.merge.EntryMergePrepareIntent
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.presentation.entry.components.LikelyMergeTarget
import eu.kanade.presentation.entry.components.MergeTarget
import eu.kanade.presentation.entry.components.MergeTargetSearchController
import eu.kanade.presentation.entry.components.buildMergeTargets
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
 * confirm. A screen shows [sheet], [nothingToMerge] and [lapsed] through `MergeWithSheets`.
 */
@AssistedInject
class MergeWithFlow(
    @Assisted private val scope: CoroutineScope,
    /** Runs once a merge is saved, such as the library clearing its selection. */
    @Assisted private val onMerged: () -> Unit,
    private val entryMergeFeature: EntryMergeFeature,
    private val mergeEdits: MergeEdits,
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

    private val lapsedEvents = Channel<Unit>(Channel.CONFLATED)

    /** The titles changed while their merge was open and can't be merged any more, so it closed unsaved. */
    val lapsed: Flow<Unit> = lapsedEvents.receiveAsFlow()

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

    fun update(edit: MergeEdit) {
        sheetState.update { sheet -> (sheet as? MergeWithSheet.Edit)?.copy(edit = edit) ?: sheet }
    }

    fun confirm() {
        val editor = sheetState.value as? MergeWithSheet.Edit ?: return
        scope.launchIO {
            val save = mergeEdits.save(editor.edit) { prepare(editor.entry, editor.target, editor.categoryIds) }
            when (save) {
                is MergeSave.Saved -> {
                    dismiss()
                    onMerged()
                }
                is MergeSave.Open -> update(save.edit)
                is MergeSave.Lapsed -> {
                    dismiss()
                    lapsedEvents.trySend(Unit)
                }
            }
        }
    }

    /** The merge [entry] makes with [target], [target] as its root; [entry] joins [targetCategoryIds] if not in the library. */
    private suspend fun createEditor(entry: Entry, target: Entry, targetCategoryIds: List<Long>): MergeWithSheet.Edit? {
        val categoryIds = targetCategoryIds.ifEmpty {
            categoryRepository.getCategoriesByEntryId(target.id).map { it.id }
        }
        val editor = when (val result = prepare(entry, target, categoryIds)) {
            is EntryMergePreparationResult.Ready -> result.editor
            is EntryMergePreparationResult.Rejected -> return null
        }
        return MergeWithSheet.Edit(
            entry = entry,
            target = target,
            categoryIds = categoryIds,
            edit = mergeEdits.open(editor) ?: return null,
        )
    }

    private suspend fun prepare(entry: Entry, target: Entry, categoryIds: List<Long>): EntryMergePreparationResult {
        val preparations = if (entry.favorite) {
            emptyList()
        } else {
            listOf(EntryMergeMemberPreparationIntent(entry, categoryIds))
        }
        return entryMergeFeature.prepare(
            EntryMergePrepareIntent(
                // The entry being added goes first, so it tops the editor whether the target is merged yet or not.
                selectedEntries = listOf(entry, target),
                root = target,
                preparations = preparations,
            ),
        )
    }

    private fun sourceName(sourceId: Long): String = sourceManager.getDisplayInfo(sourceId).name
}

private const val LIKELY_TARGETS_SHOWN = 5
