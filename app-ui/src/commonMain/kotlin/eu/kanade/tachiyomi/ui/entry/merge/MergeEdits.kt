package eu.kanade.tachiyomi.ui.entry.merge

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.merge.EntryMergeEditorEntry
import app.katari.entry.interactions.merge.EntryMergeEditorEntryOrigin
import app.katari.entry.interactions.merge.EntryMergeEditorProjection
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.entry.components.MergeEditorEntry
import eu.kanade.presentation.entry.components.toMergeEditorLock
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.service.showsMergedMembersReversed
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource

/** Opens the Merge and Manage merge sheets' [MergeEdit] for a merge the Merge feature prepared. */
@Inject
class MergeEdits(
    private val context: PlatformContext,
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
            lock = editor.toMergeEditorLock(::sourceName),
            keptName = main.entry.displayName.takeIf { exists },
            keptSortDescending = main.entry.sortDescending().takeIf { exists },
            listedReversed = listedReversed,
        )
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

private const val PREVIEW_CHAPTERS = 2
