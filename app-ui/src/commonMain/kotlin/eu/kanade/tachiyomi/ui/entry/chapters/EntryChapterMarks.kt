package eu.kanade.tachiyomi.ui.entry.chapters

import app.katari.entry.interactions.state.EntryBookmarkFeature
import app.katari.entry.interactions.state.EntryConsumptionFeature
import app.katari.entry.interactions.state.EntryConsumptionMarking
import app.katari.presentation.kit.feedback.SnackbarHostState
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.tachiyomi.ui.entry.EntryStateAccess
import eu.kanade.tachiyomi.ui.entry.marking.EntryChapters
import eu.kanade.tachiyomi.ui.entry.marking.EntryMarker
import kotlinx.coroutines.CoroutineScope
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryRepository

/** Marking an entry screen's chapters read or bookmarked, each on the member it belongs to. */
@AssistedInject
class EntryChapterMarks(
    @Assisted private val scope: CoroutineScope,
    @Assisted private val state: EntryStateAccess,
    @Assisted private val selection: EntryChapterSelection,
    @Assisted private val snackbarHostState: SnackbarHostState,
    private val marker: EntryMarker,
    private val entryRepository: EntryRepository,
    private val entryConsumptionFeature: EntryConsumptionFeature,
    private val entryBookmarkFeature: EntryBookmarkFeature,
) {

    @AssistedFactory
    fun interface Factory {
        fun create(
            scope: CoroutineScope,
            state: EntryStateAccess,
            selection: EntryChapterSelection,
            snackbarHostState: SnackbarHostState,
        ): EntryChapterMarks
    }

    fun markPreviousRead(pointer: EntryChapter) {
        val loaded = state.loaded ?: return
        val prevChapters = loaded.readingChaptersAround(pointer).map { it.chapter }
        val pointerPos = prevChapters.indexOf(pointer)
        if (pointerPos == -1) return
        selection.setAll(false)
        marker.markChapters(scope, snackbarHostState, consumed = true) {
            prevChapters.take(pointerPos).byMember()
        }
    }

    /** One chapter offers Undo only when its place is lost: marking it again brings back anything else. */
    fun markRead(chapters: List<EntryChapter>, read: Boolean) {
        selection.setAll(false)
        marker.markChapters(
            scope = scope,
            snackbarHostState = snackbarHostState,
            consumed = read,
            offerUndo = { markings -> chapters.size > 1 || markings.any(EntryConsumptionMarking::losesPlace) },
        ) { chapters.byMember() }
    }

    /** Forgets how far [chapter] got, so it opens from its beginning. */
    suspend fun startOver(chapter: EntryChapter) {
        listOf(chapter).byMember().forEach { (entry, chapters) ->
            val _ = entryConsumptionFeature.setConsumed(entry, chapters, consumed = false)
        }
    }

    private suspend fun List<EntryChapter>.byMember(): List<EntryChapters> =
        groupBy(EntryChapter::entryId).mapNotNull { (memberEntryId, chapters) ->
            entryRepository.getEntryById(memberEntryId)?.let { EntryChapters(it, chapters) }
        }

    fun bookmark(chapters: List<EntryChapter>, bookmarked: Boolean) {
        scope.launchIO {
            chapters.byMember().forEach { (entry, memberChapters) ->
                val _ = entryBookmarkFeature.setBookmarked(entry, memberChapters, bookmarked)
            }
        }
        selection.setAll(false)
    }
}
