package tachiyomi.domain.entry.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.AddedSubtitle

interface AddedSubtitleRepository {

    /** The episode's added subtitles, oldest first, again after each change. */
    fun subscribe(chapterId: Long): Flow<List<AddedSubtitle>>

    /** The ids of every added subtitle, whose files the app keeps. */
    suspend fun ids(): Set<Long>

    /** The id of [chapterId]'s subtitle from [service] with [serviceFileId], null when it has none. */
    suspend fun idOf(chapterId: Long, service: String, serviceFileId: String): Long?

    /** Adds [subtitle], whose id is ignored, or updates the one from the same service; returns its id. */
    suspend fun add(subtitle: AddedSubtitle): Long

    suspend fun delete(id: Long)
}
