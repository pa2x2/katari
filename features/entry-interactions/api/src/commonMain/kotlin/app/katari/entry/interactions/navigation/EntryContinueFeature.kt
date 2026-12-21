package app.katari.entry.interactions.navigation

import app.katari.core.platform.PlatformContext
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** Feature-owned gate for finding and opening the next child of an Entry. */
interface EntryContinueFeature {
    fun isApplicable(type: EntryType): Boolean

    suspend fun nextTarget(entry: Entry): EntryContinueTargetResult

    suspend fun nextTargets(entries: List<Entry>): Map<Long, EntryContinueTargetResult> {
        return entries.associate { entry -> entry.id to nextTarget(entry) }
    }

    /**
     * Whether [nextTarget] would find a child for each of [entries] of an applicable type, by ID, without working out
     * which: cheaper than [nextTargets] for many entries.
     */
    suspend fun canContinue(entries: List<Entry>): Map<Long, Boolean>

    /** Opens the next child of [entry]. Call it on the main thread, which [EntryOpenFeature.open] needs. */
    suspend fun continueEntry(context: PlatformContext, entry: Entry): EntryContinueResult
}

sealed interface EntryContinueTargetResult {
    data object Inapplicable : EntryContinueTargetResult
    data object NoNext : EntryContinueTargetResult
    data class Available(val chapter: EntryChapter) : EntryContinueTargetResult
}

sealed interface EntryContinueResult {
    data object Inapplicable : EntryContinueResult

    data object NoNext : EntryContinueResult

    data class Opened(val chapter: EntryChapter) : EntryContinueResult

    /** There is a child to continue with, but this platform doesn't have the type's reader or player yet. */
    data object ViewerUnavailable : EntryContinueResult
}
