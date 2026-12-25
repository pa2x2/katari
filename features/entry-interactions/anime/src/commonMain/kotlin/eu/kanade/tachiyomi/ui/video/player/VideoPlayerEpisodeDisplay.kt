package eu.kanade.tachiyomi.ui.video.player

import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.anime.state.lastWatchedAt
import app.katari.entry.interactions.anime.state.positionMs
import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.child.EntryChildListRequest
import app.katari.entry.interactions.child.EntryChildListResult
import app.katari.entry.interactions.child.EntryChildListRow
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryChapterGroup
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.model.isLockedAt
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.areInSeveralLanguages
import tachiyomi.domain.entry.service.chapterSections
import tachiyomi.domain.entry.service.sortedForReading

internal data class VideoPlayerEpisodeDisplayData(
    val chapters: List<EntryChapter>,
    val playbackStateByChapterId: Map<Long, EntryProgressState>,
    val primaryChapterId: Long?,
    val chapterListItems: List<VideoPlayerEpisodeListEntry>,
    val playingGroupId: ChapterGroupId?,
)

internal fun buildVideoPlayerEpisodeDisplayData(
    entry: Entry,
    chapters: List<EntryChapter>,
    memberIds: List<Long>,
    memberTitleById: Map<Long, String>,
    memberSourceNameById: Map<Long, String>,
    playbackStates: List<EntryProgressState>,
    playingEpisodeId: Long,
    isShown: (EntryChapter) -> Boolean,
    chapterGroups: List<EntryChapterGroup>,
    allChapters: List<EntryChapter>,
    childListFeature: EntryChildListFeature,
    reading: MergedReading,
    /** When the episodes' locks are read, so ones locked then stay out of the unwatched counts. */
    now: Long,
): VideoPlayerEpisodeDisplayData {
    val playbackStateByEpisodeId = playbackStates
        .mapNotNull { state -> state.chapterId?.let { it to state } }
        .toMap()
    // The playing episode stays listed even when the filters hide it, like in episodeWindow
    val filteredEpisodes = chapters.filter { it.id == playingEpisodeId || isShown(it) }
    val rows = when (
        val result = childListFeature.displayList(
            EntryChildListRequest(
                entry = entry,
                chapters = filteredEpisodes,
                reading = reading,
                memberIds = memberIds,
                memberTitleById = memberTitleById,
                includeGaps = false,
                chapterGroups = chapterGroups,
                allChapters = allChapters,
            ),
        )
    ) {
        is EntryChildListResult.Available -> result.display.rows
        is EntryChildListResult.Inapplicable -> emptyList()
    }
    val displayedEpisodes = rows.mapNotNull { (it as? EntryChildListRow.Child)?.chapter }
    val sections = allChapters.chapterSections()

    return VideoPlayerEpisodeDisplayData(
        chapters = displayedEpisodes,
        playbackStateByChapterId = playbackStateByEpisodeId,
        primaryChapterId = selectPrimaryEpisodeIdForDisplay(
            episodes = filteredEpisodes.sortedForReading(entry, reading, memberIds, complete = chapters),
            playbackStateByEpisodeId = playbackStateByEpisodeId,
        ),
        chapterListItems = rows.toEpisodeListItems(
            episodes = displayedEpisodes,
            sections = sections,
            merged = memberIds.size > 1,
            memberSourceNameById = memberSourceNameById,
            severalLanguages = chapters.areInSeveralLanguages(),
            now = now,
        ),
        playingGroupId = sections[playingEpisodeId],
    )
}

private fun List<EntryChildListRow>.toEpisodeListItems(
    episodes: List<EntryChapter>,
    /** The section each of the entry's episodes is listed in, by ID. */
    sections: Map<Long, ChapterGroupId>,
    merged: Boolean,
    memberSourceNameById: Map<Long, String>,
    severalLanguages: Boolean,
    now: Long,
): List<VideoPlayerEpisodeListEntry> {
    val unwatched = { episode: EntryChapter -> !episode.read && !episode.isLockedAt(now) }
    val episodesByMember = episodes.groupBy(EntryChapter::entryId)
    val episodesByGroup = episodes.groupBy { sections[it.id] }
    return mapNotNull { row ->
        when (row) {
            is EntryChildListRow.Child -> VideoPlayerEpisodeListEntry.Item(
                row.chapter,
                language = row.chapter.language.takeIf { severalLanguages },
            )
            is EntryChildListRow.MemberHeader -> {
                val memberEpisodes = episodesByMember[row.entryId].orEmpty()
                VideoPlayerEpisodeListEntry.MemberHeader(
                    animeId = row.entryId,
                    title = row.title,
                    sourceName = memberSourceNameById[row.entryId],
                    episodeCount = memberEpisodes.size,
                    unwatchedCount = memberEpisodes.count(unwatched),
                )
            }
            is EntryChildListRow.GroupHeader -> {
                val groupEpisodes = episodesByGroup[row.section].orEmpty()
                VideoPlayerEpisodeListEntry.GroupHeader(
                    group = row.section,
                    title = row.title,
                    episodeCount = groupEpisodes.size,
                    unwatchedCount = groupEpisodes.count(unwatched),
                    nested = merged,
                )
            }
            is EntryChildListRow.MissingCount, is EntryChildListRow.HiddenCount -> null
        }
    }
}

@Immutable
internal sealed class VideoPlayerEpisodeListEntry {
    @Immutable
    data class MemberHeader(
        val animeId: Long,
        val title: String,
        /** Null when every member comes from one source. */
        val sourceName: String?,
        val episodeCount: Int,
        val unwatchedCount: Int,
    ) : VideoPlayerEpisodeListEntry()

    /** A null [title] heads a run of episodes in no group, and an [episodeCount] of 0 a group with none yet. */
    @Immutable
    data class GroupHeader(
        val group: ChapterGroupId,
        val title: ChapterGroupTitle?,
        val episodeCount: Int,
        val unwatchedCount: Int,
        /** Inside its merged member's card. */
        val nested: Boolean,
    ) : VideoPlayerEpisodeListEntry()

    @Immutable
    data class Item(
        val episode: EntryChapter,
        /** The language it is in, while the list is in several. */
        val language: String?,
    ) : VideoPlayerEpisodeListEntry()
}

private fun selectPrimaryEpisodeIdForDisplay(
    episodes: List<EntryChapter>,
    playbackStateByEpisodeId: Map<Long, EntryProgressState>,
): Long? {
    val inProgressEpisode = episodes
        .asSequence()
        .mapNotNull { episode ->
            val playbackState = playbackStateByEpisodeId[episode.id] ?: return@mapNotNull null
            if (playbackState.completed || playbackState.positionMs <= 0L) return@mapNotNull null
            episode to playbackState
        }
        .maxByOrNull { (_, playbackState) -> playbackState.lastWatchedAt }
        ?.first
    if (inProgressEpisode != null) {
        return inProgressEpisode.id
    }

    return episodes.firstOrNull { !it.read }?.id ?: episodes.firstOrNull()?.id
}
