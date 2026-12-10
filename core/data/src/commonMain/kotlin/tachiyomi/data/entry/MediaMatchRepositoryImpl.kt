package tachiyomi.data.entry

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.Media_matches
import tachiyomi.domain.entry.model.MatchedMedia
import tachiyomi.domain.entry.model.MediaMatch
import tachiyomi.domain.entry.model.MediaPlacement
import tachiyomi.domain.entry.repository.MediaMatchRepository

@Inject
@SingleIn(AppScope::class)
class MediaMatchRepositoryImpl(
    private val handler: DatabaseHandler,
) : MediaMatchRepository {

    override suspend fun get(entryId: Long, groupKey: String?): MediaMatch? {
        return handler.awaitOneOrNull { media_matchesQueries.get(entryId, groupKey.orEmpty()) }?.toMatch()
    }

    override suspend fun getPickedByEntryId(entryId: Long): List<MediaMatch> {
        return handler.awaitList { media_matchesQueries.getPickedByEntryId(entryId) }.map { it.toMatch() }
    }

    override suspend fun upsert(match: MediaMatch) {
        val media = match.media
        handler.await {
            media_matchesQueries.upsert(
                entryId = match.entryId,
                groupKey = match.groupKey.orEmpty(),
                tvdbId = media?.tvdbId,
                tmdbId = media?.tmdbId,
                imdbId = media?.imdbId,
                title = media?.title,
                year = media?.year?.toLong(),
                season = media?.placement?.season?.toLong(),
                firstEpisode = media?.placement?.firstEpisode?.toLong(),
                pickedByUser = match.pickedByUser,
                checkedAt = match.checkedAt,
            )
        }
    }

    private fun Media_matches.toMatch(): MediaMatch {
        val placement = if (season != null && first_episode != null) {
            MediaPlacement(season = season.toInt(), firstEpisode = first_episode.toInt())
        } else {
            null
        }
        return MediaMatch(
            entryId = entry_id,
            groupKey = group_key.ifEmpty { null },
            media = title?.let {
                MatchedMedia(
                    tvdbId = tvdb_id,
                    tmdbId = tmdb_id,
                    imdbId = imdb_id,
                    title = it,
                    year = year?.toInt(),
                    placement = placement,
                )
            },
            pickedByUser = picked_by_user,
            checkedAt = checked_at,
        )
    }
}
