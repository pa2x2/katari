package eu.kanade.tachiyomi.ui.entry.activity

import app.katari.entry.interactions.statistics.EntryStatisticsFeature
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.statistics.entry.EntryActivityRepository
import tachiyomi.domain.statistics.entry.EntryCatchUpEstimate
import tachiyomi.domain.statistics.entry.EntryChapterDuration
import tachiyomi.domain.statistics.entry.EntryChapterRuntime

/** How long one title's chapters took, and how long the others are estimated to take. */
@Inject
class EntryChapterTimes(
    private val repository: EntryActivityRepository,
    private val progressRepository: EntryProgressRepository,
    private val statisticsFeature: EntryStatisticsFeature,
) {
    /** @param memberIds the merged title's members, or the entry alone. */
    fun subscribe(type: EntryType, memberIds: List<Long>): Flow<Times> = combine(
        repository.subscribeChapterDurations(memberIds),
        subscribeChapterRuntimes(type, memberIds),
    ) { durations, runtimes ->
        Times(spent = durations, catchUp = EntryCatchUpEstimate.of(runtimes, durations))
    }

    private fun subscribeChapterRuntimes(type: EntryType, memberIds: List<Long>): Flow<List<EntryChapterRuntime>> {
        val reader = statisticsFeature.contribution(type)?.chapterRuntime ?: return flowOf(emptyList())
        return combine(memberIds.map(progressRepository::getByEntryIdAsFlow)) { members ->
            // Nothing keeps a chapter to one saved state; the one played last says the most about it
            members.asList().flatten()
                .sortedBy(EntryProgressState::locatorUpdatedAt)
                .mapNotNull(reader::read)
                .associateBy(EntryChapterRuntime::chapterId)
                .values
                .toList()
        }
    }

    class Times(
        /** Of each chapter that was opened for any time, read or not. */
        val spent: List<EntryChapterDuration>,
        val catchUp: EntryCatchUpEstimate,
    )
}
