package tachiyomi.domain.entry.repository

import tachiyomi.domain.entry.model.MediaMatch

interface MediaMatchRepository {

    suspend fun get(entryId: Long, groupKey: String?): MediaMatch?

    suspend fun getPickedByEntryId(entryId: Long): List<MediaMatch>

    suspend fun upsert(match: MediaMatch)
}
