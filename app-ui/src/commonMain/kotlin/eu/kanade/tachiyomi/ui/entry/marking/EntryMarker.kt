package eu.kanade.tachiyomi.ui.entry.marking

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.presentation.EntryMarkedVocabulary
import app.katari.entry.interactions.presentation.EntryTypePresentationFeature
import app.katari.entry.interactions.state.EntryConsumptionFeature
import app.katari.entry.interactions.state.EntryConsumptionMarking
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import dev.icerock.moko.resources.PluralsResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.presentation.entry.selectionEntryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import kotlin.time.Duration.Companion.minutes

/**
 * Marks chapters read or unread at once and offers Undo in a snackbar. The latest marking that offers it is the only
 * one that can be taken back; an earlier one settles when the next begins, wherever that is made.
 */
@Inject
@SingleIn(AppScope::class)
class EntryMarker(
    private val consumptionFeature: EntryConsumptionFeature,
    private val presentationFeature: EntryTypePresentationFeature,
    private val context: PlatformContext,
) {
    private var undoOffer: Job? = null

    /** @param offerUndo whether a marking is worth an Undo; one that isn't settles silently. */
    fun markChapters(
        scope: CoroutineScope,
        snackbarHostState: SnackbarHostState,
        consumed: Boolean,
        offerUndo: (List<EntryConsumptionMarking>) -> Boolean = { true },
        chapters: suspend () -> List<EntryChapters>,
    ) = mark(scope, snackbarHostState, consumed, EntryMarkedVocabulary::childrenPlural, offerUndo) {
        chapters().map { MarkedPart(it.entry.type, listOf(it)) { markings -> markings.countOf(it.chapters) } }
    }

    /** Marks every chapter of each of [titles], a title being one entry or all the members of a merged one. */
    fun markTitles(
        scope: CoroutineScope,
        snackbarHostState: SnackbarHostState,
        consumed: Boolean,
        titles: suspend () -> List<List<EntryChapters>>,
    ) = mark(scope, snackbarHostState, consumed, EntryMarkedVocabulary::titlesPlural, { true }) {
        titles().mapNotNull { members ->
            members.firstOrNull()?.let { MarkedPart(it.entry.type, members) { 1 } }
        }
    }

    private fun mark(
        scope: CoroutineScope,
        snackbarHostState: SnackbarHostState,
        consumed: Boolean,
        plural: (EntryMarkedVocabulary) -> PluralsResource,
        offerUndo: (List<EntryConsumptionMarking>) -> Boolean,
        parts: suspend () -> List<MarkedPart>,
    ) {
        // Undispatched, so a scope that ends right after the tap still marks
        val _ = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val markings = mutableListOf<EntryConsumptionMarking>()
            val types = mutableSetOf<EntryType>()
            var count = 0
            var undone = false
            try {
                withContext(NonCancellable + Dispatchers.IO) {
                    parts().forEach { part ->
                        val marked = part.chapters.mapNotNull {
                            consumptionFeature.mark(it.entry, it.chapters, consumed)
                        }
                        if (marked.isEmpty()) return@forEach
                        markings += marked
                        types += part.type
                        count += part.count(marked)
                    }
                }
                if (markings.isNotEmpty() && offerUndo(markings)) {
                    undoOffer?.cancel()
                    undoOffer = coroutineContext.job
                    val presentation = types.selectionEntryTypePresentation(presentationFeature)
                    val vocabulary = if (consumed) presentation.markedConsumed else presentation.markedUnconsumed
                    // A waiting message, such as a finished library update's, would hold this one back
                    snackbarHostState.dismissCurrent()
                    undone = withTimeoutOrNull(LONGEST_OFFER) {
                        snackbarHostState.showSnackbar(
                            message = context.pluralStringResource(plural(vocabulary), count, count),
                            actionLabel = context.stringResource(MR.strings.action_undo),
                            duration = SnackbarDuration.Long,
                        )
                    } == true
                }
            } finally {
                withContext(NonCancellable + Dispatchers.IO) {
                    markings.forEach { if (undone) it.undo() else it.settle() }
                }
            }
        }
    }

    private class MarkedPart(
        val type: EntryType,
        val chapters: List<EntryChapters>,
        val count: (List<EntryConsumptionMarking>) -> Int,
    )

    private companion object {
        /** The snackbar's own time restarts whenever its screen comes back, so another screen can't keep it forever. */
        val LONGEST_OFFER = 1.minutes
    }
}

data class EntryChapters(val entry: Entry, val chapters: List<EntryChapter>)

/** The changed ones of [asked]; the copies marked along in a versions merge don't count, unless only they changed. */
private fun List<EntryConsumptionMarking>.countOf(asked: List<EntryChapter>): Int {
    val ids = asked.mapTo(mutableSetOf(), EntryChapter::id)
    return sumOf { marking -> marking.children.count { it.id in ids } }.coerceAtLeast(1)
}
