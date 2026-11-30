package tachiyomi.data.entry

import tachiyomi.data.decodeStoredJsonObject
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState

object EntryProgressStateMapper {
    fun mapState(
        @Suppress("UNUSED_PARAMETER")
        id: Long,
        entryId: Long,
        chapterId: Long?,
        contentKey: String,
        resourceKey: String,
        resourceRevision: String?,
        locatorKind: String,
        position: Long?,
        extent: Long?,
        progression: Double?,
        totalProgression: Double?,
        extensions: String,
        completed: Boolean,
        locatorUpdatedAt: Long,
        completionUpdatedAt: Long,
    ): EntryProgressState {
        return EntryProgressState(
            entryId = entryId,
            chapterId = chapterId,
            contentKey = contentKey,
            resourceKey = resourceKey,
            resourceRevision = resourceRevision,
            locator = EntryProgressLocator(
                kind = locatorKind,
                position = position,
                extent = extent,
                progression = progression,
                totalProgression = totalProgression,
                extensions = decodeStoredJsonObject(extensions),
            ),
            completed = completed,
            locatorUpdatedAt = locatorUpdatedAt,
            completionUpdatedAt = completionUpdatedAt,
        )
    }
}
