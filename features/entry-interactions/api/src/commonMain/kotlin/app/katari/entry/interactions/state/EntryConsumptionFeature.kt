package app.katari.entry.interactions.state

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** Feature-owned consumed-state eligibility, mutation, and lifecycle boundary. */
interface EntryConsumptionFeature {
    fun isApplicable(type: EntryType): Boolean

    fun canSetConsumed(
        type: EntryType,
        status: EntryConsumptionStatus,
        consumed: Boolean,
    ): Boolean

    suspend fun setConsumed(
        entry: Entry,
        children: List<EntryChapter>,
        consumed: Boolean,
    ): EntryConsumptionResult

    /**
     * [setConsumed] that can still be taken back: what can't be undone, such as deleting downloads, waits for
     * [EntryConsumptionMarking.settle]. Null when nothing changed.
     */
    suspend fun mark(
        entry: Entry,
        children: List<EntryChapter>,
        consumed: Boolean,
    ): EntryConsumptionMarking?
}

/** One marking made by [EntryConsumptionFeature.mark], which ends with either [undo] or [settle]. */
interface EntryConsumptionMarking {
    val children: List<EntryChapter>

    /** Whether one of [children] was started and unfinished, so its place is lost without [undo]. */
    val losesPlace: Boolean

    /** Brings back marks and places, except of children read, watched or marked again since. */
    suspend fun undo()

    suspend fun settle()
}

sealed interface EntryConsumptionResult {
    data class Changed(val children: List<EntryChapter>) : EntryConsumptionResult

    data object NoChange : EntryConsumptionResult

    data class Inapplicable(val type: EntryType) : EntryConsumptionResult
}
