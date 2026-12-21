package app.katari.entry.interactions.navigation

import app.katari.core.platform.PlatformContext
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

internal class DefaultEntryContinueFeature(
    private val applicableTypes: Set<EntryType>,
    private val interaction: EntryContinueInteraction,
    private val batchPreparation: EntryContinueBatchPreparation,
    private val openFeature: EntryOpenFeature,
) : EntryContinueFeature {
    init {
        require(applicableTypes.all(openFeature::isApplicable)) {
            "Continue picks children of ${applicableTypes.filterNot(openFeature::isApplicable)}, which nothing opens"
        }
    }

    override fun isApplicable(type: EntryType): Boolean = type in applicableTypes

    override suspend fun nextTarget(entry: Entry): EntryContinueTargetResult {
        return nextTargets(listOf(entry)).getValue(entry.id)
    }

    override suspend fun nextTargets(entries: List<Entry>): Map<Long, EntryContinueTargetResult> {
        val preparedByEntryId = batchPreparation.prepare(entries.filter { it.type in applicableTypes })
        return entries.associate { entry ->
            entry.id to when (entry.type) {
                !in applicableTypes -> EntryContinueTargetResult.Inapplicable
                else -> findNext(entry, preparedByEntryId.getValue(entry.id))
                    ?.let(EntryContinueTargetResult::Available)
                    ?: EntryContinueTargetResult.NoNext
            }
        }
    }

    override suspend fun canContinue(entries: List<Entry>): Map<Long, Boolean> {
        val applicableEntries = entries.filter { it.type in applicableTypes }
        val preparedByEntryId = batchPreparation.prepareAvailability(applicableEntries)
        return applicableEntries.associate { entry ->
            entry.id to (findNext(entry, preparedByEntryId.getValue(entry.id)) != null)
        }
    }

    private fun findNext(entry: Entry, prepared: EntryContinuePreparedInput): EntryChapter? {
        return interaction.findNext(entry, prepared.chapters, prepared.progressStates, prepared.mergeKind)
    }

    override suspend fun continueEntry(context: PlatformContext, entry: Entry): EntryContinueResult {
        return when (val target = nextTarget(entry)) {
            EntryContinueTargetResult.Inapplicable -> EntryContinueResult.Inapplicable
            EntryContinueTargetResult.NoNext -> EntryContinueResult.NoNext
            is EntryContinueTargetResult.Available -> when (openFeature.open(context, entry, target.chapter)) {
                EntryOpenResult.Opened -> EntryContinueResult.Opened(target.chapter)
                EntryOpenResult.ViewerUnavailable -> EntryContinueResult.ViewerUnavailable
                EntryOpenResult.Inapplicable -> error("Continue applies to ${entry.type}, but opening doesn't")
            }
        }
    }
}
