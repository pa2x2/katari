package app.katari.entry.interactions.media.backup

import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreEvent
import app.katari.entry.interactions.persistence.backup.EntryBackupSnapshotEvent
import app.katari.entry.interactions.persistence.backup.EntryBackupStateParticipant
import app.katari.entry.interactions.persistence.backup.decodeEntryBackupState
import app.katari.entry.interactions.persistence.backup.entryBackupStateEnvelope
import kotlinx.serialization.Serializable
import tachiyomi.domain.entry.model.MatchedMedia
import tachiyomi.domain.entry.model.MediaMatch
import tachiyomi.domain.entry.model.MediaPlacement
import tachiyomi.domain.entry.repository.MediaMatchRepository

// The id and the sync kind's name keep TheIntroDB's, which the match was made for, so earlier backups restore it.
internal const val ENTRY_MEDIA_MATCHES_BACKUP_STATE_ID = "entry.theintrodb-matches.backup"
internal const val ENTRY_MEDIA_MATCHES_BACKUP_SCHEMA_VERSION = 1

/**
 * The series or film the viewer picked for an entry's match by ids, None included. Matches found by title are left
 * out, as for AniSkip's: a restored entry finds them again the first time it plays.
 */
internal class EntryMediaMatchesBackupParticipant(
    private val repository: () -> MediaMatchRepository,
) : EntryBackupStateParticipant {
    override val stateId = ENTRY_MEDIA_MATCHES_BACKUP_STATE_ID

    override suspend fun snapshot(event: EntryBackupSnapshotEvent) {
        event.entries.forEach { entry ->
            val picked = repository().getPickedByEntryId(entry.id)
            if (picked.isEmpty()) return@forEach
            event.contributions.add(
                entry,
                entryBackupStateEnvelope(
                    stateId,
                    ENTRY_MEDIA_MATCHES_BACKUP_SCHEMA_VERSION,
                    MediaMatchesBackupState.serializer(),
                    MediaMatchesBackupState(picked.map { it.toBackup() }),
                ),
            )
        }
    }

    override suspend fun restore(event: EntryBackupRestoreEvent) {
        val state = event.states.decodeEntryBackupState(
            stateId,
            ENTRY_MEDIA_MATCHES_BACKUP_SCHEMA_VERSION,
            MediaMatchesBackupState.serializer(),
        ) ?: return
        state.matches.forEach { repository().upsert(it.toMatch(event.entry.id)) }
    }
}

@Serializable
private data class MediaMatchesBackupState(val matches: List<MediaMatchBackup>)

/** A match without [title] is None; [season] and [firstEpisode] are null for a film. */
@Serializable
private data class MediaMatchBackup(
    val groupKey: String? = null,
    val tvdbId: Long? = null,
    val tmdbId: Long? = null,
    val imdbId: String? = null,
    val title: String? = null,
    val year: Int? = null,
    val season: Int? = null,
    val firstEpisode: Int? = null,
    val pickedAt: Long,
)

private fun MediaMatch.toBackup() = MediaMatchBackup(
    groupKey = groupKey,
    tvdbId = media?.tvdbId,
    tmdbId = media?.tmdbId,
    imdbId = media?.imdbId,
    title = media?.title,
    year = media?.year,
    season = media?.placement?.season,
    firstEpisode = media?.placement?.firstEpisode,
    pickedAt = checkedAt,
)

private fun MediaMatchBackup.toMatch(entryId: Long): MediaMatch {
    val placement = if (season != null && firstEpisode != null) MediaPlacement(season, firstEpisode) else null
    return MediaMatch(
        entryId = entryId,
        groupKey = groupKey,
        media = title?.let { MatchedMedia(tvdbId, tmdbId, imdbId, it, year, placement) },
        pickedByUser = true,
        checkedAt = pickedAt,
    )
}
