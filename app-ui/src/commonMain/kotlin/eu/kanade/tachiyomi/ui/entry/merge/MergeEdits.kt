package eu.kanade.tachiyomi.ui.entry.merge

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.merge.EntryMergeEditorEntry
import app.katari.entry.interactions.merge.EntryMergeEditorEntryOrigin
import app.katari.entry.interactions.merge.EntryMergeEditorProjection
import app.katari.entry.interactions.merge.EntryMergeExecutionResult
import app.katari.entry.interactions.merge.EntryMergeFeature
import app.katari.entry.interactions.merge.EntryMergeNavigationFeature
import app.katari.entry.interactions.merge.EntryMergePreparationResult
import app.katari.entry.interactions.merge.EntryMergeWorkflowIntent
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.entry.components.MergeEditorEntry
import eu.kanade.presentation.entry.components.toMergeEditorLock
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.service.showsMergedMembersReversed
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource

/** Opens the Merge and Manage merge sheets' [MergeEdit] for a merge the Merge feature prepared, and saves it. */
@Inject
class MergeEdits(
    private val context: PlatformContext,
    private val entryMergeFeature: EntryMergeFeature,
    private val entryMergeNavigationFeature: EntryMergeNavigationFeature,
    private val sourceManager: SourceManager,
    private val getEntryWithChapters: GetEntryWithChapters,
) {

    /**
     * The edit of [editor]'s merge, its titles in the order the editor gives them. A merge that exists lists them as its
     * merged entry shows them: a source's merge sorted newest first from the bottom up, its main title kept on top.
     */
    suspend fun open(editor: EntryMergeEditorProjection): MergeEdit? {
        val main = editor.entries.firstOrNull { it.reference == editor.target } ?: return null
        val exists = editor.entries.any { it.origin == EntryMergeEditorEntryOrigin.EXISTING_MEMBER }
        val listedReversed = exists && main.entry.showsMergedMembersReversed
        val titles = editor.entries.map { it.toEditTitle() }
            .let { titles ->
                if (!listedReversed) return@let titles
                val (top, others) = titles.partition { it.id == main.entry.id }
                top + others.asReversed()
            }
        return MergeEdit(
            editReference = editor.editReference,
            titles = titles.toImmutableList(),
            mainId = main.entry.id,
            mainLocked = editor.targetLocked,
            ownerId = editor.entries.first { it.reference == editor.owner }.entry.id,
            lock = editor.toMergeEditorLock(::sourceName),
            keptName = main.entry.displayName.takeIf { exists },
            keptChapterFlags = main.entry.chapterFlags.takeIf { exists },
            listedReversed = listedReversed,
        )
    }

    /**
     * Saves [edit], or does [intent] with its merge instead, such as unmerging it. Its titles may have changed since the
     * sheet opened, as when sync brought another device's merge: then nothing is saved, and the merge that [prepare]
     * makes of the same titles now comes back for the sheet to show instead.
     */
    suspend fun save(
        edit: MergeEdit,
        intent: EntryMergeWorkflowIntent = edit.commitIntent(),
        prepare: suspend () -> EntryMergePreparationResult,
    ): MergeSave = when (val result = entryMergeFeature.execute(intent)) {
        is EntryMergeExecutionResult.Applied -> MergeSave.Saved(result.outcome.visibleSubject?.entryId)
        is EntryMergeExecutionResult.OperationalFailure ->
            MergeSave.Open(edit.copy(notice = MergeEditNotice.NOT_SAVED))
        EntryMergeExecutionResult.Conflict, is EntryMergeExecutionResult.Rejected -> when (val now = prepare()) {
            is EntryMergePreparationResult.Rejected -> MergeSave.Lapsed(now)
            is EntryMergePreparationResult.Ready -> reopened(edit, now.editor)
        }
    }

    private suspend fun reopened(edit: MergeEdit, editor: EntryMergeEditorProjection): MergeSave {
        val now = open(editor) ?: return MergeSave.Lapsed(refusal = null)
        // Another device may have made the very same merge meanwhile
        if (edit.makes(now)) return MergeSave.Saved(now.mainId)
        return MergeSave.Open(now.copy(notice = MergeEditNotice.TITLES_CHANGED))
    }

    private suspend fun EntryMergeEditorEntry.toEditTitle(): MergeEditTitle {
        // A title from Browse that isn't stored yet has no chapters to count
        val chapters = if (entry.id > 0L) getEntryWithChapters.awaitChapters(entry, bypassMerge = true) else null
        val sourceName = sourceName(entry.source)
        return MergeEditTitle(
            reference = reference,
            entry = MergeEditorEntry(
                id = entry.id,
                entry = entry,
                subtitle = if (unlisted) {
                    context.stringResource(
                        MR.strings.merge_editor_unlisted,
                        sourceName,
                    )
                } else {
                    sourceName
                },
                titleOverride = entryMergeNavigationFeature.ownTitle(entry),
            ),
            inMerge = origin == EntryMergeEditorEntryOrigin.EXISTING_MEMBER,
            removable = removable,
            removableFromLibrary = removableFromLibrary,
            locked = locked,
            chapterCount = chapters?.size?.takeIf { it > 0 },
            previewChapters = chapters.orEmpty().take(PREVIEW_CHAPTERS).map { it.name }.toImmutableList(),
        )
    }

    private fun sourceName(sourceId: Long): String = sourceManager.getDisplayInfo(sourceId).name
}

/** What became of saving a [MergeEdit]. */
sealed interface MergeSave {
    /** Saved: the merge shows under the entry [visibleEntryId], null where none is left to show. */
    data class Saved(val visibleEntryId: Long?) : MergeSave

    /** Not saved: the sheet stays open and shows [edit], which says why. */
    data class Open(val edit: MergeEdit) : MergeSave

    /** Not saved, and its titles can't be merged any more, for the reason [refusal] gives where it is known. */
    data class Lapsed(val refusal: EntryMergePreparationResult.Rejected?) : MergeSave
}

private const val PREVIEW_CHAPTERS = 2
