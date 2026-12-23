package app.katari.entry.interactions.anime.child

import app.katari.entry.interactions.anime.state.durationMs
import app.katari.entry.interactions.anime.state.placeIn
import app.katari.entry.interactions.child.EntryChildListRequest
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.EntryChildProgressRequest
import app.katari.entry.interactions.runtime.EntryChildListProcessor
import app.katari.entry.interactions.runtime.EntryChildProgressProcessor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.sortedForMergedDisplay
import tachiyomi.domain.entry.service.sortedForReading
import tachiyomi.i18n.*

internal class AnimeChildListProcessor(
    private val entryProgressRepository: EntryProgressRepository,
) : EntryChildListProcessor, EntryChildProgressProcessor {

    override fun sortedForReading(
        entry: Entry,
        chapters: List<EntryChapter>,
        memberIds: List<Long>,
        reading: MergedReading,
    ): List<EntryChapter> {
        return chapters.sortedForReading(entry, reading, memberIds)
    }

    override fun sortedForDisplay(request: EntryChildListRequest): List<EntryChapter> = with(request) {
        chapters.sortedForMergedDisplay(entry, reading, memberIds, allChapters)
    }

    override fun progressLabels(request: EntryChildProgressRequest): Flow<Map<Long, EntryChildProgressLabel>> {
        val stateFlows = request.memberIds
            .distinct()
            .map(entryProgressRepository::getByEntryIdAsFlow)

        if (stateFlows.isEmpty()) {
            return flowOf(emptyMap())
        }

        return combine(stateFlows) { statesByMember ->
            val playbackStates = statesByMember.flatMap { it }
            val playbackStateByChapterId = playbackStates.associateBy { it.chapterId }

            request.chapters.mapNotNull { episode ->
                val playbackState = playbackStateByChapterId[episode.id] ?: return@mapNotNull null
                if (episode.read != playbackState.completed) return@mapNotNull null
                val placeMs = playbackState.placeIn(playbackStates)
                if (placeMs <= 0L) return@mapNotNull null

                episode.id to EntryChildProgressLabel.Playback(
                    positionMs = placeMs,
                    durationMs = playbackState.durationMs.takeIf { it > 0L },
                )
            }.toMap()
        }
    }
}
