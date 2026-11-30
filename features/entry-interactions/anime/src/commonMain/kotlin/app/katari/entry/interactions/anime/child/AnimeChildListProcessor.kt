package app.katari.entry.interactions.anime.child

import app.katari.entry.interactions.anime.state.durationMs
import app.katari.entry.interactions.anime.state.hasPartialAnimeProgress
import app.katari.entry.interactions.anime.state.positionMs
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.EntryChildProgressRequest
import app.katari.entry.interactions.runtime.EntryChildListProcessor
import app.katari.entry.interactions.runtime.EntryChildProgressProcessor
import eu.kanade.tachiyomi.ui.video.player.playback.formatPlaybackTimestamp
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

    override fun sortedForDisplay(
        entry: Entry,
        chapters: List<EntryChapter>,
        memberIds: List<Long>,
        reading: MergedReading,
    ): List<EntryChapter> {
        return chapters.sortedForMergedDisplay(entry, reading, memberIds)
    }

    override fun progressLabels(request: EntryChildProgressRequest): Flow<Map<Long, EntryChildProgressLabel>> {
        val stateFlows = request.memberIds
            .distinct()
            .map(entryProgressRepository::getByEntryIdAsFlow)

        if (stateFlows.isEmpty()) {
            return flowOf(emptyMap())
        }

        return combine(stateFlows) { statesByMember ->
            val playbackStateByChapterId = statesByMember
                .flatMap { it }
                .associateBy { it.chapterId }

            request.chapters.mapNotNull { episode ->
                if (episode.read) return@mapNotNull null

                val playbackState = playbackStateByChapterId[episode.id] ?: return@mapNotNull null
                if (!playbackState.hasPartialAnimeProgress) return@mapNotNull null

                val position = formatPlaybackTimestamp(playbackState.positionMs)
                val label = if (playbackState.durationMs > 0L) {
                    EntryChildProgressLabel(
                        resource = MR.strings.episode_progress_timestamp,
                        args = listOf(position, formatPlaybackTimestamp(playbackState.durationMs)),
                    )
                } else {
                    EntryChildProgressLabel(
                        resource = MR.strings.episode_progress_position,
                        args = listOf(position),
                    )
                }

                episode.id to label
            }.toMap()
        }
    }
}
