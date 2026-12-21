package app.katari.entry.interactions.anime.state

import kotlinx.serialization.json.JsonObject
import tachiyomi.domain.entry.model.EntryProgressKindTotals
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState

internal const val ANIME_PROGRESS_LOCATOR_KIND = "time"

internal val EntryProgressState.positionMs: Long
    get() = locator.takeIf { it.kind == ANIME_PROGRESS_LOCATOR_KIND }?.position ?: 0L

/** Where playback starts: a finished episode starts over, as the position saved with it is its very end. */
internal val EntryProgressState.resumePositionMs: Long
    get() = if (completed) 0L else positionMs

internal val EntryProgressState.durationMs: Long
    get() = locator.takeIf { it.kind == ANIME_PROGRESS_LOCATOR_KIND }?.extent ?: 0L

internal val EntryProgressState.hasPartialAnimeProgress: Boolean
    get() = !completed && positionMs > 0L

internal val EntryProgressState.lastWatchedAt: Long
    get() = maxOf(locatorUpdatedAt, completionUpdatedAt)

internal val EntryProgressKindTotals.maxPositionMs: Long
    get() = maxPosition.takeIf { locatorKind == ANIME_PROGRESS_LOCATOR_KIND } ?: 0L

internal val EntryProgressKindTotals.lastWatchedAt: Long
    get() = maxOf(lastLocatorUpdatedAt, lastCompletionUpdatedAt)

internal fun animeProgressState(
    entryId: Long,
    chapterId: Long,
    resourceKey: String,
    positionMs: Long,
    durationMs: Long,
    completed: Boolean,
    locatorUpdatedAt: Long,
    completionUpdatedAt: Long,
): EntryProgressState {
    val safePosition = positionMs.coerceAtLeast(0L)
    val safeDuration = durationMs.takeIf { it > 0L }
    return EntryProgressState(
        entryId = entryId,
        chapterId = chapterId,
        resourceKey = resourceKey,
        locator = EntryProgressLocator(
            kind = ANIME_PROGRESS_LOCATOR_KIND,
            position = safePosition,
            extent = safeDuration,
            progression = safeDuration?.let { (safePosition.toDouble() / it.toDouble()).coerceIn(0.0, 1.0) },
            extensions = JsonObject(emptyMap()),
        ),
        completed = completed,
        locatorUpdatedAt = locatorUpdatedAt.coerceAtLeast(0L),
        completionUpdatedAt = completionUpdatedAt.coerceAtLeast(0L),
    )
}
