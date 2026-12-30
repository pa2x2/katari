package eu.kanade.tachiyomi.ui.entry.merge

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.merge.EntryMergeCommitIntent
import app.katari.entry.interactions.merge.EntryMergeDissolveIntent
import app.katari.entry.interactions.merge.EntryMergeEditorProjection
import app.katari.entry.interactions.merge.EntryMergeFeature
import app.katari.entry.interactions.merge.EntryMergeNavigationFeature
import app.katari.entry.interactions.merge.EntryMergePreparationResult
import app.katari.entry.interactions.merge.EntryMergePrepareIntent
import app.katari.entry.interactions.merge.EntryMergeSubject
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.tachiyomi.ui.entry.EntryStateAccess
import eu.kanade.tachiyomi.ui.entry.members.EntryMembers
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.isUnreadAt
import tachiyomi.domain.entry.service.showsMergedMembersReversed
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource

/** The sheets an entry screen lists and manages its merge through. */
@AssistedInject
class EntryMergeModel(
    @Assisted private val scope: CoroutineScope,
    @Assisted private val context: PlatformContext,
    @Assisted private val state: EntryStateAccess,
    @Assisted private val members: EntryMembers,
    @Assisted private val snackbarHostState: SnackbarHostState,
    @Assisted private val mergeWith: MergeWithFlow,
    private val entryMergeFeature: EntryMergeFeature,
    private val entryMergeNavigationFeature: EntryMergeNavigationFeature,
    private val mergeEdits: MergeEdits,
    private val sourceManager: SourceManager,
) {

    @AssistedFactory
    fun interface Factory {
        fun create(
            scope: CoroutineScope,
            context: PlatformContext,
            state: EntryStateAccess,
            members: EntryMembers,
            snackbarHostState: SnackbarHostState,
            mergeWith: MergeWithFlow,
        ): EntryMergeModel
    }

    private val sheetState = MutableStateFlow<EntryMergeSheet?>(null)
    val sheet: StateFlow<EntryMergeSheet?> = sheetState.asStateFlow()

    private val mergedEntryMovedEvents = Channel<Long>(Channel.CONFLATED)

    /** Another title became the main one, here or on another device: the merged entry now shows under its id. */
    val mergedEntryMoved: Flow<Long> = mergedEntryMovedEvents.receiveAsFlow()

    init {
        scope.launchIO {
            members.mainTitleTakeovers().collectLatest { mainId ->
                // Leaving the page would close an open sheet with the changes made in it
                combine(sheetState, mergeWith.sheet) { own, joining -> own == null && joining == null }.first { it }
                mergedEntryMovedEvents.send(mainId)
            }
        }
    }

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
                        unreadCount = chapters.count { it.chapter.isUnreadAt(loaded.lockTime) },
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
            sheetState.value = EntryMergeSheet.Manage(mergeEdits.open(editor) ?: return@launchIO)
        }
    }

    fun updateManage(edit: MergeEdit) {
        sheetState.update { sheet -> (sheet as? EntryMergeSheet.Manage)?.copy(edit = edit) ?: sheet }
    }

    /** Saves Manage merge; a merged entry shown under another main title then shows under the new one. */
    fun saveManage() {
        val loaded = state.loaded ?: return
        val edit = (sheetState.value as? EntryMergeSheet.Manage)?.edit ?: return
        scope.launchIO {
            val saved = savedOrShown(mergeEdits.save(edit) { prepareExisting(loaded.entry) })
                ?: return@launchIO
            dismiss()
            // The main title taken out of the merge leaves no takeover to observe on its page
            val shownEntryId = saved.visibleEntryId
            if (!edit.unmerges && shownEntryId != null && shownEntryId != loaded.entry.id) {
                mergedEntryMovedEvents.trySend(shownEntryId)
            }
        }
    }

    private suspend fun prepareExisting(entry: Entry): EntryMergePreparationResult =
        entryMergeFeature.prepare(EntryMergePrepareIntent(listOf(entry)))

    /** [save] where it went through; otherwise null, with the sheet showing the merge as it is now, or closed. */
    private fun savedOrShown(save: MergeSave): MergeSave.Saved? {
        when (save) {
            is MergeSave.Saved -> return save
            is MergeSave.Open -> updateManage(save.edit)
            is MergeSave.Lapsed -> {
                dismiss()
                scope.launch {
                    snackbarHostState.showSnackbar(
                        context.stringResource(MR.strings.merge_not_saved_changed),
                        duration = SnackbarDuration.Long,
                    )
                }
            }
        }
        return null
    }

    /** Unmerges the merge at once, and offers to merge the same titles again in the same order. */
    fun unmergeAll() {
        val loaded = state.loaded ?: return
        val edit = (sheetState.value as? EntryMergeSheet.Manage)?.edit ?: return
        scope.launchIO {
            val unmerge = EntryMergeDissolveIntent(EntryMergeSubject(loaded.entry.profileId, loaded.entry.id))
            if (savedOrShown(mergeEdits.save(edit, unmerge) { prepareExisting(loaded.entry) }) == null) return@launchIO
            dismiss()
            val titles = edit.storedOrder.map { it.entry.entry }
            scope.launch {
                val picked = snackbarHostState.showSnackbar(
                    message = context.pluralStringResource(
                        MR.plurals.merge_unmerged,
                        titles.size,
                        titles.size,
                        edit.name,
                    ),
                    actionLabel = context.stringResource(MR.strings.action_undo),
                    duration = SnackbarDuration.Long,
                )
                if (picked) launchIO { remerge(titles, edit.main.entry.entry, edit.ownerId) }
            }
        }
    }

    /**
     * Merges [titles] again in their stored order, under [main] and with the name, notes and settings Unmerge gave back
     * to [ownerId]'s title.
     */
    private suspend fun remerge(titles: List<Entry>, main: Entry, ownerId: Long) {
        val editor = when (val result = entryMergeFeature.prepare(EntryMergePrepareIntent(titles, root = main))) {
            is EntryMergePreparationResult.Ready -> result.editor
            is EntryMergePreparationResult.Rejected -> return
        }
        val referencesById = editor.entries.associate { it.entry.id to it.reference }
        val ordered = titles.mapNotNull { referencesById[it.id] }
        if (ordered.size != editor.entries.size) return
        val _ = entryMergeFeature.execute(
            EntryMergeCommitIntent(
                editReference = editor.editReference,
                target = referencesById[main.id] ?: return,
                orderedEntries = ordered,
                owner = referencesById[ownerId] ?: return,
            ),
        )
    }

    /** The Root's id and [editor]'s titles in the order the merge sheets list them on [entry]'s screen. */
    private suspend fun sheetMembers(
        entry: Entry,
        editor: EntryMergeEditorProjection,
    ): Pair<Long, List<MergeMember>>? {
        val target = editor.entries.firstOrNull { it.reference == editor.target } ?: return null
        val mergeMembers = editor.entries.map { editorEntry ->
            val source = sourceManager.getDisplayInfo(editorEntry.entry.source)
            MergeMember(
                id = editorEntry.entry.id,
                reference = editorEntry.reference,
                entry = editorEntry.entry,
                title = entryMergeNavigationFeature.ownTitle(editorEntry.entry),
                subtitle = editorEntry.mergeMemberSubtitle(context, source.name),
                isSourceMissing = source.isMissing,
                removable = editorEntry.removable,
                locked = editorEntry.locked,
            )
        }.inMergeSheetOrder(entry, target.entry.id)
        return target.entry.id to mergeMembers
    }
}

/**
 * [this] stored merge order as the Titles sheet lists it: like the episode list, with the merged entry itself, which the
 * source keeps first, staying on top.
 */
private fun List<MergeMember>.inMergeSheetOrder(
    entry: Entry,
    targetId: Long,
): List<MergeMember> {
    if (!entry.showsMergedMembersReversed) return this
    val (target, others) = partition { it.id == targetId }
    return target + others.asReversed()
}
