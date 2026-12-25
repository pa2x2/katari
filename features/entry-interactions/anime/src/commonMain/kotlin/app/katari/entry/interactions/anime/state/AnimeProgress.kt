package app.katari.entry.interactions.anime.state

import kotlinx.serialization.json.JsonObject
import tachiyomi.domain.entry.model.EntryProgressKindTotals
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState

internal const val ANIME_PROGRESS_LOCATOR_KIND = "time"

/** How much of an episode has to play before it counts as watched. */
private const val WATCHED_PERCENTAGE = 90L

// An episode played out can stop a few frames before the duration its file names
private const val PLAYED_OUT_MARGIN_MS = 1_000L

internal fun countsAsWatched(positionMs: Long, durationMs: Long): Boolean =
    durationMs > 0L && positionMs * 100 >= durationMs * WATCHED_PERCENTAGE

internal val EntryProgressState.positionMs: Long
    get() = locator.takeIf { it.kind == ANIME_PROGRESS_LOCATOR_KIND }?.position ?: 0L

/** Where the feed's clip of the episode starts: a watched one starts over. The player goes on from [placeIn]. */
internal val EntryProgressState.resumePositionMs: Long
    get() = if (completed) 0L else positionMs

/**
 * Where the player goes on with the episode, 0 for its start. One left near its end counts as watched already, yet
 * keeps its place until it plays out or another episode of the series, whose saved states are [series], begins.
 */
internal fun EntryProgressState.placeIn(series: Collection<EntryProgressState>): Long = when {
    !completed || isWatchedAgain -> positionMs
    !countsAsWatched(positionMs, durationMs) || positionMs > durationMs - PLAYED_OUT_MARGIN_MS -> 0L
    series.any { it.chapterId != chapterId && it.positionMs > 0L && it.locatorUpdatedAt > locatorUpdatedAt } -> 0L
    else -> positionMs
}

/**
 * Whether a watched episode was begun again and left on the way. Its place is saved later than its watched mark, while
 * an episode left halfway and then marked as watched by hand has an older one.
 */
internal val EntryProgressState.isWatchedAgain: Boolean
    get() = completed && positionMs > 0L && durationMs > 0L && !countsAsWatched(positionMs, durationMs) &&
        locatorUpdatedAt > completionUpdatedAt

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
